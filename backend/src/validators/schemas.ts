import { z } from 'zod';
export const id = z.string().regex(/^[A-Za-z0-9_-]{1,128}$/);
const text = (n: number) => z.string().trim().min(1).max(n);
const optionalText = (n: number) => z.string().trim().max(n).default('');
export const personal = {fullName: text(120), phoneNumber: z.string().regex(/^[6-9]\d{9}$/)};
export const clusterInput = z.object({ ...personal, clusterName: text(180), district: text(80), taluka: text(80), clusterCode: optionalText(40), address: optionalText(400) }).strict();
export const memberInput = z.object({ ...personal, role: z.enum(['TEACHER','PRINCIPAL']), clusterId: id, schoolId: id }).strict();
export const schoolInput = z.object({ schoolName: text(180), udiseCode: z.union([z.literal(''), z.string().regex(/^\d{11}$/)]).default(''), village: text(100), schoolType: z.enum(['PRIMARY','UPPER_PRIMARY','SECONDARY','HIGHER_SECONDARY','OTHER']), address: optionalText(400), contactNumber: z.union([z.literal(''),z.string().regex(/^[6-9]\d{9}$/)]).default(''), principalName: optionalText(120) }).strict();
export const questionInput = z.object({
  questionId: id, title: text(1000), type: z.enum(['SHORT_TEXT','LONG_TEXT','NUMBER','SINGLE_CHOICE','MULTIPLE_CHOICE','DROPDOWN','DATE','TIME','BOOLEAN']),
  required: z.boolean(), placeholder: optionalText(150), options: z.array(z.object({id, label: text(200)}).strict()).max(20).default([]),
  min: z.number().finite().nullable().optional(), max: z.number().finite().nullable().optional(), maxLength: z.number().int().min(1).max(4000).default(500)
}).strict().superRefine((q, ctx) => {
  if (q.min != null && q.max != null && q.min > q.max) ctx.addIssue({code:'custom',message:'Invalid range'});
  if (['SINGLE_CHOICE','MULTIPLE_CHOICE','DROPDOWN'].includes(q.type) && q.options.length < 2) ctx.addIssue({code:'custom',message:'At least two options required'});
  if (new Set(q.options.map(o=>o.id)).size !== q.options.length || new Set(q.options.map(o=>o.label.toLocaleLowerCase())).size !== q.options.length) ctx.addIssue({code:'custom',message:'Duplicate options'});
});
export const formInput = z.object({title:text(200),description:optionalText(2000),deadline:z.iso.datetime().nullable().default(null),schoolIds:z.array(id).max(100).default([]),allSchools:z.boolean(),questions:z.array(questionInput).min(1).max(50)}).strict().superRefine((f,ctx)=>{
  if(new Set(f.questions.map(q=>q.questionId)).size!==f.questions.length) ctx.addIssue({code:'custom',message:'Duplicate question ID'});
  if(!f.allSchools && f.schoolIds.length===0) ctx.addIssue({code:'custom',message:'Select schools'});
});
export const submissionInput = z.object({requestId:z.uuid(),answers:z.record(id,z.unknown())}).strict();
export const profileInput = z.object(personal).strict();
export const languageInput = z.object({language:z.enum(['mr','en'])}).strict();
export const deviceInput = z.object({deviceId:id,fcmToken:text(4096),language:z.enum(['mr','en'])}).strict();
