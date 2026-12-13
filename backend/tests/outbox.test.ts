import assert from 'node:assert/strict';
import { test } from 'node:test';
import { MemoryStore } from './memory.js';
import { Outbox,notificationText } from '../src/notifications/outbox.js';
import { now } from '../src/services/common.js';
import { NotificationDispatcher } from '../src/notifications/dispatcher.js';
import { createApp } from '../src/app.js';
import request from 'supertest';
import { randomUUID } from 'node:crypto';

function fixture(){const s=new MemoryStore();s.data.set('memberships/user',{userId:'user',clusterId:'c',status:'APPROVED',role:'TEACHER',schoolId:'s'});s.data.set('users/user/devices/device',{deviceId:'device',fcmToken:'test-token',preferredLanguage:'mr'});s.data.set('notificationOutbox/e',{eventId:'e',eventType:'MEMBERSHIP_APPROVED',clusterId:'c',recipientUid:'user',status:'PENDING',nextAttemptAt:now(),leaseUntil:null,cursor:'',attemptCount:0});return s;}
test('outbox lease prevents concurrent dispatch and replay; invalid tokens are removed',async()=>{
  const store=fixture();let sends=0;
  const sender={async send(){sends++;await new Promise(resolve=>setTimeout(resolve,10));return {invalid:[0],retry:false}}};
  await Promise.all([new Outbox(store,sender).process('e'),new Outbox(store,sender).process('e')]);
  assert.equal(sends,1);assert.equal(await store.get('users/user/devices/device'),undefined);
  assert.equal((await store.get('notificationOutbox/e'))?.status,'COMPLETED');
  await new Outbox(store,sender).process('e');assert.equal(sends,1);
});
test('transient failure persists retry; in-app notification remains deterministic',async()=>{
  const store=fixture();let sends=0;
  const worker=new Outbox(store,{async send(){sends++;return {invalid:[],retry:sends===1}}});
  await assert.rejects(()=>worker.process('e'),/TRANSIENT_PUSH_FAILURE/);
  assert.equal((await store.get('notificationOutbox/e'))?.status,'PENDING');
  assert.equal((await store.list('users/user/notifications')).length,1);
  const event=await store.get('notificationOutbox/e');store.data.set('notificationOutbox/e',{...event,nextAttemptAt:now()});
  await worker.process('e');assert.equal(sends,2);assert.equal((await store.list('users/user/notifications')).length,1);
  assert.equal((await store.get('notificationOutbox/e'))?.status,'COMPLETED');
});
test('expired lease resumes; recipient cluster mismatch does not expose a notification',async()=>{
  const store=fixture();const event=await store.get('notificationOutbox/e');store.data.set('notificationOutbox/e',{...event,status:'PROCESSING',leaseUntil:'2020-01-01T00:00:00.000Z'});
  store.data.set('memberships/user',{userId:'user',clusterId:'other',status:'APPROVED'});
  await new Outbox(store,{async send(){throw new Error('must not send')}}).process('e');
  assert.equal((await store.list('users/user/notifications')).length,0);
});
test('notification messages have Marathi and English variants and omit answers',()=>{
  const args={title:'माहिती',answers:'private'};
  const mr=notificationText('FORM_PUBLISHED','mr',args),en=notificationText('FORM_PUBLISHED','en',args);
  assert.notEqual(mr.title,en.title);assert.ok(!JSON.stringify(mr).includes('private'));
});
test('all recipient pages dispatch without another user request',async()=>{
  const store=fixture();store.data.delete('notificationOutbox/e');
  for(let i=0;i<45;i++)store.data.set(`memberships/teacher-${String(i).padStart(2,'0')}`,{userId:`teacher-${String(i).padStart(2,'0')}`,clusterId:'c',status:'APPROVED',role:'TEACHER',schoolId:'s'});
  store.data.set('notificationOutbox/published',{eventId:'published',eventType:'FORM_PUBLISHED',clusterId:'c',formId:'f',title:'माहिती',schoolIds:['s'],status:'PENDING',nextAttemptAt:now(),leaseUntil:null,cursor:'',attemptCount:0});
  await new Outbox(store,{async send(){return {invalid:[],retry:false}}}).drain();
  assert.equal((await store.get('notificationOutbox/published'))?.status,'COMPLETED');
  assert.equal([...store.data.keys()].filter(k=>k.includes('/notifications/published')).length,46);
});
test('retry does not resend to a device that already received the event',async()=>{
  const store=fixture();store.data.set('users/user/devices/second',{deviceId:'second',fcmToken:'second-token',preferredLanguage:'en'});
  const sent:string[]=[];let failed=false;
  const worker=new Outbox(store,{async send(tokens){sent.push(tokens[0]!);if(tokens[0]==='second-token'&&!failed){failed=true;return {invalid:[],retry:true}}return {invalid:[],retry:false}}});
  await assert.rejects(()=>worker.process('e'));
  store.data.set('notificationOutbox/e',{...await store.get('notificationOutbox/e'),nextAttemptAt:now()});
  await worker.process('e');
  assert.equal(sent.filter(token=>token==='test-token').length,1);
  assert.equal(sent.filter(token=>token==='second-token').length,2);
});
test('dispatcher retries while awake with a finite budget and does not poll after completion',async()=>{
  let calls=0;const worker=new NotificationDispatcher(async()=>{calls++;return Date.now();},()=>{},2);
  await worker.kick();await new Promise(resolve=>setTimeout(resolve,650));worker.close();assert.equal(calls,3);
  let completed=0;const done=new NotificationDispatcher(async()=>{completed++;return null;});await done.kick();await new Promise(resolve=>setTimeout(resolve,300));done.close();assert.equal(completed,1);
});
test('test notifications can target only the authenticated user and registered device',async()=>{
  const store=fixture();store.data.set('clusters/c',{status:'ACTIVE',ownerUid:'head'});store.data.set('schools/s',{clusterId:'c',status:'ACTIVE'});
  const app=createApp(store,async()=>({uid:'user',name:'Teacher',email:'test@example.test',picture:''}));
  const base={deviceId:'device',requestId:randomUUID()};
  assert.equal((await request(app).post('/api/v1/notifications/test').set('Authorization','Bearer test').send(base)).status,202);
  const event=await store.get(`notificationOutbox/test-user-${base.requestId}`);assert.equal(event?.recipientUid,'user');assert.equal(event?.recipientDeviceId,'device');
  assert.equal((await request(app).post('/api/v1/notifications/test').set('Authorization','Bearer test').send({...base,recipientUid:'another-user'})).status,400);
  assert.equal((await request(app).post('/api/v1/notifications/test').set('Authorization','Bearer test').send({...base,deviceId:'foreign-device'})).status,409);
  assert.equal((await request(app).post('/api/v1/notifications/test').set('Authorization','Bearer test').send(base)).status,429);
});
