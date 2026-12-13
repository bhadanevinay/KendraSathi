import { getFirestore, FieldPath, type Firestore, type Transaction as FirestoreTransaction } from 'firebase-admin/firestore';
import type { RecordData } from '../types/models.js';

export interface Filter { field: string; op: '==' | '<=' | 'in'; value: unknown }
export interface Reader {
  get(path: string): Promise<RecordData | undefined>;
  list(collection: string, filters?: Filter[], limit?: number, after?: string): Promise<RecordData[]>;
}
export interface Transaction extends Reader {
  set(path: string, data: RecordData): void;
  create(path: string, data: RecordData): void;
  delete(path: string): void;
}
export interface Store extends Reader { run<T>(fn: (tx: Transaction) => Promise<T>): Promise<T> }

export class FirebaseStore implements Store {
  constructor(readonly db: Firestore = getFirestore()) {}
  async get(path: string) { return (await this.db.doc(path).get()).data(); }
  query(collection: string, filters: Filter[] = [], limit = 100, after?: string) {
    let query: FirebaseFirestore.Query = this.db.collection(collection);
    for (const f of filters) query = query.where(f.field, f.op, f.value);
    query = query.orderBy(FieldPath.documentId()).limit(Math.min(limit, 201));
    return after ? query.startAfter(after) : query;
  }
  async list(collection: string, filters: Filter[] = [], limit = 100, after?: string) {
    return (await this.query(collection, filters, limit, after).get()).docs.map(d => ({ ...d.data(), id: d.id }));
  }
  async run<T>(fn: (tx: Transaction) => Promise<T>): Promise<T> {
    return this.db.runTransaction(async (tx: FirestoreTransaction) => fn({
      get: async p => (await tx.get(this.db.doc(p))).data(),
      list: async (p, f, n, a) => (await tx.get(this.query(p, f, n, a))).docs.map(d => ({...d.data(), id: d.id})),
      set: (p, d) => { tx.set(this.db.doc(p), d); },
      create: (p, d) => { tx.create(this.db.doc(p), d); },
      delete: p => { tx.delete(this.db.doc(p)); }
    }));
  }
}
