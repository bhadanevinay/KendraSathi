import assert from 'node:assert/strict';
import { test } from 'node:test';
import { inflateRawSync } from 'node:zlib';
import request from 'supertest';
import { MemoryStore } from './memory.js';
import { createApp } from '../src/app.js';
import { buildExportSheet } from '../src/utils/exportSheet.js';
import { xlsx } from '../src/utils/xlsx.js';

function unzipEntries(buf: Buffer): Map<string, string> {
  const out = new Map<string, string>();
  let offset = 0;
  while (offset + 30 <= buf.length && buf.readUInt32LE(offset) === 0x04034b50) {
    const compressedSize = buf.readUInt32LE(offset + 18);
    const nameLen = buf.readUInt16LE(offset + 26);
    const extraLen = buf.readUInt16LE(offset + 28);
    const name = buf.subarray(offset + 30, offset + 30 + nameLen).toString('utf8');
    const dataStart = offset + 30 + nameLen + extraLen;
    const raw = inflateRawSync(buf.subarray(dataStart, dataStart + compressedSize));
    out.set(name, raw.toString('utf8'));
    offset = dataStart + compressedSize;
  }
  return out;
}

function seedFixture() {
  const store = new MemoryStore();
  store.data.set('users/head', { userId: 'head', preferredLanguage: 'mr' });
  store.data.set('clusters/c1', { clusterId: 'c1', ownerUid: 'head', status: 'ACTIVE' });
  store.data.set('memberships/head', { userId: 'head', clusterId: 'c1', role: 'CLUSTER_HEAD', status: 'APPROVED' });

  const form = {
    formId: 'f1',
    clusterId: 'c1',
    createdBy: 'head',
    title: 'शालेय पटसंख्या अहवाल',
    status: 'ACTIVE',
    questions: [
      { questionId: 'q1', title: 'एकूण विद्यार्थी', type: 'NUMBER', required: true, order: 1, options: [] },
      { questionId: 'q2', title: 'पिण्याचे पाणी', type: 'BOOLEAN', required: true, order: 2, options: [] },
      {
        questionId: 'q3',
        title: 'सुविधा',
        type: 'MULTIPLE_CHOICE',
        required: false,
        order: 3,
        options: [
          { id: 'o1', label: 'ग्रंथालय' },
          { id: 'o2', label: 'प्रयोगशाळा' }
        ]
      },
      { questionId: 'q4', title: 'टिप्पणी', type: 'SHORT_TEXT', required: false, order: 4, options: [] }
    ]
  };
  store.data.set('forms/f1', form);

  const assignments = [
    {
      schoolId: 's_pending_z',
      schoolNameSnapshot: 'झेड. पी. शाळा वाडी',
      udiseCodeSnapshot: '27010100003',
      status: 'PENDING',
      submittedAt: null,
      submittedByName: null
    },
    {
      schoolId: 's_sub_b',
      schoolNameSnapshot: 'जिल्हा परिषद शाळा बोरगाव',
      udiseCodeSnapshot: '27010100002',
      status: 'SUBMITTED',
      submittedAt: '2026-12-10T05:30:00.000Z',
      submittedBy: 't2',
      submittedByName: 'सुनील पाटील'
    },
    {
      schoolId: 's_sub_a',
      schoolNameSnapshot: 'अंगणवाडी प्राथमिक शाळा आंबेगाव',
      udiseCodeSnapshot: '27010100001',
      status: 'SUBMITTED',
      submittedAt: '2026-12-10T06:00:00.000Z',
      submittedBy: 't1',
      submittedByName: 'मीरा देशमुख'
    },
    {
      schoolId: 's_pending_a',
      schoolNameSnapshot: 'आदर्श विद्यालय कोपर्डे',
      udiseCodeSnapshot: '27010100000',
      status: 'PENDING',
      submittedAt: null,
      submittedByName: null
    }
  ];
  for (const a of assignments) store.data.set(`forms/f1/assignments/${a.schoolId}`, a);

  const submissions = [
    {
      schoolId: 's_sub_b',
      submittedByName: 'सुनील पाटील',
      submittedByRole: 'TEACHER',
      submittedAt: '2026-12-10T05:30:00.000Z',
      answers: { q1: 45, q2: false, q3: ['o1'], q4: 'सर्व व्यवस्थित' }
    },
    {
      schoolId: 's_sub_a',
      submittedByName: 'मीरा देशमुख',
      submittedByRole: 'PRINCIPAL',
      submittedAt: '2026-12-10T06:00:00.000Z',
      answers: { q1: 120, q2: true, q3: ['o1', 'o2'], q4: '=1+1' }
    }
  ];
  for (const s of submissions) store.data.set(`forms/f1/submissions/${s.schoolId}`, s);

  return { store, form, assignments, submissions };
}

