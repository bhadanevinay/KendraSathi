import type { Store } from '../repositories/store.js';
import type { Identity } from '../types/models.js';
import { clusterInput, memberInput } from '../validators/schemas.js';
import { audit, event, newId, normalized, now, profile, uniqueKey, membership } from './common.js';
import { requireThat } from '../utils/errors.js';
import type { z } from 'zod';
import locations from '../data/maharashtra_locations.json' with { type: 'json' };

export class Accounts {
  constructor(readonly store: Store) {}
  async me(who: Identity) {
    const [u,m] = await Promise.all([this.store.get(`users/${who.uid}`),this.store.get(`memberships/${who.uid}`)]);
    let cluster, school;
    if(m?.status==='APPROVED') {cluster=await this.store.get(`clusters/${m.clusterId}`); if(m.schoolId) school=await this.store.get(`schools/${m.schoolId}`);}
    return {profile:u??profile(who),membership:m??null,cluster:cluster??null,school:school??null};
  }
  async createCluster(who: Identity, input: z.infer<typeof clusterInput>) {
    requireThat(locations.some(d=>d.name===input.district&&d.talukas.includes(input.taluka)),400,'INVALID_LOCATION');
    const clusterId=newId(); const identityKey=uniqueKey(`${input.district}|${input.taluka}|${input.clusterName}`);
    const keys=[`uniqueness/cluster-identity-${identityKey}`];
    if(input.clusterCode) keys.push(`uniqueness/cluster-code-${uniqueKey(input.clusterCode)}`);
    return this.store.run(async tx=>{
      const existing=await tx.get(`memberships/${who.uid}`);
      requireThat(!existing || existing.status==='REJECTED',409,'ALREADY_ONBOARDED');
      for(const key of keys) requireThat(!(await tx.get(key)),409,'DUPLICATE_CLUSTER');
      const t=now();
      const cluster={clusterId,...input,ownerUid:who.uid,normalizedClusterName:normalized(input.clusterName),status:'ACTIVE',schoolCount:0,teacherCount:0,principalCount:0,pendingMemberCount:0,activeFormCount:0,submittedCount:0,pendingResponseCount:0,createdAt:t,updatedAt:t};
      tx.create(`clusters/${clusterId}`,cluster);
      tx.create(`clusterDirectory/${clusterId}`,{clusterId,clusterName:input.clusterName,clusterCode:input.clusterCode,district:input.district,taluka:input.taluka,status:'ACTIVE'});
      tx.set(`users/${who.uid}`,{...profile(who,input.fullName,input.phoneNumber),onboardingStatus:'COMPLETE'});
      tx.set(`memberships/${who.uid}`,{userId:who.uid,role:'CLUSTER_HEAD',clusterId,schoolId:null,status:'APPROVED',fullName:input.fullName,approvedBy:who.uid,approvedAt:t,createdAt:t,updatedAt:t});
      for(const key of keys) tx.create(key,{clusterId,createdAt:t});
      audit(tx,who.uid,clusterId,'CLUSTER_CREATED',clusterId);
      return cluster;
    });
  }
  async requestMembership(who:Identity,input:z.infer<typeof memberInput>) {
    return this.store.run(async tx=>{
      const current=await tx.get(`memberships/${who.uid}`);
      const cluster=await tx.get(`clusters/${input.clusterId}`);
      const school=await tx.get(`schools/${input.schoolId}`);
      requireThat(!current || current.status==='REJECTED',409,'ALREADY_ONBOARDED');
      requireThat(cluster?.status==='ACTIVE' && school?.status==='ACTIVE' && school.clusterId===input.clusterId,400,'INVALID_SCHOOL');
      const requestId=newId(); const t=now();
      const m={userId:who.uid,role:input.role,clusterId:input.clusterId,schoolId:input.schoolId,status:'PENDING',fullName:input.fullName,schoolName:school.schoolName,photoUrl:who.picture,email:who.email,requestId,createdAt:t,updatedAt:t};
      tx.set(`users/${who.uid}`,{...profile(who,input.fullName,input.phoneNumber),onboardingStatus:'PENDING'});
      tx.set(`memberships/${who.uid}`,m);
      tx.create(`membershipRequests/${requestId}`,{...m,requestId,requestedRole:input.role,requestedAt:t});
      tx.set(`clusters/${input.clusterId}`,{...cluster,pendingMemberCount:(cluster.pendingMemberCount??0)+1,updatedAt:t});
      event(tx,`membership-${requestId}`,{eventType:'MEMBERSHIP_REQUEST',clusterId:input.clusterId,recipientUid:cluster.ownerUid,schoolId:input.schoolId,name:input.fullName});
      return m;
    });
  }
  async review(uid:string,requestId:string,approved:boolean) {
    return this.store.run(async tx=>{
      const head=await membership(tx,uid,true); const req=await tx.get(`membershipRequests/${requestId}`);
      requireThat(req?.clusterId===head.clusterId,404,'NOT_FOUND');
      if(req.status!=='PENDING') {requireThat(req.status===(approved?'APPROVED':'REJECTED'),409,'REQUEST_REVIEWED');return req;}
      const current=await tx.get(`memberships/${req.userId}`);
      const school=await tx.get(`schools/${req.schoolId}`);
      const user=await tx.get(`users/${req.userId}`);
      const cluster=await tx.get(`clusters/${head.clusterId}`);
      requireThat(current?.requestId===requestId && current.status==='PENDING',409,'REQUEST_REVIEWED');
      requireThat(!approved||school?.status==='ACTIVE',409,'SCHOOL_INACTIVE');
      const status=approved?'APPROVED':'REJECTED',t=now();
      tx.set(`memberships/${req.userId}`,{...current,status,approvedBy:uid,approvedAt:t,updatedAt:t});
      tx.set(`users/${req.userId}`,{...user,onboardingStatus:approved?'COMPLETE':'REJECTED'});
      tx.set(`membershipRequests/${requestId}`,{...req,status,reviewedBy:uid,reviewedAt:t});
      const counter=req.requestedRole==='TEACHER'?'teacherCount':'principalCount';
      tx.set(`clusters/${head.clusterId}`,{...cluster,pendingMemberCount:Math.max(0,(cluster?.pendingMemberCount??0)-1),[counter]:(cluster?.[counter]??0)+(approved?1:0)});
      if(approved)tx.set(`schools/${req.schoolId}`,{...school,[counter]:(school?.[counter]??0)+1});
      event(tx,`review-${requestId}`,{eventType:approved?'MEMBERSHIP_APPROVED':'MEMBERSHIP_REJECTED',clusterId:head.clusterId,recipientUid:req.userId});
      audit(tx,uid,head.clusterId,`MEMBERSHIP_${status}`,req.userId);
      return {status};
    });
  }
  async changeStatus(uid:string,targetUid:string,active:boolean) {
    return this.store.run(async tx=>{
      const h=await membership(tx,uid,true),m=await tx.get(`memberships/${targetUid}`);
      requireThat(m?.clusterId===h.clusterId && m.role!=='CLUSTER_HEAD',403,'FORBIDDEN');
      requireThat(['APPROVED','SUSPENDED'].includes(m.status),409,'INVALID_STATUS');
      const cluster=await tx.get(`clusters/${h.clusterId}`),school=await tx.get(`schools/${m.schoolId}`);
      const status=active?'APPROVED':'SUSPENDED';
      if(m.status===status)return {status};
      requireThat(!active||school?.status==='ACTIVE',409,'SCHOOL_INACTIVE');
      const counter=m.role==='TEACHER'?'teacherCount':'principalCount',delta=active?1:-1;
      tx.set(`memberships/${targetUid}`,{...m,status,updatedAt:now()});
      tx.set(`clusters/${h.clusterId}`,{...cluster,[counter]:Math.max(0,(cluster?.[counter]??0)+delta)});
      tx.set(`schools/${m.schoolId}`,{...school,[counter]:Math.max(0,(school?.[counter]??0)+delta)});
      audit(tx,uid,h.clusterId,`MEMBERSHIP_${status}`,targetUid);
      return {status};
    });
  }
}
