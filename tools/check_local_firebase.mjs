import { createRequire } from 'node:module';
import { readFileSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

const require = createRequire(new URL('../backend/package.json', import.meta.url));
const { initializeApp, applicationDefault, deleteApp } = require('firebase-admin/app');
const { getAuth } = require('firebase-admin/auth');
const { getFirestore } = require('firebase-admin/firestore');
const config = JSON.parse(readFileSync(new URL('../android/app/google-services.json', import.meta.url), 'utf8'));
const credentialFile = process.argv[2] || fileURLToPath(new URL('../backend/service-account.json', import.meta.url));
const projectId = config.project_info.project_id;
process.env.GOOGLE_APPLICATION_CREDENTIALS = credentialFile;
const app = initializeApp({ projectId, credential: applicationDefault() });
let failed = false;
const checks = await Promise.allSettled([
  getAuth(app).getUser('_kendrasathi_local_permission_probe_').catch(error => {
    if (error.code !== 'auth/user-not-found') throw error;
  }),
  getFirestore(app).doc('_diagnostics/local-connectivity').get()
]);
for (const [index, result] of checks.entries()) {
  const service = index === 0 ? 'Firebase Authentication Admin' : 'Cloud Firestore';
  const ok = result.status === 'fulfilled';
  if (!ok) failed = true;
  console.log(JSON.stringify({ projectId, service, status: ok ? 'accessible' : 'unavailable', ...(!ok ? { code: String(result.reason?.code ?? 'UNKNOWN'), message: String(result.reason?.message ?? 'Access check failed').replace(/https?:\/\/\S+/g, '[provider setup link]') } : {}) }));
}
await deleteApp(app);
process.exitCode = failed ? 1 : 0;
