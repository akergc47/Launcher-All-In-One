import sys, re, html
from html.parser import HTMLParser
BLOCK = {'div','p','h1','h2','h3','h4','li','section','header','footer','nav','aside','tr','label','button','sc-if','sc-for','main','ul','ol','table','article'}
class P(HTMLParser):
    def __init__(s):
        super().__init__(); s.out=[]; s.skip=0; s.cur=''
    def flush(s):
        t=re.sub(r'\s+',' ',s.cur).strip()
        if t: s.out.append(t)
        s.cur=''
    def handle_starttag(s,tag,attrs):
        a=dict(attrs)
        if tag in ('style','script','svg','helmet','head'): s.skip+=1; return
        if s.skip: return
        if tag in BLOCK: s.flush()
        elif not s.skip: s.cur+=' '
        if tag=='input':
            s.cur+=f" [input {a.get('type','text')}{' ph='+a['placeholder'] if 'placeholder' in a else ''}{' val='+a['value'] if 'value' in a else ''}{' checked' if 'checked' in a else ''}] "
        if tag=='select': s.cur+=' [select: '
        if tag=='button' and a.get('aria-label'): s.cur+=f"[btn:{a['aria-label']}] "
        if tag=='sc-for': s.cur+=f"[for {a.get('list') or a}] "
        if tag=='sc-if': s.cur+=f"[if {a.get('value')}] "
        if tag=='dc-import': s.cur+=f"[import {a}] "
    def handle_endtag(s,tag):
        if tag in ('style','script','svg','helmet','head'): s.skip-=1; return
        if s.skip: return
        if tag=='select': s.cur+=' ] '
        if tag in BLOCK: s.flush()
        else: s.cur+=' '
    def handle_data(s,d):
        if not s.skip: s.cur+=d
for fn in sys.argv[1:]:
    src=open(fn).read()
    p=P(); p.feed(src); p.flush()
    # dedupe consecutive
    lines=[]
    for l in p.out:
        if not lines or lines[-1]!=l: lines.append(l)
    print(f"\n===== {fn.split('/')[-1]} =====")
    print('\n'.join(lines))
    m=re.search(r'<script type="text/x-dc"[^>]*data-props=\'([^\']*)\'[^>]*>(.*?)</script>',src,re.S)
    if m:
        print('--props:',m.group(1)[:600])
        js=m.group(2).strip()
        print('--js:', js if len(js)<3000 else js[:3000]+'...[trunc]')
