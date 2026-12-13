import { createHash, randomUUID } from 'node:crypto';
import type { Identity, Membership, RecordData } from '../types/models.js';
import type { Reader, Transaction } from '../repositories/store.js';
import { requireThat } from '../utils/errors.js';
export const now = () => new Date().toISOString();
export const newId = (): string => randomUUID();
export const normalized = (s: string) => s.normalize('NFKC').trim().toLocaleLowerCase().replace(/\s+/g, ' ');
export const uniqueKey = (s: string) => createHash('sha256').update(normalized(s)).digest('hex');
export async function membership(reader: Reader, uid: string, head = false): Promise<Membership> {
  const m = await reader.get(`memberships/${uid}`) as Membership | undefined;
  requireThat(m?.status === 'APPROVED',403,'MEMBERSHIP_REQUIRED');
  requireThat(!head || m.role === 'CLUSTER_HEAD',403,'FORBIDDEN');
  const cluster = await reader.get(`clusters/${m.clusterId}`);
  requireThat(cluster?.status==='ACTIVE' && (m.role!=='CLUSTER_HEAD'||cluster.ownerUid===uid),403,'FORBIDDEN');
  if (m.schoolId) {const s=await reader.get(`schools/${m.schoolId}`); requireThat(s?.status==='ACTIVE' && s.clusterId===m.clusterId,403,'SCHOOL_INACTIVE');}
  return m;
}
export function profile(identity: Identity, fullName = identity.name, phoneNumber = ''): RecordData {
  return {uid:identity.uid,fullName,email:identity.email,photoUrl:identity.picture,phoneNumber,preferredLanguage:'mr',updatedAt:now(),createdAt:now()};
}
export function audit(tx: Transaction, uid: string, clusterId: string, action: string, resourceId: string) {
  tx.create(`auditLogs/${newId()}`,{actorUid:uid,clusterId,action,resourceId,timestamp:now()});
}
export function event(tx: Transaction, eventId: string, data: RecordData) {
  tx.create(`notificationOutbox/${eventId}`,{eventId,...data,status:'PENDING',attemptCount:0,nextAttemptAt:now(),createdAt:now(),leaseUntil:null,cursor:'',recipientComplete:false});
}
