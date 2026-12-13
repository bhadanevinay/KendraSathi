/** Validate or send an explicitly requested test to one USB phone; never prints tokens or user records. */
import { createRequire } from 'node:module';
import { readFileSync } from 'node:fs';
import { execFileSync } from 'node:child_process';
import { homedir } from 'node:os';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { randomUUID } from 'node:crypto';
const require=createRequire(new URL('../backend/package.json',import.meta.url));
const {initializeApp,applicationDefault,deleteApp}=require('firebase-admin/app');
const {getFirestore}=require('firebase-admin/firestore');
const {getMessaging}=require('firebase-admin/messaging');
const serial=process.argv[process.argv.indexOf('--serial')+1];
if(!process.argv.includes('--serial')||!serial)throw new Error('Specify the connected phone with --serial SERIAL. Add --send to deliver a real test.');
const adb=join(process.env.ANDROID_HOME??join(homedir(),'AppData/Local/Android/Sdk'),'platform-tools/adb.exe');
const config=JSON.parse(readFileSync(new URL('../android/app/google-services.json',import.meta.url),'utf8'));
process.env.GOOGLE_APPLICATION_CREDENTIALS??=fileURLToPath(new URL('../backend/service-account.json',import.meta.url));
process.env.FIREBASE_PROJECT_ID=config.project_info.project_id;
const app=initializeApp({projectId:process.env.FIREBASE_PROJECT_ID,credential:applicationDefault()});
try {
  const xml=execFileSync(adb,['-s',serial,'exec-out','run-as','in.kendrasathi.app','cat','shared_prefs/device.xml'],{encoding:'utf8'});
  const deviceId=xml.match(/<string name="id">([A-Za-z0-9_-]+)<\/string>/)?.[1];
  if(!deviceId)throw new Error('DEVICE_ID_UNAVAILABLE');
  const db=getFirestore(app);
  const users=await db.collection('users').select().limit(100).get();
  let target;
  for(const user of users.docs) {
    const device=await user.ref.collection('devices').doc(deviceId).get();
    if(device.exists){target={uid:user.id,device:device.data()};break;}
  }
  if(!target?.device?.fcmToken)throw new Error('DEVICE_NOT_REGISTERED');
  const m=(await db.doc(`memberships/${target.uid}`).get()).data();
  if(m?.status!=='APPROVED')throw new Error('MEMBERSHIP_REQUIRED');
  const notificationId=`phone-test-${randomUUID()}`;
  if(!process.argv.includes('--send')) {
    await getMessaging(app).send({token:target.device.fcmToken,data:{notificationId,recipientUid:target.uid,type:'NOTIFICATION_TEST',title:'KendraSathi',body:'Notification connection check'},android:{priority:'high'}},true);
    console.log(JSON.stringify({fcm:'validation accepted',realNotificationSent:false}));
  } else {
    const {FirebaseStore}=await import('../backend/dist/repositories/store.js');
    const {Outbox}=await import('../backend/dist/notifications/outbox.js');
    const {pushSender}=await import('../backend/dist/config/firebase.js');
    const {event}=await import('../backend/dist/services/common.js');
    const store=new FirebaseStore(db);
    await store.run(async tx=>{event(tx,notificationId,{eventType:'NOTIFICATION_TEST',clusterId:m.clusterId,recipientUid:target.uid,recipientDeviceId:deviceId});});
    await new Outbox(store,pushSender).process(notificationId);
    console.log(JSON.stringify({notificationId,realNotificationRequested:true,outboxStatus:(await store.get(`notificationOutbox/${notificationId}`))?.status}));
  }
}catch(error){console.error(JSON.stringify({notificationCheck:'failed',code:error.code??error.message??'UNKNOWN'}));process.exitCode=1;}
finally{await deleteApp(app);}
