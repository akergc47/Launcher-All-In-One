import re, json, os, glob, collections, html
P='diseno/ilustraciones/'; OUT='diseno/'
os.makedirs(OUT+'iconos', exist_ok=True); os.makedirs(OUT+'revision', exist_ok=True)
boards=json.load(open(P+'canvas.json'))
anims={}; classes=collections.defaultdict(collections.Counter)
for f in sorted(glob.glob(P+'*.dc.html')):
    name=os.path.basename(f)[:-8]; s=open(f,encoding='utf-8').read()
    st=''.join(re.findall(r'<style>(.*?)</style>', s, re.S))
    kf={}
    for m in re.finditer(r'@keyframes\s+([\w-]+)\s*\{', st):
        i=m.end(); depth=1
        while depth and i<len(st):
            depth+= {'{':1,'}':-1}.get(st[i],0); i+=1
        kf[m.group(1)]=re.sub(r'\s+',' ',st[m.start():i])
    # reglas que usan animación o transición (en <style> y en estilos en línea)
    uses=sorted(set(re.findall(r'animation:\s*([^;"\'}]+)', s)))
    trans=sorted(set(re.findall(r'transition:\s*([^;"\'}]+)', s)))
    if kf or uses: anims[name]={'keyframes':kf,'animation':uses,'transition':trans}
    for m in re.finditer(r'(?m)^\s*(\.[\w-]+(?:[\w:.#\[\]=" -]*)?)\{([^}]*)\}', st):
        classes[m.group(1).strip()][m.group(2).strip()]+=1
json.dump(anims, open(OUT+'animaciones.json','w'), ensure_ascii=False, indent=1)
# clases base: la versión más usada de cada clase
base=[]
for sel,c in sorted(classes.items()):
    rule,n=c.most_common(1)[0]
    base.append(f'{sel}{{{rule}}}  /* en {sum(c.values())} pantallas' + (f'; {len(c)} variantes' if len(c)>1 else '') + ' */')
open(OUT+'estilos-base.css','w').write('/* Clases compartidas de las ilustraciones (versión más común de cada una) */\n'+'\n'.join(base)+'\n')
# tokens desde las medidas
cnt={k:collections.Counter() for k in ['color','backgroundColor','borderRadius','fontSize','fontWeight','boxShadow','backdropFilter','fontFamily','letterSpacing','backgroundImage','borderTopColor']}
icons={}; icon_use=collections.defaultdict(set)
for f in sorted(glob.glob(OUT+'medidas/*.json')):
    name=os.path.basename(f)[:-5]; d=json.load(open(f))
    local={}
    for k,v in d['icons'].items():
        key=re.sub(r'\s+',' ',v)
        if key not in icons: icons[key]='icono-%03d'%len(icons)
        local[k]=icons[key]
    for e in d['elements']:
        s=e.get('s',{})
        for k in cnt:
            if k in s: cnt[k][s[k]]+=1
        if 'icon' in e: icon_use[local[e['icon']]].add(name.split('__')[0])
tokens={k:[{'valor':v,'usos':n} for v,n in c.most_common(80)] for k,c in cnt.items()}
json.dump(tokens, open(OUT+'tokens.json','w'), ensure_ascii=False, indent=1)
sheet=['<!doctype html><meta charset="utf-8"><title>Íconos de AIO</title><style>body{background:#0B0D12;color:#F2F4F8;font:13px Inter,system-ui;margin:24px}div.g{display:grid;grid-template-columns:repeat(auto-fill,minmax(160px,1fr));gap:10px}div.i{background:#141821;border:1px solid #232A39;border-radius:12px;padding:12px}svg{width:32px;height:32px;fill:none;stroke:currentColor;stroke-width:2;stroke-linecap:round;stroke-linejoin:round}small{color:#9AA3B5;display:block;margin-top:6px}</style><h1>Íconos de las ilustraciones</h1><div class="g">']
for key,iid in icons.items():
    svg=f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">{key}</svg>'
    open(OUT+f'iconos/{iid}.svg','w').write(svg+'\n')
    sheet.append(f'<div class="i">{svg}<b>{iid}</b><small>{", ".join(sorted(icon_use[iid])[:6])}{"…" if len(icon_use[iid])>6 else ""}</small></div>')
open(OUT+'iconos/index.html','w').write(''.join(sheet)+'</div>')
print('animaciones', len(anims), 'clases', len(classes), 'iconos', len(icons))