test('buildExportSheet sorts school-wise with pending schools at the end and formats roles/answers', () => {
  const { form, assignments, submissions } = seedFixture();
  const sheetMr = buildExportSheet(form, assignments, submissions, 'mr');

  assert.deepEqual(
    sheetMr.submittedRows.map(r => r.schoolId),
    ['s_sub_a', 's_sub_b']
  );
  assert.deepEqual(
    sheetMr.pendingRows.map(r => r.schoolId),
    ['s_pending_a', 's_pending_z']
  );
  assert.equal(sheetMr.pendingTitle, 'प्रलंबित शाळा (2)');
  assert.equal(sheetMr.submittedRows[0]?.submittedByRole, 'मुख्याध्यापक');
  assert.deepEqual(sheetMr.submittedRows[0]?.answers, [120, 'होय', 'ग्रंथालय; प्रयोगशाळा', '=1+1']);
  assert.equal(sheetMr.submittedRows[1]?.answers[1], 'नाही');

  const sheetEn = buildExportSheet(form, assignments, submissions, 'en');
  assert.equal(sheetEn.pendingTitle, 'Pending Schools (2)');
  assert.equal(sheetEn.submittedRows[0]?.submittedByRole, 'Principal');
  assert.equal(sheetEn.submittedRows[0]?.answers[1], 'Yes');
  assert.equal(sheetEn.submittedRows[1]?.answers[1], 'No');
});

test('xlsx builds landscape workbook with Marathi text, formula escaping, and pending banner at end', () => {
  const { form, assignments, submissions } = seedFixture();
  const buf = xlsx(form, assignments, submissions, 'mr');
  assert.equal(buf.subarray(0, 2).toString('utf8'), 'PK');

  const entries = unzipEntries(buf);
  assert.ok(entries.has('[Content_Types].xml'));
  assert.ok(entries.has('xl/workbook.xml'));
  assert.ok(entries.has('xl/styles.xml'));
  const sheetXml = entries.get('xl/worksheets/sheet1.xml') ?? '';

  assert.ok(sheetXml.includes('orientation="landscape"'));
  assert.ok(sheetXml.includes('paperSize="9"'));
  assert.ok(sheetXml.includes('ySplit="4"'));
  assert.ok(sheetXml.includes("'=1+1"));
  assert.ok(sheetXml.includes('प्रलंबित शाळा (2)'));

  const firstSubIdx = sheetXml.indexOf('अंगणवाडी प्राथमिक शाळा आंबेगाव');
  const secondSubIdx = sheetXml.indexOf('जिल्हा परिषद शाळा बोरगाव');
  const pendingBannerIdx = sheetXml.indexOf('प्रलंबित शाळा (2)');
  const firstPendingIdx = sheetXml.indexOf('आदर्श विद्यालय कोपर्डे');
  const secondPendingIdx = sheetXml.indexOf('झेड. पी. शाळा वाडी');
  assert.ok(firstSubIdx > 0 && secondSubIdx > firstSubIdx);
  assert.ok(pendingBannerIdx > secondSubIdx);
  assert.ok(firstPendingIdx > pendingBannerIdx && secondPendingIdx > firstPendingIdx);
});

test('HTTP responses and export endpoints return enriched answers and XLSX/CSV payloads', async () => {
  const { store } = seedFixture();
  const app = createApp(store, async token => {
    if (token === 'head') return { uid: 'head', name: 'Head', email: 'head@example.test', picture: '' };
    throw new Error('unauthorized');
  });

  const respRes = await request(app).get('/api/v1/forms/f1/responses?limit=50').set('Authorization', 'Bearer head');
  assert.equal(respRes.status, 200);
  const items = respRes.body.data.items as Array<Record<string, any>>;
  assert.equal(items.length, 4);
  const subA = items.find(i => i.schoolId === 's_sub_a');
  assert.equal(subA?.submittedByRole, 'PRINCIPAL');
  assert.equal(subA?.answers?.q1, 120);
  const pendA = items.find(i => i.schoolId === 's_pending_a');
  assert.equal(pendA?.status, 'PENDING');
  assert.equal(pendA?.answers, undefined);

  const exportXlsx = await request(app)
    .get('/api/v1/forms/f1/export')
    .set('Authorization', 'Bearer head')
    .buffer(true)
    .parse((res, cb) => {
      const chunks: Buffer[] = [];
      res.on('data', (chunk: Buffer) => chunks.push(chunk));
      res.on('end', () => cb(null, Buffer.concat(chunks)));
    });
  assert.equal(exportXlsx.status, 200);
  assert.match(String(exportXlsx.headers['content-type']), /spreadsheetml\.sheet/);
  assert.match(String(exportXlsx.headers['content-disposition']), /KendraSathi-f1\.xlsx/);
  const bodyBuf = exportXlsx.body as Buffer;
  assert.equal(bodyBuf.subarray(0, 2).toString('utf8'), 'PK');
  assert.ok((unzipEntries(bodyBuf).get('xl/worksheets/sheet1.xml') ?? '').includes('शालेय पटसंख्या अहवाल'));

  const exportCsv = await request(app).get('/api/v1/forms/f1/export?format=csv').set('Authorization', 'Bearer head');
  assert.equal(exportCsv.status, 200);
  assert.match(String(exportCsv.headers['content-type']), /text\/csv/);
  assert.match(String(exportCsv.headers['content-disposition']), /KendraSathi-f1\.csv/);
});
