import { test } from 'node:test';
import { initializeApp } from 'firebase-admin/app';
import { FirebaseStore } from '../src/repositories/store.js';
import { scenarios } from './scenarios.js';
test('actual Firestore transactions: exactly one school submission and one counter increment',async()=>{
  if(!process.env.FIRESTORE_EMULATOR_HOST)throw new Error('Run npm run test:emulator');
  initializeApp({projectId:'demo-kendrasathi'});
  await scenarios(new FirebaseStore());
});
