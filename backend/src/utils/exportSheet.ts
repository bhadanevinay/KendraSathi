import type { Question, RecordData } from '../types/models.js';

export type Lang = 'mr' | 'en';
export interface ExportRow {
  schoolId: string;
  schoolName: string;
  udiseCode: string;
  status: 'SUBMITTED' | 'PENDING';
  submittedByName: string;
  submittedByRole: string;
  submittedAt: string;
  answers: Array<string | number>;
}
export interface ExportSheet {
  title: string;
  subtitle: string;
  headers: string[];
  submittedRows: ExportRow[];
  pendingTitle: string;
  pendingRows: ExportRow[];
}

export function sanitizeFormula(value: unknown): string {
  const s = String(value ?? '');
  return /^[\s\u0000-\u001f]*[=+@-]/.test(s) || /^[\t\r\n]/.test(s) ? "'" + s : s;
}

export function formatAnswer(question: Question, value: unknown, lang: Lang = 'mr'): string {
  if (value === undefined || value === null || value === '') return '';
  if (question.type === 'BOOLEAN' && typeof value === 'boolean') {
    return lang === 'en' ? (value ? 'Yes' : 'No') : (value ? 'होय' : 'नाही');
  }
  if (Array.isArray(value)) {
    return value.map(id => question.options.find(o => o.id === id)?.label ?? String(id)).join('; ');
  }
  return question.options.find(o => o.id === value)?.label ?? String(value);
}

export function formatRole(role: unknown, lang: Lang = 'mr'): string {
  if (role === 'TEACHER') return lang === 'en' ? 'Teacher' : 'शिक्षक';
  if (role === 'PRINCIPAL') return lang === 'en' ? 'Principal' : 'मुख्याध्यापक';
  if (role === 'CLUSTER_HEAD') return lang === 'en' ? 'Cluster Head' : 'केंद्रप्रमुख';
  return '';
}

export function formatIstDate(iso: unknown): string {
  if (typeof iso !== 'string' || !iso) return '';
  const ts = Date.parse(iso);
  if (Number.isNaN(ts)) return iso;
  return new Intl.DateTimeFormat('en-IN', {
    timeZone: 'Asia/Kolkata',
    day: '2-digit',
    month: 'short',
    year: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false
  }).format(new Date(ts));
}

function compareSchool(a: RecordData, b: RecordData): number {
  const nameA = String(a.schoolNameSnapshot ?? '').trim();
  const nameB = String(b.schoolNameSnapshot ?? '').trim();
  const byName = nameA.localeCompare(nameB, undefined, { sensitivity: 'base', numeric: true });
  if (byName !== 0) return byName;
  const byUdise = String(a.udiseCodeSnapshot ?? '').localeCompare(String(b.udiseCodeSnapshot ?? ''));
  return byUdise !== 0 ? byUdise : String(a.schoolId ?? '').localeCompare(String(b.schoolId ?? ''));
}

export function buildExportSheet(
  form: RecordData,
  assignments: RecordData[],
  submissions: RecordData[],
  lang: Lang = 'mr'
): ExportSheet {
  const questions = (form.questions ?? []) as Question[];
  const bySchool = new Map<string, RecordData>(submissions.map(s => [String(s.schoolId), s]));
  const combined = new Map<string, RecordData>();
  for (const a of assignments) combined.set(String(a.schoolId), a);
  for (const s of submissions) {
    if (!combined.has(String(s.schoolId))) combined.set(String(s.schoolId), { ...s, status: 'SUBMITTED' });
  }
  const all = [...combined.values()].sort(compareSchool);
  const en = lang === 'en';
  const submittedRows: ExportRow[] = [];
  const pendingRows: ExportRow[] = [];

  for (const entry of all) {
    const sub = bySchool.get(String(entry.schoolId));
    const isSubmitted = entry.status === 'SUBMITTED' || Boolean(sub);
    if (isSubmitted) {
      const answersMap = (sub?.answers ?? entry.answers ?? {}) as Record<string, unknown>;
      submittedRows.push({
        schoolId: String(entry.schoolId ?? ''),
        schoolName: String(sub?.schoolNameSnapshot ?? entry.schoolNameSnapshot ?? ''),
        udiseCode: String(sub?.udiseCodeSnapshot ?? entry.udiseCodeSnapshot ?? ''),
        status: 'SUBMITTED',
        submittedByName: String(sub?.submittedByName ?? entry.submittedByName ?? ''),
        submittedByRole: formatRole(sub?.submittedByRole ?? entry.submittedByRole, lang),
        submittedAt: formatIstDate(sub?.submittedAt ?? entry.submittedAt),
        answers: questions.map(q => {
          const raw = answersMap[q.questionId];
          if (q.type === 'NUMBER' && typeof raw === 'number' && Number.isFinite(raw)) return raw;
          const formatted = formatAnswer(q, raw, lang);
          return formatted || '—';
        })
      });
    } else {
      pendingRows.push({
        schoolId: String(entry.schoolId ?? ''),
        schoolName: String(entry.schoolNameSnapshot ?? ''),
        udiseCode: String(entry.udiseCodeSnapshot ?? ''),
        status: 'PENDING',
        submittedByName: '—',
        submittedByRole: '—',
        submittedAt: '—',
        answers: questions.map(() => '—')
      });
    }
  }

  const total = submittedRows.length + pendingRows.length;
  const headers = [
    en ? '#' : 'अ.क्र.',
    en ? 'School' : 'शाळा',
    'UDISE+',
    en ? 'Status' : 'स्थिती',
    en ? 'Submitted By' : 'सादर करणारे',
    en ? 'Role' : 'पद',
    en ? 'Submitted At' : 'दिनांक',
    ...questions.map((q, i) => `${i + 1}. ${q.title}`)
  ];
  const subtitle = en
    ? `Submitted: ${submittedRows.length} / ${total}  |  Pending: ${pendingRows.length}  |  Generated: ${formatIstDate(new Date().toISOString())}`
    : `प्राप्त प्रतिसाद: ${submittedRows.length} / ${total}  |  प्रलंबित शाळा: ${pendingRows.length}  |  दिनांक: ${formatIstDate(new Date().toISOString())}`;
  const pendingTitle = pendingRows.length > 0
    ? (en ? `Pending Schools (${pendingRows.length})` : `प्रलंबित शाळा (${pendingRows.length})`)
    : (en ? 'Pending Schools (0) — All assigned schools submitted' : 'प्रलंबित शाळा (0) — सर्व शाळांनी माहिती सादर केली आहे');

  return {
    title: String(form.title ?? 'KendraSathi'),
    subtitle,
    headers,
    submittedRows,
    pendingTitle,
    pendingRows
  };
}
