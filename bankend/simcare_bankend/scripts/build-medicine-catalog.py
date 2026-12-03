from pathlib import Path
import re,csv
from pypdf import PdfReader
from pypinyin import lazy_pinyin,Style
base=Path('bankend/simcare_bankend/scripts')
r=PdfReader(base/'medicine-source-2018.pdf')
names=set()
for page in list(r.pages[104:112])+list(r.pages[130:136]):
    pending=''
    for line in page.extract_text().splitlines():
        line=line.strip()
        if not line or any(x in line for x in ['索引','第一部分','第二部分','−','画','索  引']): continue
        m=re.fullmatch(r'(.+?)\s*(\d+(?:,\d+)*)',line)
        if m:
            name=re.sub(r'\s+','',pending+m[1]);pending=''
            if name not in ['艾滋病用药','血友病用药','避孕药','国家免疫规划用疫苗','耐多药肺结核用药'] and len(name)>1: names.add(name)
        else: pending+=line
names.discard('地尔硫');names.add('地尔硫䓬')
names={n.replace('磺胺甲唑','磺胺甲噁唑') for n in names}
with (base/'medicine-seed-20261124.csv').open('w',encoding='utf-8',newline='') as f:
    w=csv.writer(f)
    for name in sorted(names):
        search=' '.join([''.join(lazy_pinyin(name,style=Style.FIRST_LETTER)),''.join(lazy_pinyin(name))])
        w.writerow([name,search])
print('Extracted',len(names))
print('\n'.join(n for n in names if len(n)>24 or '索' in n))
