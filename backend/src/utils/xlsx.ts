import { deflateRawSync } from 'node:zlib';
import type { RecordData } from '../types/models.js';
import { buildExportSheet, sanitizeFormula, type ExportRow, type Lang } from './exportSheet.js';

const CRC_TABLE = Uint32Array.from({ length: 256 }, (_, n) => {
  let c = n;
  for (let k = 0; k < 8; k++) c = (c & 1) ? (0xedb88320 ^ (c >>> 1)) : (c >>> 1);
  return c >>> 0;
});

function crc32(buf: Buffer): number {
  let c = 0xffffffff;
  for (let i = 0; i < buf.length; i++) c = CRC_TABLE[(c ^ buf[i]!) & 0xff]! ^ (c >>> 8);
  return (c ^ 0xffffffff) >>> 0;
}

function zipFiles(entries: Array<{ name: string; data: Buffer }>): Buffer {
  const locals: Buffer[] = [];
  const centrals: Buffer[] = [];
  let offset = 0;
  for (const entry of entries) {
    const nameBuf = Buffer.from(entry.name, 'utf8');
    const compressed = deflateRawSync(entry.data);
    const crc = crc32(entry.data);
    const local = Buffer.alloc(30 + nameBuf.length);
    local.writeUInt32LE(0x04034b50, 0);
    local.writeUInt16LE(20, 4);
    local.writeUInt16LE(0x0800, 6);
    local.writeUInt16LE(8, 8);
    local.writeUInt32LE(crc, 14);
    local.writeUInt32LE(compressed.length, 18);
    local.writeUInt32LE(entry.data.length, 22);
    local.writeUInt16LE(nameBuf.length, 26);
    nameBuf.copy(local, 30);
    locals.push(local, compressed);

    const central = Buffer.alloc(46 + nameBuf.length);
    central.writeUInt32LE(0x02014b50, 0);
    central.writeUInt16LE(20, 4);
    central.writeUInt16LE(20, 6);
    central.writeUInt16LE(0x0800, 8);
    central.writeUInt16LE(8, 10);
    central.writeUInt32LE(crc, 16);
    central.writeUInt32LE(compressed.length, 20);
    central.writeUInt32LE(entry.data.length, 24);
    central.writeUInt16LE(nameBuf.length, 28);
    central.writeUInt32LE(offset, 42);
    nameBuf.copy(central, 46);
    centrals.push(central);
    offset += local.length + compressed.length;
  }
  const centralBuf = Buffer.concat(centrals);
  const eocd = Buffer.alloc(22);
  eocd.writeUInt32LE(0x06054b50, 0);
  eocd.writeUInt16LE(entries.length, 8);
  eocd.writeUInt16LE(entries.length, 10);
  eocd.writeUInt32LE(centralBuf.length, 12);
  eocd.writeUInt32LE(offset, 16);
  return Buffer.concat([...locals, centralBuf, eocd]);
}

function xmlEscape(value: string): string {
  return value
    .replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F]/g, '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

function colRef(index: number): string {
  let n = index + 1;
  let out = '';
  while (n > 0) {
    const rem = (n - 1) % 26;
    out = String.fromCharCode(65 + rem) + out;
    n = Math.floor((n - 1) / 26);
  }
  return out;
}

function cellXml(rowIdx: number, colIdx: number, value: string | number, style: number): string {
  const ref = `${colRef(colIdx)}${rowIdx}`;
  if (typeof value === 'number' && Number.isFinite(value)) return `<c r="${ref}" s="${style}" t="n"><v>${value}</v></c>`;
  const safe = xmlEscape(sanitizeFormula(value));
  const space = /^\s|\s$/.test(safe) ? ' xml:space="preserve"' : '';
  return `<c r="${ref}" s="${style}" t="inlineStr"><is><t${space}>${safe}</t></is></c>`;
}

function rowToCells(serial: number, row: ExportRow, lang: Lang): Array<string | number> {
  const statusLabel = row.status === 'SUBMITTED'
    ? (lang === 'en' ? 'Submitted' : 'सादर')
    : (lang === 'en' ? 'Pending' : 'प्रलंबित');
  return [serial, row.schoolName, row.udiseCode || '—', statusLabel, row.submittedByName || '—', row.submittedByRole || '—', row.submittedAt || '—', ...row.answers];
}

const CONTENT_TYPES = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
  <Override PartName="/xl/worksheets/sheet1.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>
  <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
</Types>`;

const ROOT_RELS = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>`;

const WORKBOOK = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
  <sheets><sheet name="KendraSathi" sheetId="1" r:id="rId1"/></sheets>
</workbook>`;

const WORKBOOK_RELS = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/>
  <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
</Relationships>`;

