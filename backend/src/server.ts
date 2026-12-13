import { initializeFirebase, pushSender, verifyToken } from './config/firebase.js';
import { FirebaseStore } from './repositories/store.js';
import { Outbox } from './notifications/outbox.js';
import { NotificationDispatcher } from './notifications/dispatcher.js';
import { createApp,logger } from './app.js';
initializeFirebase();
const store=new FirebaseStore(),outbox=new Outbox(store,pushSender);
const dispatcher=new NotificationDispatcher(()=>outbox.drain(),()=>logger.error({code:'OUTBOX_RETRY'},'notification dispatch deferred'));
const server=createApp(store,verifyToken,()=>dispatcher.kick()).listen(Number(process.env.PORT??10000),process.env.HOST??'0.0.0.0',()=>{
  logger.info({port:Number(process.env.PORT??10000)},'KendraSathi listening');
  void dispatcher.kick().catch(()=>logger.error({code:'OUTBOX_RETRY'},'startup dispatch deferred'));
});
process.on('SIGTERM',()=>{dispatcher.close();server.close();});
