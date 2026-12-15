import { Router } from 'express';
import { z } from 'zod';
import { rateLimit } from 'express-rate-limit';
import type { Store } from '../repositories/store.js';
import { Accounts } from '../services/accounts.js';
import { Schools } from '../services/schools.js';
import { Forms } from '../services/forms.js';
import { membership, now, event } from '../services/common.js';
import { ApiError, requireThat } from '../utils/errors.js';
import * as schemas from '../validators/schemas.js';
import { csv } from '../utils/csv.js';
import { xlsx } from '../utils/xlsx.js';
export function api(store:Store) {
  const router=Router(),accounts=new Accounts(store),schools=new Schools(store),forms=new Forms(store);
  const param=(value:unknown)=>schemas.id.parse(value);
  const listQuery=z.object({after:schemas.id.optional(),limit:z.coerce.number().int().min(1).max(100).default(50),search:z.string().max(100).default(''),district:z.string().max(80).optional(),taluka:z.string().max(80).optional()});
  const exportQuery=z.object({format:z.enum(['xlsx','csv']).default('xlsx'),lang:z.enum(['mr','en']).optional()});
  const headFilters=(clusterId:string)=>[{field:'clusterId',op:'==' as const,value:clusterId}];
  router.get('/me',async(req,res)=>res.json(await accounts.me(req.identity)));
  router.patch('/me/profile',async(req,res)=>{
    const data=schemas.profileInput.parse(req.body);
    await store.run(async tx=>{const u=await tx.get(`users/${req.identity.uid}`),m=await tx.get(`memberships/${req.identity.uid}`);requireThat(u,404,'NOT_FOUND');tx.set(`users/${req.identity.uid}`,{...u,...data,updatedAt:now()});if(m)tx.set(`memberships/${req.identity.uid}`,{...m,fullName:data.fullName});});res.json({});
  });
  router.patch('/me/language',async(req,res)=>{
    const {language}=schemas.languageInput.parse(req.body);
    await store.run(async tx=>{const u=await tx.get(`users/${req.identity.uid}`);requireThat(u,404,'NOT_FOUND');tx.set(`users/${req.identity.uid}`,{...u,preferredLanguage:language});});res.json({language});
  });
  router.post('/onboarding/cluster-head',async(req,res)=>res.status(201).json(await accounts.createCluster(req.identity,schemas.clusterInput.parse(req.body))));
  router.post('/onboarding/member',async(req,res)=>res.status(201).json(await accounts.requestMembership(req.identity,schemas.memberInput.parse(req.body))));
  router.get('/directory/clusters',async(req,res)=>{
    const q=listQuery.parse(req.query),f=[{field:'status',op:'==' as const,value:'ACTIVE'}];
    if(q.district)f.push({field:'district',op:'==',value:q.district});if(q.taluka)f.push({field:'taluka',op:'==',value:q.taluka});
    const data=await store.list('clusterDirectory',f,q.limit,q.after);
    res.json({items:data.filter(d=>(d.clusterName+' '+d.clusterCode).toLowerCase().includes(q.search.toLowerCase())),nextCursor:data.length===q.limit?data.at(-1)?.id:null});
  });
  router.get('/directory/clusters/:clusterId/schools',async(req,res)=>{
    const q=listQuery.parse(req.query),data=await store.list('schoolDirectory',[...headFilters(param(req.params.clusterId)),{field:'status',op:'==',value:'ACTIVE'}],q.limit,q.after);
    res.json({items:data.filter(d=>(d.schoolName+' '+d.udiseCode).toLowerCase().includes(q.search.toLowerCase())),nextCursor:data.length===q.limit?data.at(-1)?.id:null});
  });
  router.get('/clusters/me',async(req,res)=>{const m=await membership(store,req.identity.uid);res.json(await store.get(`clusters/${m.clusterId}`));});
  router.patch('/clusters/me',async(req,res)=>{
    const data=z.object({address:z.string().max(400)}).strict().parse(req.body);
    await store.run(async tx=>{const m=await membership(tx,req.identity.uid,true),c=await tx.get(`clusters/${m.clusterId}`);tx.set(`clusters/${m.clusterId}`,{...c,...data,updatedAt:now()});});res.json({});
  });
  router.get('/schools',async(req,res)=>{
    const m=await membership(store,req.identity.uid,true),q=listQuery.parse(req.query);
    const items=await store.list('schools',headFilters(m.clusterId),q.limit,q.after);res.json({items,nextCursor:items.length===q.limit?items.at(-1)?.id:null});
  });
  router.post('/schools',async(req,res)=>res.status(201).json(await schools.save(req.identity.uid,schemas.schoolInput.parse(req.body))));
  router.get('/schools/:schoolId',async(req,res)=>{
    const m=await membership(store,req.identity.uid),s=await store.get(`schools/${param(req.params.schoolId)}`);
    requireThat(s?.clusterId===m.clusterId&&(m.role==='CLUSTER_HEAD'||m.schoolId===s.schoolId),404,'NOT_FOUND');res.json(s);
  });
  router.get('/schools/:schoolId/history',async(req,res)=>{
    const m=await membership(store,req.identity.uid),schoolId=param(req.params.schoolId),s=await store.get(`schools/${schoolId}`);
    requireThat(s?.clusterId===m.clusterId&&(m.role==='CLUSTER_HEAD'||m.schoolId===schoolId),404,'NOT_FOUND');
    const q=listQuery.parse(req.query),items=await store.list(`schools/${schoolId}/assignedForms`,[],q.limit,q.after);
    res.json({items,nextCursor:items.length===q.limit?items.at(-1)?.id:null});
  });
  router.patch('/schools/:schoolId',async(req,res)=>res.json(await schools.save(req.identity.uid,schemas.schoolInput.parse(req.body),param(req.params.schoolId),true)));
  router.post('/schools/:schoolId/archive',async(req,res)=>res.json(await schools.archive(req.identity.uid,param(req.params.schoolId))));
  router.get('/members',async(req,res)=>{
    const m=await membership(store,req.identity.uid,true),q=listQuery.parse(req.query),schoolId=req.query.schoolId?param(req.query.schoolId):null,items=await store.list('memberships',[...headFilters(m.clusterId),...(schoolId?[{field:'schoolId',op:'==' as const,value:schoolId}]:[])],q.limit,q.after);
    res.json({items,nextCursor:items.length===q.limit?items.at(-1)?.id:null});
  });
  router.get('/membership-requests',async(req,res)=>{
    const m=await membership(store,req.identity.uid,true),q=listQuery.parse(req.query),items=await store.list('membershipRequests',[...headFilters(m.clusterId),{field:'status',op:'==',value:'PENDING'}],q.limit,q.after);
    res.json({items,nextCursor:items.length===q.limit?items.at(-1)?.id:null});
  });
  for(const [action,approve] of [['approve',true],['reject',false]] as const)router.post(`/membership-requests/:id/${action}`,async(req,res)=>res.json(await accounts.review(req.identity.uid,param(req.params.id),approve)));
  for(const [action,active] of [['suspend',false],['reactivate',true]] as const)router.post(`/members/:uid/${action}`,async(req,res)=>res.json(await accounts.changeStatus(req.identity.uid,param(req.params.uid),active)));
  router.get('/forms',async(req,res)=>{
    const m=await membership(store,req.identity.uid),q=listQuery.parse(req.query);
    const items=m.role==='CLUSTER_HEAD'?await store.list('forms',headFilters(m.clusterId),q.limit,q.after):await store.list(`schools/${m.schoolId}/assignedForms`,[],q.limit,q.after);
    // List responses omit schemas; questions are fetched only when opening a form.
    res.json({items:items.map(({questions,...f})=>f),nextCursor:items.length===q.limit?items.at(-1)?.id:null});
  });
  router.post('/forms',async(req,res)=>res.status(201).json(await forms.save(req.identity.uid,schemas.formInput.parse(req.body))));
  router.get('/forms/:formId',async(req,res)=>{const {form}=await forms.accessible(store,req.identity.uid,param(req.params.formId));res.json(form);});
  router.patch('/forms/:formId',async(req,res)=>res.json(await forms.save(req.identity.uid,schemas.formInput.parse(req.body),param(req.params.formId),true)));
  router.delete('/forms/:formId/draft',async(req,res)=>res.json(await forms.deleteDraft(req.identity.uid,param(req.params.formId))));
  for(const action of ['publish','duplicate','close'] as const)router.post(`/forms/:formId/${action}`,async(req,res)=>res.json(await forms[action](req.identity.uid,param(req.params.formId))));
  router.post('/forms/:formId/submit',async(req,res)=>{const input=schemas.submissionInput.parse(req.body);res.json(await forms.submit(req.identity.uid,param(req.params.formId),input.requestId,input.answers));});
  router.get('/forms/:formId/responses',async(req,res)=>{
    const formId=param(req.params.formId);await forms.accessible(store,req.identity.uid,formId,true);const q=listQuery.parse(req.query);
    const [items,submissions]=await Promise.all([store.list(`forms/${formId}/assignments`,[],q.limit,q.after),store.list(`forms/${formId}/submissions`,[],100)]);
    const bySchool=new Map(submissions.map(s=>[s.schoolId,s]));
    const enriched=items.map(a=>{const s=bySchool.get(a.schoolId);return s?{...a,submittedByRole:s.submittedByRole??null,answers:s.answers??{}}:a;});
    res.json({items:enriched,nextCursor:items.length===q.limit?items.at(-1)?.id:null});
  });
  router.get('/forms/:formId/responses/:schoolId',async(req,res)=>res.json(await forms.response(req.identity.uid,param(req.params.formId),param(req.params.schoolId))));
  router.get('/forms/:formId/export',async(req,res)=>{
    const formId=param(req.params.formId),{form}=await forms.accessible(store,req.identity.uid,formId,true);
    const q=exportQuery.parse(req.query);
    const [assignments,submissions,user]=await Promise.all([store.list(`forms/${formId}/assignments`,[],100),store.list(`forms/${formId}/submissions`,[],100),store.get(`users/${req.identity.uid}`)]);
    const lang=(q.lang??(user?.preferredLanguage==='en'?'en':'mr')) as 'mr'|'en';
    if(q.format==='csv'){res.type('text/csv; charset=utf-8').set('Content-Disposition',`attachment; filename="KendraSathi-${formId}.csv"`).send(csv(form,submissions));return;}
    res.type('application/vnd.openxmlformats-officedocument.spreadsheetml.sheet').set('Content-Disposition',`attachment; filename="KendraSathi-${formId}.xlsx"`).send(xlsx(form,assignments,submissions,lang));
  });
  router.get('/dashboard',async(req,res)=>{
    const m=await membership(store,req.identity.uid),cluster=await store.get(`clusters/${m.clusterId}`);
    if(m.role==='CLUSTER_HEAD')res.json(cluster);
    else {const items=await store.list(`schools/${m.schoolId}/assignedForms`,[],101);res.json({received:items.length,pending:items.filter(f=>!f.submittedAt&&f.status==='ACTIVE'&&(!f.deadline||f.deadline>now())).length,submitted:items.filter(f=>!!f.submittedAt).length,windowLimited:items.length===101});}
  });
  router.post('/devices/register',async(req,res)=>{
    const d=schemas.deviceInput.parse(req.body),uid=req.identity.uid;
    await store.run(async tx=>{
      const devices=await tx.list(`users/${uid}/devices`,[],3),current=devices.find(v=>v.deviceId===d.deviceId);
      if(current?.fcmToken===d.fcmToken&&current.preferredLanguage===d.language)return;
      if(!current&&devices.length===3)tx.delete(`users/${uid}/devices/${devices[0]!.deviceId}`);
      tx.set(`users/${uid}/devices/${d.deviceId}`,{deviceId:d.deviceId,fcmToken:d.fcmToken,preferredLanguage:d.language,platform:'ANDROID',updatedAt:now()});
    });res.json({});
  });
  router.delete('/devices/:deviceId',async(req,res)=>{await store.run(async tx=>tx.delete(`users/${req.identity.uid}/devices/${param(req.params.deviceId)}`));res.json({});});
  router.post('/notifications/test',rateLimit({windowMs:60_000,limit:3,keyGenerator:req=>req.identity.uid,standardHeaders:'draft-8',legacyHeaders:false,handler:(_req,_res,next)=>next(new ApiError(429,'RATE_LIMITED'))}),async(req,res)=>{
    const input=z.object({deviceId:schemas.id,requestId:z.uuid()}).strict().parse(req.body);
    const uid=req.identity.uid,eventId=`test-${uid}-${input.requestId}`;
    await store.run(async tx=>{
      const m=await membership(tx,uid),device=await tx.get(`users/${uid}/devices/${input.deviceId}`),existing=await tx.get(`notificationOutbox/${eventId}`);
      requireThat(device?.fcmToken,409,'DEVICE_NOT_REGISTERED');
      if(!existing)event(tx,eventId,{eventType:'NOTIFICATION_TEST',clusterId:m.clusterId,recipientUid:uid,recipientDeviceId:input.deviceId});
    });
    res.status(202).json({notificationId:eventId,status:'QUEUED'});
  });
  router.get('/notifications',async(req,res)=>{const q=listQuery.parse(req.query),items=await store.list(`users/${req.identity.uid}/notifications`,[],q.limit,q.after);res.json({items,nextCursor:items.length===q.limit?items.at(-1)?.id:null});});
  router.patch('/notifications/:id/read',async(req,res)=>{
    const path=`users/${req.identity.uid}/notifications/${param(req.params.id)}`;
    await store.run(async tx=>{const n=await tx.get(path);requireThat(n,404,'NOT_FOUND');tx.set(path,{...n,isRead:true});});res.json({});
  });
  router.post('/notifications/read-all',async(req,res)=>{
    await store.run(async tx=>{const items=await tx.list(`users/${req.identity.uid}/notifications`,[{field:'isRead',op:'==',value:false}],100);for(const n of items)tx.set(`users/${req.identity.uid}/notifications/${n.id}`,{...n,isRead:true});});res.json({});
  });
  return router;
}
