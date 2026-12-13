/** Opportunistic bounded retries while the server is awake. No inbound keep-alive traffic. */
export class NotificationDispatcher {
  private active?:Promise<void>;
  private timer?:ReturnType<typeof setTimeout>;
  private again=false;
  private remaining=0;
  private closed=false;
  constructor(private drain:()=>Promise<number|null>,private report:()=>void=()=>{},private retries=5) {}
  kick():Promise<void> {
    this.remaining=this.retries;
    return this.run();
  }
  private run():Promise<void> {
    if(this.closed)return Promise.resolve();
    if(this.active){this.again=true;return this.active;}
    if(this.timer)clearTimeout(this.timer);
    this.timer=undefined;
    this.active=this.flush().finally(()=>{this.active=undefined;});
    return this.active;
  }
  private async flush() {
    let due:number|null=null;
    do {
      this.again=false;
      try{due=await this.drain();}catch{this.report();due=Date.now()+30_000;}
    }while(this.again&&!this.closed);
    if(due!==null&&this.remaining>0&&!this.closed) {
      this.remaining--;
      this.timer=setTimeout(()=>{void this.run().catch(this.report);},Math.max(250,due-Date.now()));
      this.timer.unref();
    }
  }
  close(){this.closed=true;if(this.timer)clearTimeout(this.timer);}
}
