import type { z } from 'zod';
import type { Store } from '../repositories/store.js';
import { schoolInput } from '../validators/schemas.js';
import { audit, membership, newId, normalized, now, uniqueKey } from './common.js';
import { requireThat } from '../utils/errors.js';

export class Schools {
  constructor(readonly store:Store) {}
  async save(uid:string,input:z.infer<typeof schoolInput>,schoolId=newId(),editing=false) {
    return this.store.run(async tx=>{
      const h=await membership(tx,uid,true),cluster=await tx.get(`clusters/${h.clusterId}`);
      const existing=await tx.get(`schools/${schoolId}`);
      requireThat(!editing || existing?.clusterId===h.clusterId,404,'NOT_FOUND');
      const key=`uniqueness/school-${uniqueKey(input.udiseCode?`udise|${input.udiseCode}`:`${h.clusterId}|${input.schoolName}|${input.village}`)}`;
      const unique=await tx.get(key);
      requireThat(!unique||unique.schoolId===schoolId,409,'DUPLICATE_SCHOOL');
      const data={...existing,...input,schoolId,clusterId:h.clusterId,district:cluster?.district,taluka:cluster?.taluka,normalizedSchoolName:normalized(input.schoolName),status:existing?.status??'ACTIVE',teacherCount:existing?.teacherCount??0,principalCount:existing?.principalCount??0,uniquenessKey:key,createdAt:existing?.createdAt??now(),updatedAt:now()};
      tx.set(`schools/${schoolId}`,data);
      tx.set(`schoolDirectory/${schoolId}`,{schoolId,clusterId:h.clusterId,schoolName:input.schoolName,udiseCode:input.udiseCode,village:input.village,status:data.status});
      tx.set(key,{schoolId});
      if(existing?.uniquenessKey && existing.uniquenessKey!==key)tx.delete(existing.uniquenessKey);
      if(!existing)tx.set(`clusters/${h.clusterId}`,{...cluster,schoolCount:(cluster?.schoolCount??0)+1});
      audit(tx,uid,h.clusterId,editing?'SCHOOL_UPDATED':'SCHOOL_CREATED',schoolId);
      return data;
    });
  }
  async archive(uid:string,schoolId:string) {
    return this.store.run(async tx=>{
      const h=await membership(tx,uid,true),s=await tx.get(`schools/${schoolId}`),c=await tx.get(`clusters/${h.clusterId}`),dir=await tx.get(`schoolDirectory/${schoolId}`);
      requireThat(s?.clusterId===h.clusterId,404,'NOT_FOUND');
      if(s.status==='ARCHIVED')return s;
      tx.set(`schools/${schoolId}`,{...s,status:'ARCHIVED',updatedAt:now()});
      tx.set(`schoolDirectory/${schoolId}`,{...dir,status:'ARCHIVED'});
      tx.set(`clusters/${h.clusterId}`,{...c,schoolCount:Math.max(0,(c?.schoolCount??0)-1)});
      audit(tx,uid,h.clusterId,'SCHOOL_ARCHIVED',schoolId);
      return {status:'ARCHIVED'};
    });
  }
}
