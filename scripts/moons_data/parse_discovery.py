import re,sys,json,html
src,extra,out=sys.argv[1:4]
t=open(src,encoding='utf-8').read()
rows=re.findall(r'<tr[^>]*>(.*?)</tr>',t,re.S)
cur=None;recs=[]
for r in rows:
    m=re.search(r'Satellites of\s+(?:Dwarf Planet )?(\w+):',r)
    if m: cur=m.group(1).lower();continue
    c=[html.unescape(re.sub(r'<[^>]+>','',x)).strip() for x in re.findall(r'<td[^>]*>(.*?)</td>',r,re.S)]
    if len(c)!=6: continue
    recs.append(dict(p=cur,num=c[0],name=c[1],prov=c[2],year=c[3],by=re.sub(r'\s+',' ',c[4]),ref=c[5]))
print(len(recs),{p:sum(1 for r in recs if r['p']==p) for p in set(r['p'] for r in recs)})
def norm(s): return re.sub(r'[^a-z0-9]','',s.lower())
idx={}
for r in recs:
    for k in (r['name'],*[x.strip() for x in re.split(r'=',r['prov']) if x.strip()]):
        if k: idx[(r['p'],norm(k))]=r
ex=json.load(open(extra))
res={};miss=[]
for x in ex:
    r=idx.get((x['p'],norm(x['n'])))
    if not r: miss.append((x['p'],x['n']));continue
    res[x['n']]=dict(y=r['year'],b=r['by'],d=r['prov'],r=r['ref'])
# hand moons too
allm={}
for r in recs:
    if r['name']: allm[r['name']]=dict(y=r['year'],b=r['by'],d=r['prov'],r=r['ref'])
print('matched',len(res),'miss',miss)
json.dump(res,open(out,'w'),ensure_ascii=False,separators=(',',':'))
print(len(open(out).read()))
