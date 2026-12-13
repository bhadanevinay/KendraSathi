import type { Store } from '../repositories/store.js';
import type { RecordData } from '../types/models.js';
import { now } from '../services/common.js';
import { createHash } from 'node:crypto';
export interface PushSender { send(tokens:string[],data:Record<string,string>):Promise<{invalid:number[];retry:boolean}> }
export const notificationText=(type:string,language:string,args:RecordData)=>{
  const en=language==='en';
  const titles:Record<string,string[]>={FORM_PUBLISHED:['नवीन माहिती उपलब्ध!','New Form Available'],SCHOOL_SUBMITTED:['नवीन प्रतिसाद प्राप्त!','School Form Submitted'],MEMBERSHIP_REQUEST:['नवीन सदस्य विनंती','New Membership Request'],MEMBERSHIP_APPROVED:['विनंती मंजूर झाली!','Membership Approved'],MEMBERSHIP_REJECTED:['विनंती नाकारली','Membership Rejected']};
  const title=type==='NOTIFICATION_TEST'?(en?'Notifications are connected!':'सूचना सुरू आहेत!'):titles[type]?.[en?1:0]??'KendraSathi';
  const body=type==='FORM_PUBLISHED'?(en?`Please submit “${args.title}” before the deadline.`:`“${args.title}” ही माहिती वेळेत सादर करा.`):type==='SCHOOL_SUBMITTED'?(en?`${args.schoolName} submitted “${args.title}”.`:`${args.schoolName} या शाळेने “${args.title}” ही माहिती सादर केली.`):type==='MEMBERSHIP_REQUEST'?(en?`${args.name} requested school membership.`:`${args.name} यांनी सदस्यत्वाची विनंती केली आहे.`):title;
  return {title,body:type==='NOTIFICATION_TEST'?(en?'This is a real-time test notification from KendraSathi.':'हा केंद्रसाथीचा थेट चाचणी सूचना संदेश आहे.'):body};
};
export class Outbox {
  private running=false;
  constructor(readonly store:Store,readonly sender:PushSender) {}
  async drain():Promise<number|null> {
    if(this.running)return null;
    this.running=true;
    try {
      const deadline=Date.now()+8000;
      for(let pass=0;pass<5&&Date.now()<deadline;pass++) {
        const events=await this.store.list('notificationOutbox',[{field:'status',op:'in',value:['PENDING','PROCESSING']}],10);
        let more=false;
        for(const e of events) {
          if(Date.now()>=deadline)break;
          try{more=(await this.process(e.eventId))||more;}catch{ /* process persists durable retry/backoff */ }
        }
        if(!more)break;
      }
      const pending=await this.store.list('notificationOutbox',[{field:'status',op:'in',value:['PENDING','PROCESSING']}],10);
      if(!pending.length)return null;
      return Math.min(...pending.map(e=>Math.max(Date.parse(e.nextAttemptAt)||Date.now(),e.leaseUntil?Date.parse(e.leaseUntil):0)));
    }finally{this.running=false;}
  }
  async process(eventId:string):Promise<boolean> {
    const path=`notificationOutbox/${eventId}`;
    const lease=await this.store.run(async tx=>{
      const e=await tx.get(path);
      if(!e||e.status==='COMPLETED'||e.nextAttemptAt>now()||(e.leaseUntil&&e.leaseUntil>now()))return null;
      const leased={...e,status:'PROCESSING',attemptCount:e.attemptCount+1,leaseUntil:new Date(Date.now()+120_000).toISOString()};
      tx.set(path,leased);return leased as RecordData;
    });
    if(!lease)return false;
    try {
      let recipients:RecordData[];
      if(lease.recipientUid) recipients=lease.cursor?[]:[{userId:lease.recipientUid,id:lease.recipientUid}];
      else if(lease.eventType==='SCHOOL_SUBMITTED'&&!lease.ownerDone) {
        if(lease.ownerUid)await this.deliver(lease,lease.ownerUid);
        lease.ownerDone=true;
        await this.checkpoint(path,lease);
        recipients=await this.store.list('memberships',[{field:'clusterId',op:'==',value:lease.clusterId},{field:'schoolId',op:'==',value:lease.schoolId},{field:'status',op:'==',value:'APPROVED'}],20,lease.cursor||undefined);
      } else recipients=await this.store.list('memberships',[{field:'clusterId',op:'==',value:lease.clusterId},{field:'status',op:'==',value:'APPROVED'},...(lease.schoolId?[{field:'schoolId',op:'==' as const,value:lease.schoolId}]:[])],20,lease.cursor||undefined);
      for(const r of recipients) {
        const allowed=r.userId!==lease.excludeUid && (lease.eventType!=='FORM_PUBLISHED'||(r.role!=='CLUSTER_HEAD'&&lease.schoolIds.includes(r.schoolId)));
        if(allowed)await this.deliver(lease,r.userId);
        lease.cursor=r.id;
        await this.checkpoint(path,lease);
      }
      const complete=!!lease.recipientUid||recipients.length<20;
      await this.store.run(async tx=>{const e=await tx.get(path);if(e?.leaseUntil===lease.leaseUntil)tx.set(path,{...e,status:complete?'COMPLETED':'PENDING',processedAt:complete?now():null,leaseUntil:null,nextAttemptAt:now()});});
      return !complete;
    }catch(err) {
      await this.store.run(async tx=>{const e=await tx.get(path);if(e && e.leaseUntil===lease.leaseUntil)tx.set(path,{...e,status:'PENDING',leaseUntil:null,lastErrorCode:'DELIVERY_RETRY',nextAttemptAt:new Date(Date.now()+Math.min(3600_000,30_000*2**Math.min(e.attemptCount,7))).toISOString()});});
      throw err;
    }
  }
  async checkpoint(path:string,lease:RecordData) {
    await this.store.run(async tx=>{const e=await tx.get(path);if(e?.leaseUntil===lease.leaseUntil)tx.set(path,{...e,cursor:lease.cursor,ownerDone:lease.ownerDone??false});});
  }
  async deliver(e:RecordData,uid:string) {
    const m=await this.store.get(`memberships/${uid}`);
    if(!m||m.clusterId!==e.clusterId||(!e.recipientUid&&m.status!=='APPROVED'))return;
    const path=`users/${uid}/notifications/${e.eventId}`;
    const notification:RecordData=await this.store.run(async tx=>{
      const n=await tx.get(path);
      if(n)return n;
      const value={notificationId:e.eventId,eventId:e.eventId,type:e.eventType,titleKey:e.eventType,messageKey:e.eventType,messageArguments:{title:e.title??'',schoolName:e.schoolName??'',name:e.name??''},relatedFormId:e.formId??null,relatedSchoolId:e.schoolId??null,isRead:false,pushDone:false,createdAt:now()};
      tx.create(path,value);return value;
    });
    if(notification.pushDone)return;
    const devices:RecordData[]=e.recipientDeviceId
      ? (await this.store.get(`users/${uid}/devices/${e.recipientDeviceId}`).then(d=>d?[{...d,id:e.recipientDeviceId}]:[]))
      : await this.store.list(`users/${uid}/devices`,[],3);
    let retry=false;
    for(const device of devices) {
      const deliveryKey=`${device.id}:${createHash('sha256').update(device.fcmToken).digest('hex').slice(0,24)}`;
      if(notification.pushDeviceKeys?.includes(deliveryKey))continue;
      const {title,body}=notificationText(e.eventType,device.preferredLanguage,notification.messageArguments);
      const result=await this.sender.send([device.fcmToken],{notificationId:e.eventId,recipientUid:uid,type:e.eventType,title,body,formId:e.formId??'',schoolId:e.schoolId??''});
      retry ||= result.retry;
      if(result.invalid.length)await this.store.run(async tx=>{const current=await tx.get(`users/${uid}/devices/${device.id}`);if(current?.fcmToken===device.fcmToken)tx.delete(`users/${uid}/devices/${device.id}`);});
      if(!result.retry) {
        await this.store.run(async tx=>{const current=await tx.get(path);if(current)tx.set(path,{...current,pushDeviceKeys:[...new Set([...(current.pushDeviceKeys??[]),deliveryKey])].slice(-12)});});
        notification.pushDeviceKeys=[...(notification.pushDeviceKeys??[]),deliveryKey];
      }
    }
    if(retry)throw new Error('TRANSIENT_PUSH_FAILURE');
    await this.store.run(async tx=>{const n=await tx.get(path);if(n)tx.set(path,{...n,pushDone:true});});
  }
}
