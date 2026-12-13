import assert from 'node:assert/strict';
import { test } from 'node:test';
import { MemoryStore } from './memory.js';
import { Outbox,notificationText } from '../src/notifications/outbox.js';
import { now } from '../src/services/common.js';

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
