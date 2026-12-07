import re, html, json, sys
def txt(x):
    x = re.sub(r'<br\s*/?>', ' ', x); x = re.sub(r'<sub>(.*?)</sub>', r'\1', x)
    x = re.sub(r'<[^>]+>', '', x); return ' '.join(html.unescape(x).split())
def panels(s):
    out = {}
    for m in re.finditer(r'<h3 class="panel-title">Satellites of (\w+)</h3>', s):
        out[m.group(1)] = m.start()
    keys = sorted(out.items(), key=lambda kv: kv[1])
    res = []
    for i, (k, st) in enumerate(keys):
        en = keys[i+1][1] if i+1 < len(keys) else s.find('Table Column Descriptions')
        res.append((k, s[st:en]))
    return res
def tables(p):
    # split on <table ... </table>, remember text before table
    res = []; pos = 0
    for m in re.finditer(r'<table.*?</table>', p, re.S):
        pre = p[pos:m.start()]; pos = m.end()
        pt = txt(pre[pre.rfind('<p>'):] if '<p>' in pre else pre)
        t = m.group(0)
        hdr = [txt(h) for h in re.findall(r'<th[^>]*>(.*?)</th>', t, re.S)]
        rows = []
        for r in re.findall(r'<tr>(.*?)</tr>', t.split('<tbody>')[1], re.S):
            rows.append([txt(c) for c in re.findall(r'<td[^>]*>(.*?)</td>', r, re.S)])
        res.append((pt, hdr, rows))
    return res
if __name__ == '__main__':
    s = open('elem.html', encoding='utf-8').read()
    for k, p in panels(s):
        for pt, hdr, rows in tables(p):
            print(k, '|', pt[:110], '|', len(rows), '|', hdr)
