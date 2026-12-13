import { initializeFirebase, pushSender, verifyToken } from './config/firebase.js';
import { FirebaseStore } from './repositories/store.js';
import { Outbox } from './notifications/outbox.js';
import { createApp,logger } from './app.js';
initializeFirebase();
const store=new FirebaseStore(),outbox=new Outbox(store,pushSender);
const server=createApp(store,verifyToken,()=>outbox.drain()).listen(Number(process.env.PORT??10000),process.env.HOST??'0.0.0.0',()=>{
  logger.info({port:Number(process.env.PORT??10000)},'KendraSathi listening');
  void outbox.drain().catch(()=>logger.error({code:'OUTBOX_RETRY'},'startup dispatch deferred'));
});
process.on('SIGTERM',()=>server.close());
