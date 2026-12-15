import type { Question, RecordData } from '../types/models.js';
import { formatAnswer, sanitizeFormula } from './exportSheet.js';
export function cell(value:unknown):string {
  const s=sanitizeFormula(value);
  return `"${s.replace(/"/g,'""')}"`;
}
export function csv(form:RecordData,submissions:RecordData[]) {
  const questions=form.questions as Question[];
  const lines=[['शाळा','UDISE+','सादर करणारे','पद','दिनांक',...questions.map(q=>q.title)]];
  for(const s of submissions) lines.push([s.schoolNameSnapshot,s.udiseCodeSnapshot,s.submittedByName,s.submittedByRole,s.submittedAt,...questions.map(q=>formatAnswer(q,s.answers[q.questionId],'mr'))]);
  return '\uFEFF'+lines.map(row=>row.map(cell).join(',')).join('\r\n');
}
