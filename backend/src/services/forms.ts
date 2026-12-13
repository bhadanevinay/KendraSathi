import type { Store, Reader } from '../repositories/store.js';
import type { FormInput, RecordData } from '../types/models.js';
import { audit, event, membership, newId, now } from './common.js';
import { requireThat } from '../utils/errors.js';
import { validateAnswers } from './answers.js';

export class Forms {
  constructor(readonly store:Store) {}
  async accessible(reader:Reader,uid:string,formId:string,headOnly=false) {
    const m=await membership(reader,uid,headOnly),form=await reader.get(`forms/${formId}`);
    requireThat(form?.clusterId===m.clusterId,404,'NOT_FOUND');
    if(m.role!=='CLUSTER_HEAD') {
      requireThat(form.status!=='DRAFT'&&form.status!=='PUBLISHING',403,'FORBIDDEN');
      requireThat(await reader.get(`forms/${formId}/assignments/${m.schoolId}`),403,'FORM_NOT_ASSIGNED');
    }
    return {m,form};
  }
  async save(uid:string,input:FormInput,formId=newId(),editing=false) {
    requireThat(Buffer.byteLength(JSON.stringify(input),'utf8')<300_000,400,'FORM_TOO_LARGE');
    return this.store.run(async tx=>{
      const h=await membership(tx,uid,true),existing=await tx.get(`forms/${formId}`);
      requireThat(!editing||existing?.clusterId===h.clusterId,404,'NOT_FOUND');
      requireThat(!existing||existing.status==='DRAFT',409,'PUBLISHED_SCHEMA_IMMUTABLE');
      const form={...existing,...input,formId,clusterId:h.clusterId,createdBy:uid,status:'DRAFT',schemaVersion:1,questionCount:input.questions.length,assignedSchoolCount:0,submittedSchoolCount:0,createdAt:existing?.createdAt??now(),updatedAt:now()};
      tx.set(`forms/${formId}`,form); return form;
    });
  }
  async publish(uid:string,formId:string) {
    return this.store.run(async tx=>{
      const {m:h,form}=await this.accessible(tx,uid,formId,true);
      if(form.status!=='DRAFT') {requireThat(form.publishedAt,409,'INVALID_STATUS');return form;}
      requireThat(!form.deadline||Date.parse(form.deadline)>Date.now(),400,'INVALID_DEADLINE');
      const cluster=await tx.get(`clusters/${h.clusterId}`);
      requireThat((cluster?.activeFormCount??0)<30,409,'ACTIVE_FORM_LIMIT');
      let schools:RecordData[]=[];
      if(form.allSchools) schools=await tx.list('schools',[{field:'clusterId',op:'==',value:h.clusterId},{field:'status',op:'==',value:'ACTIVE'}],101);
      else for(const id of [...new Set<string>(form.schoolIds)]) {const school=await tx.get(`schools/${id}`);requireThat(school?.clusterId===h.clusterId&&school.status==='ACTIVE',400,'INVALID_SCHOOL');schools.push(school);}
      requireThat(schools.length>0&&schools.length<=100,400,'ASSIGNMENT_LIMIT');
      const t=now();
      const published={...form,status:'ACTIVE',publishedAt:t,updatedAt:t,assignedSchoolCount:schools.length,schoolIds:schools.map(s=>s.schoolId)};
      tx.set(`forms/${formId}`,published);
      for(const [order,q] of form.questions.entries())tx.create(`forms/${formId}/questions/${q.questionId}`,{...q,order,schemaVersion:form.schemaVersion});
      for(const s of schools) {
        tx.create(`forms/${formId}/assignments/${s.schoolId}`,{formId,schoolId:s.schoolId,clusterId:h.clusterId,schoolNameSnapshot:s.schoolName,udiseCodeSnapshot:s.udiseCode,status:'PENDING',assignedAt:t});
        tx.create(`schools/${s.schoolId}/assignedForms/${formId}`,{formId,clusterId:h.clusterId,title:form.title,shortDescription:form.description.slice(0,160),deadline:form.deadline,status:'ACTIVE',publishedAt:t,submittedAt:null,submittedByName:null});
      }
      tx.set(`clusters/${h.clusterId}`,{...cluster,activeFormCount:(cluster?.activeFormCount??0)+1,pendingResponseCount:(cluster?.pendingResponseCount??0)+schools.length});
      event(tx,`published-${formId}`,{eventType:'FORM_PUBLISHED',clusterId:h.clusterId,formId,title:form.title,schoolIds:schools.map(s=>s.schoolId)});
      audit(tx,uid,h.clusterId,'FORM_PUBLISHED',formId);return published;
    });
  }
  async close(uid:string,formId:string) {
    return this.store.run(async tx=>{
      const {m,form}=await this.accessible(tx,uid,formId,true);
      requireThat(form.status!=='DRAFT',409,'INVALID_STATUS');
      if(form.status==='CLOSED')return form;
      const cluster=await tx.get(`clusters/${m.clusterId}`);
      const assignments=await tx.list(`forms/${formId}/assignments`,[],101);
      const feeds:RecordData[]=[];
      for(const a of assignments)feeds.push(await tx.get(`schools/${a.schoolId}/assignedForms/${formId}`)??{});
      tx.set(`forms/${formId}`,{...form,status:'CLOSED',updatedAt:now()});
      assignments.forEach((a,i)=>tx.set(`schools/${a.schoolId}/assignedForms/${formId}`,{...feeds[i],status:'CLOSED'}));
      tx.set(`clusters/${m.clusterId}`,{...cluster,activeFormCount:Math.max(0,(cluster?.activeFormCount??0)-(form.status==='ACTIVE'?1:0))});
      audit(tx,uid,m.clusterId,'FORM_CLOSED',formId);return {status:'CLOSED'};
    });
  }
  async duplicate(uid:string,formId:string) {
    const {form}=await this.accessible(this.store,uid,formId,true);
    return this.save(uid,{title:form.title,description:form.description,deadline:null,allSchools:form.allSchools,schoolIds:form.schoolIds,questions:form.questions});
  }
  async deleteDraft(uid:string,formId:string) {
    return this.store.run(async tx=>{const {form}=await this.accessible(tx,uid,formId,true); requireThat(form.status==='DRAFT',409,'PUBLISHED_SCHEMA_IMMUTABLE');tx.delete(`forms/${formId}`);return {};});
  }
  async submit(uid:string,formId:string,requestId:string,answers:Record<string,unknown>) {
    return this.store.run(async tx=>{
      const {m,form}=await this.accessible(tx,uid,formId);
      requireThat(m.role==='TEACHER'||m.role==='PRINCIPAL',403,'FORBIDDEN');
      const existing=await tx.get(`forms/${formId}/submissions/${m.schoolId}`);
      if(existing) {
        requireThat(existing.requestId===requestId&&existing.submittedByUid===uid,409,'SCHOOL_ALREADY_SUBMITTED');
        return existing;
      }
      requireThat(form.status==='ACTIVE',409,'FORM_CLOSED');
      requireThat(!form.deadline||Date.parse(form.deadline)>=Date.now(),409,'DEADLINE_PASSED');
      validateAnswers(form.questions,answers);
      const assignment=await tx.get(`forms/${formId}/assignments/${m.schoolId}`);
      const school=await tx.get(`schools/${m.schoolId}`),cluster=await tx.get(`clusters/${m.clusterId}`);
      const feed=await tx.get(`schools/${m.schoolId}/assignedForms/${formId}`);
      const t=now(),count=form.submittedSchoolCount+1,completed=count===form.assignedSchoolCount;
      const submission={formId,schoolId:m.schoolId,clusterId:m.clusterId,schoolNameSnapshot:school?.schoolName,udiseCodeSnapshot:school?.udiseCode,submittedByUid:uid,submittedByName:m.fullName,submittedByRole:m.role,schemaVersion:form.schemaVersion,answers,requestId,submittedAt:t};
      tx.create(`forms/${formId}/submissions/${m.schoolId}`,submission);
      tx.set(`forms/${formId}/assignments/${m.schoolId}`,{...assignment,status:'SUBMITTED',submittedAt:t,submittedBy:uid,submittedByName:m.fullName});
      tx.set(`schools/${m.schoolId}/assignedForms/${formId}`,{...feed,submittedAt:t,submittedByName:m.fullName});
      tx.set(`forms/${formId}`,{...form,submittedSchoolCount:count,status:completed?'COMPLETED':form.status});
      tx.set(`clusters/${m.clusterId}`,{...cluster,submittedCount:(cluster?.submittedCount??0)+1,pendingResponseCount:Math.max(0,(cluster?.pendingResponseCount??0)-1),activeFormCount:Math.max(0,(cluster?.activeFormCount??0)-(completed?1:0))});
      event(tx,`submitted-${formId}-${m.schoolId}`,{eventType:'SCHOOL_SUBMITTED',clusterId:m.clusterId,formId,schoolId:m.schoolId,title:form.title,schoolName:school?.schoolName,excludeUid:uid,ownerUid:cluster?.ownerUid});
      return submission;
    });
  }
  async response(uid:string,formId:string,schoolId:string) {
    const {m}=await this.accessible(this.store,uid,formId);
    requireThat(m.role==='CLUSTER_HEAD'||m.schoolId===schoolId,403,'FORBIDDEN');
    const response=await this.store.get(`forms/${formId}/submissions/${schoolId}`);
    requireThat(response,404,'NOT_FOUND');return response;
  }
}
