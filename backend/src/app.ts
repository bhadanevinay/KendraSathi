import express, { type ErrorRequestHandler } from 'express';
import helmet from 'helmet';
import { rateLimit } from 'express-rate-limit';
import { randomUUID } from 'node:crypto';
import pino from 'pino';
import { ZodError } from 'zod';
import type { Store } from './repositories/store.js';
import type { Identity } from './types/models.js';
import { api } from './routes/api.js';
import { authenticate } from './middleware/auth.js';
import { ApiError } from './utils/errors.js';
export const logger=pino({redact:['authorization','token','fcmToken','privateKey','email','phoneNumber','answers'],level:process.env.NODE_ENV==='test'?'silent':'info'});
export function createApp(store:Store,verify:(token:string)=>Promise<Identity>,drain:()=>Promise<void>=async()=>{}) {
  const app=express();app.disable('x-powered-by');app.set('trust proxy',1);
  app.use(helmet());
  app.use((req,res,next)=>{
    req.requestId=randomUUID();res.set('X-Request-Id',req.requestId);
    const json=res.json.bind(res);
    res.json=((data:unknown)=>json((data as any)?.success!==undefined?data:{success:true,data,requestId:req.requestId})) as typeof res.json;
    res.on('finish',()=>{logger.info({requestId:req.requestId,method:req.method,status:res.statusCode},'request');if(req.identity&&res.statusCode<500)void drain().catch(()=>logger.error({code:'OUTBOX_RETRY'},'notification dispatch deferred'));});next();
  });
  app.use(express.json({limit:'350kb'}));
  app.get('/health',(_req,res)=>res.json({status:'ok'}));
  app.use('/api/v1',rateLimit({windowMs:60_000,limit:120,standardHeaders:'draft-8',legacyHeaders:false,handler:(_req,_res,next)=>next(new ApiError(429,'RATE_LIMITED'))}),authenticate(verify),api(store));
  app.use((_req,_res,next)=>next(new ApiError(404,'NOT_FOUND')));
  const errors:ErrorRequestHandler=(error,req,res,_next)=>{
    const status=error instanceof ApiError?error.status:error instanceof ZodError?400:error?.type==='entity.too.large'?413:error?.type==='entity.parse.failed'?400:503;
    const code=error instanceof ApiError?error.code:error instanceof ZodError?'INVALID_REQUEST':status===413?'REQUEST_TOO_LARGE':status===400?'INVALID_REQUEST':'SERVICE_UNAVAILABLE';
    if(status===503)logger.error({requestId:req.requestId,code},'service operation failed');
    res.status(status).json({success:false,error:{code,message:code},requestId:req.requestId});
  };
  app.use(errors);return app;
}
