import type { Store, Transaction, Filter } from '../src/repositories/store.js';
import type { RecordData } from '../src/types/models.js';
// Test-only serializable transaction store. Production always uses Cloud Firestore.
export class MemoryStore implements Store {
  data=new Map<string,RecordData>();
  private pending:Promise<unknown>=Promise.resolve();
  async get(p:string){return structuredClone(this.data.get(p));}
  async list(p:string,filters:Filter[]=[],limit=100,after?:string) {
    return [...this.data.entries()].filter(([k])=>k.startsWith(p+'/')&&k.split('/').length===p.split('/').length+1)
      .sort(([a],[b])=>a.localeCompare(b)).map(([k,v])=>({...structuredClone(v),id:k.split('/').at(-1)!}))
      .filter(v=>(!after||v.id>after)&&filters.every(f=>f.op==='=='?v[f.field]===f.value:f.op==='in'?(f.value as unknown[]).includes(v[f.field]):v[f.field]<=f.value!)).slice(0,limit);
  }
  run<T>(fn:(tx:Transaction)=>Promise<T>):Promise<T> {
    const result=this.pending.then(async()=>{
      const copy=new Map(this.data),writes:(()=>void)[]=[];
      const tx:Transaction={get:p=>this.get(p),list:(...args)=>this.list(...args),set:(p,d)=>{writes.push(()=>this.data.set(p,structuredClone(d)));},create:(p,d)=>{writes.push(()=>{if(copy.has(p))throw new Error('already exists');this.data.set(p,structuredClone(d));});},delete:p=>{writes.push(()=>this.data.delete(p));}};
      const value=await fn(tx);for(const write of writes)write();return value;
    });
    this.pending=result.catch(()=>{});return result;
  }
}
