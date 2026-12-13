"""Refresh local selectors from Maharashtra's public Common Village Master.
No runtime location API or billing is used. Inspect the resulting diff before release.
"""
import json
from pathlib import Path
from urllib.request import Request, urlopen
from urllib.parse import urlencode
from concurrent.futures import ThreadPoolExecutor

ROOT=Path(__file__).resolve().parents[1]
URL='https://mahavillages.mahabhumi.gov.in/mahvil_urban_surverynumbers_ajaxprosearch.php'
def fetch(data):
    req=Request(URL,data=urlencode(data).encode(),headers={'User-Agent':'KendraSathi-data-maintenance/1.0'})
    raw=urlopen(req,timeout=30).read().decode('utf-8-sig')
    start=raw.index('[{'); end=raw.rindex('}]')+2
    return json.loads(raw[start:end])
districts=fetch({'action':'GetSurveyDistrict'})
def district_data(d):
    code=d['district_code'].strip()
    ts=fetch({'action':'GetSurveyTaluka','Dist_code':code})
    talukas=sorted(set(t['taluka_name'].strip() for t in ts if t['taluka_name'].strip()))
    assert talukas, code
    name=d['district_name'].strip()
    if code=='22': name='मुंबई उपनगर' # Correct display spelling, retain source code.
    return {'code':code,'name':name,'talukas':talukas}
with ThreadPoolExecutor(max_workers=4) as pool:
    entries=list(pool.map(district_data,districts))
# Mumbai City has no rural record in eFerfar. Its single revenue taluka is Mumbai.
entries.append({'code':'23','name':'मुंबई शहर','talukas':['मुंबई']})
entries.sort(key=lambda d:d['name'])
assert len(entries)==36 and len({d['code'] for d in entries})==36
assert all(len(d['talukas'])==len(set(d['talukas'])) for d in entries)
for path in ['android/app/src/main/assets/maharashtra_locations.json','backend/src/data/maharashtra_locations.json']:
    target=ROOT/path;target.parent.mkdir(parents=True,exist_ok=True)
    target.write_text(json.dumps(entries,ensure_ascii=False,indent=2)+'\n',encoding='utf8')
print(f'{len(entries)} districts, {sum(len(d["talukas"]) for d in entries)} taluka/office entries')
