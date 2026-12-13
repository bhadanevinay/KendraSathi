export type Role = 'CLUSTER_HEAD' | 'TEACHER' | 'PRINCIPAL';
export type Status = 'PENDING' | 'APPROVED' | 'REJECTED' | 'SUSPENDED';
export interface Identity { uid: string; name: string; email: string; picture: string }
export interface Membership { userId: string; role: Role; clusterId: string; schoolId: string | null; status: Status; fullName: string; [key: string]: unknown }
export type RecordData = Record<string, any>;
export interface Question {
  questionId: string; title: string; type: 'SHORT_TEXT'|'LONG_TEXT'|'NUMBER'|'SINGLE_CHOICE'|'MULTIPLE_CHOICE'|'DROPDOWN'|'DATE'|'TIME'|'BOOLEAN';
  required: boolean; placeholder: string; options: {id: string; label: string}[];
  min?: number | null; max?: number | null; maxLength: number;
}
export interface FormInput { title: string; description: string; deadline: string | null; schoolIds: string[]; allSchools: boolean; questions: Question[] }
