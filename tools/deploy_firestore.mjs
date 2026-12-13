/** Deploy only this app's Firestore rules and composite indexes using resource-scoped credentials. */
import { createRequire } from 'node:module';
import { readFileSync, writeFileSync, mkdirSync } from 'node:fs';
import { fileURLToPath } from 'node:url';

const require = createRequire(new URL('../backend/package.json', import.meta.url));
const { initializeApp, applicationDefault, deleteApp } = require('firebase-admin/app');
const { getSecurityRules } = require('firebase-admin/security-rules');
const { v1 } = require('@google-cloud/firestore');
const config = JSON.parse(readFileSync(new URL('../android/app/google-services.json', import.meta.url), 'utf8'));
const projectId = config.project_info.project_id;
process.env.GOOGLE_APPLICATION_CREDENTIALS = process.argv[2] || fileURLToPath(new URL('../backend/service-account.json', import.meta.url));
const app = initializeApp({ projectId, credential: applicationDefault() });
const rules = getSecurityRules(app);
const backupDir = new URL('../.tools/firebase-backup/', import.meta.url);
mkdirSync(backupDir, { recursive: true });
try {
  const previous = await rules.getFirestoreRuleset();
  const source = readFileSync(new URL('../firebase/firestore.rules', import.meta.url), 'utf8');
  const prior = previous.source.map(file => file.content).join('\n');
  if (prior.replace(/\s+/g, '') !== source.replace(/\s+/g, '')) {
    writeFileSync(new URL(`firestore-${Date.now()}.json`, backupDir), JSON.stringify({name:previous.name,source:previous.source},null,2));
    const published = await rules.releaseFirestoreRulesetFromSource(source);
    console.log(JSON.stringify({projectId,rules:'published',ruleset:published.name}));
  } else console.log(JSON.stringify({projectId,rules:'already current'}));

  const client = new v1.FirestoreAdminClient();
  const definitions = JSON.parse(readFileSync(new URL('../firebase/firestore.indexes.json', import.meta.url), 'utf8'));
  const groups = [...new Set(definitions.indexes.map(index => index.collectionGroup))];
  const existing = new Map(await Promise.all(groups.map(async group => {
    const [indexes] = await client.listIndexes({parent:`projects/${projectId}/databases/(default)/collectionGroups/${group}`});
    return [group,indexes];
  })));
  let created = 0;
  for (const index of definitions.indexes) {
    const fields = index.fields;
    const matches = existing.get(index.collectionGroup).some(current => {
      const actual = current.fields.filter(field => field.fieldPath !== '__name__');
      return current.queryScope === index.queryScope && JSON.stringify(actual.map(f=>({fieldPath:f.fieldPath,order:f.order}))) === JSON.stringify(fields);
    });
    if (matches) continue;
    await client.createIndex({parent:`projects/${projectId}/databases/(default)/collectionGroups/${index.collectionGroup}`,index:{queryScope:index.queryScope,fields}});
    created++;
    console.log(JSON.stringify({projectId,collection:index.collectionGroup,index:'creation requested'}));
  }
  console.log(JSON.stringify({projectId,indexesCreated:created,indexes:'may require build time before queries succeed'}));
  await client.close();
} catch(error) {
  console.error(JSON.stringify({projectId,status:'deployment incomplete',code:String(error.code??'UNKNOWN'),message:String(error.message??'').replace(/https?:\/\/\S+/g,'[provider link]').slice(0,400)}));
  process.exitCode=1;
} finally {await deleteApp(app);}
