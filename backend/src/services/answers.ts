import type { Question } from '../types/models.js';
import { requireThat } from '../utils/errors.js';
export function validateAnswers(questions:Question[],answers:Record<string,unknown>) {
  const ids=new Set(questions.map(q=>q.questionId));
  requireThat(Object.keys(answers).every(k=>ids.has(k)),400,'INVALID_ANSWERS');
  for(const q of questions) {
    const a=answers[q.questionId],empty=a===undefined||a===null||a===''||(Array.isArray(a)&&a.length===0);
    requireThat(!q.required||!empty,400,'REQUIRED_ANSWER');
    if(empty)continue;
    let valid=false;
    switch(q.type) {
      case 'SHORT_TEXT': case 'LONG_TEXT': valid=typeof a==='string'&&a.trim().length>0&&a.length<=q.maxLength;break;
      case 'NUMBER': valid=typeof a==='number'&&Number.isFinite(a)&&(q.min==null||a>=q.min)&&(q.max==null||a<=q.max);break;
      case 'BOOLEAN':valid=typeof a==='boolean';break;
      case 'DATE': valid=typeof a==='string'&&/^\d{4}-\d{2}-\d{2}$/.test(a)&&!Number.isNaN(Date.parse(a))&&new Date(a).toISOString().startsWith(a);break;
      case 'TIME':valid=typeof a==='string'&&/^([01]\d|2[0-3]):[0-5]\d$/.test(a);break;
      case 'SINGLE_CHOICE':case 'DROPDOWN':valid=typeof a==='string'&&q.options.some(o=>o.id===a);break;
      case 'MULTIPLE_CHOICE':valid=Array.isArray(a)&&a.length<=20&&new Set(a).size===a.length&&a.every(x=>q.options.some(o=>o.id===x));break;
    }
    requireThat(valid,400,'INVALID_ANSWER');
  }
  requireThat(Buffer.byteLength(JSON.stringify(answers),'utf8')<200_000,400,'RESPONSE_TOO_LARGE');
}
