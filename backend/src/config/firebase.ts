import { applicationDefault, cert, getApps, initializeApp } from 'firebase-admin/app';
import { getAuth } from 'firebase-admin/auth';
import { getMessaging } from 'firebase-admin/messaging';
import type { Identity } from '../types/models.js';
import type { PushSender } from '../notifications/outbox.js';
export function initializeFirebase() {
  if(getApps().length)return;
  const projectId=process.env.FIREBASE_PROJECT_ID?.trim();
  const clientEmail=process.env.FIREBASE_CLIENT_EMAIL?.trim();
  const rawPrivateKey=process.env.FIREBASE_PRIVATE_KEY?.trim().replace(/^(['"])([\s\S]*)\1$/,'$2');
  if(!projectId)throw new Error('FIREBASE_PROJECT_ID is required. See docs/FIREBASE_SETUP.md');
  if(process.env.NODE_ENV==='production'&&(!clientEmail||!rawPrivateKey))throw new Error('Render Firebase Admin credentials are required. See docs/RENDER_DEPLOYMENT.md');
  if(rawPrivateKey&&!clientEmail)throw new Error('FIREBASE_CLIENT_EMAIL is required with FIREBASE_PRIVATE_KEY');
  if(process.env.NODE_ENV==='production'&&process.env.FIRESTORE_EMULATOR_HOST)throw new Error('Emulators are forbidden in production');
  const credential=rawPrivateKey?cert({projectId,clientEmail,privateKey:rawPrivateKey.replace(/\\n/g,'\n')}):applicationDefault();
  initializeApp({projectId,...(!process.env.FIRESTORE_EMULATOR_HOST?{credential}:{})});
}
export async function verifyToken(token:string):Promise<Identity> {
  const decoded=await getAuth().verifyIdToken(token,true);
  if(decoded.firebase?.sign_in_provider!=='google.com'||!decoded.email_verified)throw new Error('GOOGLE_AUTH_REQUIRED');
  return {uid:decoded.uid,name:decoded.name??'',email:decoded.email??'',picture:decoded.picture??''};
}
export const pushSender:PushSender={async send(tokens,data) {
  const result=await getMessaging().sendEachForMulticast({tokens,data,android:{priority:'high',collapseKey:data.notificationId,ttl:86400_000}});
  const invalid:number[]=[];let retry=false;
  result.responses.forEach((r,i)=>{if(!r.success){if(['messaging/registration-token-not-registered','messaging/invalid-registration-token'].includes(r.error?.code??''))invalid.push(i);else retry=true;}});
  return {invalid,retry};
}};
