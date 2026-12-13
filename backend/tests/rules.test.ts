import { test } from 'node:test';
import { readFileSync } from 'node:fs';
import { initializeTestEnvironment,assertSucceeds,assertFails } from '@firebase/rules-unit-testing';
import { doc,setDoc,getDoc,collection,getDocs,query,where } from 'firebase/firestore';
test('rules: deny writes, drafts, cross school, cross cluster, suspended access; allow scoped listeners',async()=>{
  const env=await initializeTestEnvironment({projectId:'demo-kendrasathi-rules',firestore:{host:'127.0.0.1',port:8080,rules:readFileSync('../firebase/firestore.rules','utf8')}});
  try {
    await env.withSecurityRulesDisabled(async ctx=>{
      const db=ctx.firestore();
      for(const [path,data] of Object.entries({
        'clusters/c':{status:'ACTIVE',ownerUid:'head'},'clusters/other':{status:'ACTIVE',ownerUid:'other'},
        'memberships/head':{status:'APPROVED',role:'CLUSTER_HEAD',clusterId:'c',schoolId:null},
        'memberships/teacher':{status:'APPROVED',role:'TEACHER',clusterId:'c',schoolId:'s'},
        'memberships/principal':{status:'APPROVED',role:'PRINCIPAL',clusterId:'c',schoolId:'s'},
        'memberships/pending':{status:'PENDING',role:'TEACHER',clusterId:'c',schoolId:'s'},
        'memberships/suspended':{status:'SUSPENDED',role:'TEACHER',clusterId:'c',schoolId:'s'},
        'schools/s':{status:'ACTIVE',clusterId:'c'},'schools/s2':{status:'ACTIVE',clusterId:'c'},
        'forms/f':{status:'ACTIVE',clusterId:'c'},'forms/draft':{status:'DRAFT',clusterId:'c'},'forms/foreign':{status:'ACTIVE',clusterId:'other'},
        'forms/f/assignments/s':{clusterId:'c'},'forms/f/submissions/s':{clusterId:'c'},'forms/f/submissions/s2':{clusterId:'c'},
        'schools/s/assignedForms/f':{clusterId:'c'},'users/teacher/notifications/n':{isRead:false}
      }))await setDoc(doc(db,path),data);
    });
    const db=env.authenticatedContext('teacher').firestore(),head=env.authenticatedContext('head').firestore();
    await assertSucceeds(getDoc(doc(db,'forms/f')));
    await assertSucceeds(getDoc(doc(db,'forms/f/submissions/s')));
    await assertSucceeds(getDoc(doc(env.authenticatedContext('principal').firestore(),'forms/f/submissions/s')));
    await assertSucceeds(getDocs(collection(db,'schools/s/assignedForms')));
    await assertSucceeds(getDocs(query(collection(head,'forms'),where('clusterId','==','c'))));
    await assertSucceeds(getDocs(collection(head,'forms/f/assignments')));
    await assertSucceeds(getDocs(collection(head,'schools/s/assignedForms')));
    for(const p of ['forms/draft','forms/foreign','forms/f/submissions/s2','schools/s2','users/head','notificationOutbox/e'])await assertFails(getDoc(doc(db,p)));
    for(const p of ['memberships/teacher','forms/f/submissions/s','forms/f','schools/s','users/teacher/notifications/n'])await assertFails(setDoc(doc(db,p),{role:'CLUSTER_HEAD'}));
    await assertSucceeds(getDoc(doc(env.authenticatedContext('pending').firestore(),'memberships/pending')));
    await assertFails(getDoc(doc(env.authenticatedContext('pending').firestore(),'forms/f')));
    await assertFails(getDoc(doc(env.authenticatedContext('suspended').firestore(),'forms/f')));
    await assertFails(getDoc(doc(env.unauthenticatedContext().firestore(),'forms/f')));
  } finally {await env.cleanup();}
});
