import type { Question, RecordData } from '../types/models.js';
export function cell(value:unknown):string {
  let s=String(value??'');
  if(/^[\s\u0000-\u001f]*[=+@-]/.test(s)||/^[\t\r\n]/.test(s))s="'"+s;
  return `"${s.replace(/"/g,'""')}"`;
}
export function csv(form:RecordData,submissions:RecordData[]) {
  const questions=form.questions as Question[];
  const lines=[['शाळा','UDISE+','सादर करणारे','पद','दिनांक',...questions.map(q=>q.title)]];
  for(const s of submissions) lines.push([s.schoolNameSnapshot,s.udiseCodeSnapshot,s.submittedByName,s.submittedByRole,s.submittedAt,...questions.map(q=>{
    const a=s.answers[q.questionId];
    if(Array.isArray(a))return a.map(id=>q.options.find(o=>o.id===id)?.label??id).join('; ');
    return q.options.find(o=>o.id===a)?.label??String(a??'');
  })]);
  return '\uFEFF'+lines.map(row=>row.map(cell).join(',')).join('\r\n');
}