const STYLES = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <fonts count="5">
    <font><sz val="11"/><color rgb="FF302D2C"/><name val="Noto Sans Devanagari"/></font>
    <font><b/><sz val="11"/><color rgb="FFFFFFFF"/><name val="Noto Sans Devanagari"/></font>
    <font><b/><sz val="11"/><color rgb="FF302D2C"/><name val="Noto Sans Devanagari"/></font>
    <font><b/><sz val="14"/><color rgb="FF302D2C"/><name val="Noto Sans Devanagari"/></font>
    <font><b/><sz val="11"/><color rgb="FF9A421D"/><name val="Noto Sans Devanagari"/></font>
  </fonts>
  <fills count="7">
    <fill><patternFill patternType="none"/></fill>
    <fill><patternFill patternType="gray125"/></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FF302D2C"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFCFAF7"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFFE2CB"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFFFF6EE"/></patternFill></fill>
    <fill><patternFill patternType="solid"><fgColor rgb="FFEAF3EE"/></patternFill></fill>
  </fills>
  <borders count="2">
    <border><left/><right/><top/><bottom/><diagonal/></border>
    <border><left style="thin"><color rgb="FFD6CFC9"/></left><right style="thin"><color rgb="FFD6CFC9"/></right><top style="thin"><color rgb="FFD6CFC9"/></top><bottom style="thin"><color rgb="FFD6CFC9"/></bottom></border>
  </borders>
  <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
  <cellXfs count="8">
    <xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
    <xf numFmtId="0" fontId="3" fillId="0" borderId="0" xfId="0" applyFont="1" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="2" fillId="6" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="1" fillId="2" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment horizontal="left" vertical="center" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="0" fillId="0" borderId="1" xfId="0" applyBorder="1" applyAlignment="1"><alignment vertical="top" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="0" fillId="3" borderId="1" xfId="0" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="top" wrapText="1"/></xf>
    <xf numFmtId="0" fontId="4" fillId="4" borderId="1" xfId="0" applyFont="1" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="center"/></xf>
    <xf numFmtId="0" fontId="0" fillId="5" borderId="1" xfId="0" applyFill="1" applyBorder="1" applyAlignment="1"><alignment vertical="top" wrapText="1"/></xf>
  </cellXfs>
</styleSheet>`;

export function xlsx(form: RecordData, assignments: RecordData[], submissions: RecordData[], lang: Lang = 'mr'): Buffer {
  const sheet = buildExportSheet(form, assignments, submissions, lang);
  const colCount = Math.max(1, sheet.headers.length);
  const lastCol = colRef(colCount - 1);
  const widths = sheet.headers.map((h, i) => {
    const base = i === 0 ? 7 : i === 1 ? 26 : i === 2 ? 15 : i === 3 ? 13 : 18;
    const maxData = Math.max(
      h.length,
      ...sheet.submittedRows.map(r => String(rowToCells(1, r, lang)[i] ?? '').length),
      ...sheet.pendingRows.map(r => String(rowToCells(1, r, lang)[i] ?? '').length)
    );
    return Math.min(40, Math.max(base, Math.min(maxData + 3, 36)));
  });
  const colsXml = widths.map((w, i) => `<col min="${i + 1}" max="${i + 1}" width="${w}" customWidth="1"/>`).join('');

  const rowsXml: string[] = [];
  const merges: string[] = [`A1:${lastCol}1`, `A2:${lastCol}2`];
  const emitFullRow = (rowNum: number, text: string, style: number, height: number) => {
    const cells = Array.from({ length: colCount }, (_, c) => cellXml(rowNum, c, c === 0 ? text : '', style)).join('');
    rowsXml.push(`<row r="${rowNum}" ht="${height}" customHeight="1">${cells}</row>`);
  };
  emitFullRow(1, sheet.title, 1, 26);
  emitFullRow(2, sheet.subtitle, 2, 22);
  rowsXml.push(`<row r="3" ht="10" customHeight="1"/>`);
  rowsXml.push(`<row r="4" ht="28" customHeight="1">${sheet.headers.map((h, c) => cellXml(4, c, h, 3)).join('')}</row>`);

  let rowNum = 5;
  sheet.submittedRows.forEach((row, idx) => {
    const style = idx % 2 === 0 ? 4 : 5;
    const cells = rowToCells(idx + 1, row, lang).map((v, c) => cellXml(rowNum, c, v, style)).join('');
    rowsXml.push(`<row r="${rowNum}">${cells}</row>`);
    rowNum++;
  });

  merges.push(`A${rowNum}:${lastCol}${rowNum}`);
  emitFullRow(rowNum, sheet.pendingTitle, 6, 24);
  rowNum++;

  sheet.pendingRows.forEach((row, idx) => {
    const cells = rowToCells(idx + 1, row, lang).map((v, c) => cellXml(rowNum, c, v, 7)).join('');
    rowsXml.push(`<row r="${rowNum}">${cells}</row>`);
    rowNum++;
  });

  const sheetXml = `<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
  <sheetPr><pageSetUpPr fitToPage="1"/></sheetPr>
  <sheetViews><sheetView tabSelected="1" workbookViewId="0"><pane ySplit="4" topLeftCell="A5" activePane="bottomLeft" state="frozen"/></sheetView></sheetViews>
  <cols>${colsXml}</cols>
  <sheetData>${rowsXml.join('')}</sheetData>
  <mergeCells count="${merges.length}">${merges.map(m => `<mergeCell ref="${m}"/>`).join('')}</mergeCells>
  <pageMargins left="0.4" right="0.4" top="0.5" bottom="0.5" header="0.3" footer="0.3"/>
  <pageSetup paperSize="9" orientation="landscape" fitToWidth="1" fitToHeight="0"/>
</worksheet>`;

  return zipFiles([
    { name: '[Content_Types].xml', data: Buffer.from(CONTENT_TYPES, 'utf8') },
    { name: '_rels/.rels', data: Buffer.from(ROOT_RELS, 'utf8') },
    { name: 'xl/workbook.xml', data: Buffer.from(WORKBOOK, 'utf8') },
    { name: 'xl/_rels/workbook.xml.rels', data: Buffer.from(WORKBOOK_RELS, 'utf8') },
    { name: 'xl/styles.xml', data: Buffer.from(STYLES, 'utf8') },
    { name: 'xl/worksheets/sheet1.xml', data: Buffer.from(sheetXml, 'utf8') }
  ]);
}
