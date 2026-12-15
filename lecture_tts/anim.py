# 애니메이션 장면 HTML: 계산 단계별 등장, 초점 링(시선 유도), 카라오케 자막, 장면 전환
import re, json, html as _h
from style import CSS

EXTRA_CSS = """
.Lw{position:relative;width:var(--lw,800px);flex:none}
.Lw>.L{position:absolute;inset:0;width:auto}
.ck{display:inline;opacity:0;white-space:pre-wrap}
.ln.now{position:relative}
.cue{border-bottom:4px solid transparent}.cue.on{color:#ffd966;border-bottom-color:#e0a100}
.chip{position:absolute;background:#e07a00;color:#fff;font-size:24px;font-weight:800;padding:4px 14px;border-radius:7px;white-space:nowrap;box-shadow:0 2px 8px rgba(0,0,0,.25);opacity:0}
#ov{position:absolute;left:0;top:0;width:1920px;height:1080px;pointer-events:none}
.ans{display:inline-block}
.title-card li{opacity:0}
"""

SPLIT = re.compile(r'(?=[=→·])')
TAG = re.compile(r'(<[^>]+>)')


def split_chunks(line):
    """줄 HTML을 =, →, · 앞에서 나눈다 (태그 열림 상태 보존)."""
    out, cur, stack = [], '', []
    for part in TAG.split(line):
        if not part:
            continue
        if part.startswith('<'):
            cur += part
            m = re.match(r'<\s*(/)?\s*([a-zA-Z0-9]+)', part)
            if m and not part.endswith('/>'):
                if m.group(1):
                    if stack: stack.pop()
                else:
                    stack.append((m.group(2), part))
            continue
        pieces = SPLIT.split(part)
        for i, p in enumerate(pieces):
            if i > 0 and cur.strip():
                closes = ''.join(f'</{t}>' for t, _ in reversed(stack))
                out.append(cur + closes)
                cur = ''.join(o for _, o in stack)
            cur += p
    if cur:
        out.append(cur)
    # 너무 짧은 조각(기호 하나)은 다음 조각과 합침
    merged = []
    for c in out:
        txt = _h.unescape(re.sub('<[^>]+>', '', c)).strip()
        if merged and len(re.sub(r'[\s=→·]', '', txt)) == 0:
            merged[-1] += c
        else:
            merged.append(c)
    return merged


JS = r"""(()=>{
const D = __DATA__;
const $ = s => document.querySelector(s), $$ = s => [...document.querySelectorAll(s)];
function fitOne(L){const I=L.querySelector('.Li')||L;const H=L.clientHeight,W=L.clientWidth;
 const z=Math.min(1,H/I.scrollHeight,W/I.scrollWidth);if(z<1)I.style.zoom=z;}
$$('.L').forEach(fitOne);
(()=>{const R=$('.R');if(!R)return;const z=Math.min(1,R.clientHeight/R.scrollHeight);if(z<1)R.style.zoom=z;})();
const cl=(x)=>Math.max(0,Math.min(1,x)), ez=(x)=>{x=cl(x);return x<.5?2*x*x:1-Math.pow(-2*x+2,2)/2};
const lerp=(a,b,p)=>a+(b-a)*p;
function rectOf(el){const r=el.getBoundingClientRect();return {x:r.left,y:r.top,w:r.width,h:r.height};}
function inflate(r,d){return {x:r.x-d,y:r.y-d,w:r.w+2*d,h:r.h+2*d};}
function near(a,b,d){return !(a.x>b.x+b.w+d||b.x>a.x+a.w+d||a.y>b.y+b.h+d||b.y>a.y+a.h+d);}
function union(a,b){const x=Math.min(a.x,b.x),y=Math.min(a.y,b.y);return {x,y,w:Math.max(a.x+a.w,b.x+b.w)-x,h:Math.max(a.y+a.h,b.y+b.h)-y};}
function band(a,b){const e=8;return (Math.abs(a.y-b.y)<e&&Math.abs(a.h-b.h)<e)||(Math.abs(a.x-b.x)<e&&Math.abs(a.w-b.w)<e)||(a.x<=b.x+e&&a.y<=b.y+e&&a.x+a.w>=b.x+b.w-e&&a.y+a.h>=b.y+b.h-e)||(b.x<=a.x+e&&b.y<=a.y+e&&b.x+b.w>=a.x+a.w-e&&b.y+b.h>=a.y+a.h-e);}
function mergeRects(rs){rs=rs.slice();let ch=true;while(ch){ch=false;
 for(let i=0;i<rs.length;i++)for(let j=i+1;j<rs.length;j++)if(near(rs[i],rs[j],6)&&band(rs[i],rs[j])){rs[i]=union(rs[i],rs[j]);rs.splice(j,1);ch=true;break;}}
 if(rs.length>12){rs=[rs.reduce(union)];}return rs;}
function sig(el){let s=el.tagName;for(const a of el.attributes||[])s+='|'+a.name+'='+a.value;
 for(const n of el.childNodes)if(n.nodeType===3)s+='#'+n.textContent;return s;}
function diff(a,b,out){
 if(a.tagName!==b.tagName||a.children.length!==b.children.length){out.push(b);return;}
 if(sig(a)!==sig(b)){out.push(b);return;}
 for(let i=0;i<a.children.length;i++)diff(a.children[i],b.children[i],out);}
const Lw=$('.Lw'), Lnew=$('#Lnew'), Lold=$('#Lold');
const LR = Lw? rectOf(Lw):null;
let cross=false, groups=[], miss=[];
if(Lnew && Lold){
 const ch=[];diff(Lold.querySelector('.Li'),Lnew.querySelector('.Li'),ch);
 let rs=mergeRects(ch.map(e=>inflate(rectOf(e),6)).filter(r=>r.w>0&&r.h>0));
 const area=rs.reduce((s,r)=>s+r.w*r.h,0);
 const CR=rectOf(Lnew.querySelector('.Li'));
 if(ch.length && (area > 0.5*CR.w*CR.h || rs.some(r=>r.w*r.h>0.5*CR.w*CR.h))) cross=true;
 else if(rs.length && !D.cues.length) groups.push({rects:rs,t:0.05,t2:1e9,label:null});
}
// ---- 큐 대상 찾기 ----
const root = Lnew ? Lnew.querySelector('.Li') : null;
function rng(spec,n){if(spec==='*')return [...Array(n).keys()];const m=spec.split('-').map(Number);const out=[];for(let i=m[0];i<=(m.length>1?m[1]:m[0]);i++)out.push(i);return out;}
function resolve(spec){
 if(!root)return [];
 let m;
 if((m=spec.match(/^cell:(\d+):([^:]+):([^:]+)$/))){
  const tb=root.querySelectorAll('table')[+m[1]];if(!tb)return [];const rows=[...tb.rows];const out=[];
  for(const r of rng(m[2],rows.length)){const row=rows[r];if(!row)continue;for(const c of rng(m[3],row.cells.length)){const cel=row.cells[c];if(cel)out.push(rectOf(cel));}}
  return out;}
 if((m=spec.match(/^rect:([-\d.]+),([-\d.]+),([-\d.]+),([-\d.]+)$/))){
  const im=root.querySelector('img');if(!im)return [];const R=rectOf(im),k=R.w/(D.slideW||720);
  return [{x:R.x+(+m[1])*k,y:R.y+(+m[2])*k,w:(+m[3])*k,h:(+m[4])*k}];}
 if((m=spec.match(/^node:(.+)$/))){
  const out=[];
  root.querySelectorAll('svg text').forEach(tx=>{if(tx.textContent.trim()!==m[1])return;
   const tr=rectOf(tx),cx=tr.x+tr.w/2,cy=tr.y+tr.h/2;let best=null;
   tx.ownerSVGElement.querySelectorAll('rect,circle').forEach(sh=>{const r=rectOf(sh);
    if(cx>=r.x&&cx<=r.x+r.w&&cy>=r.y&&cy<=r.y+r.h&&(!best||r.w*r.h<best.w*best.h))best=r;});
   out.push(best||tr);});
  return out;}
 if((m=spec.match(/^find:(.+?)(?:#(\d+))?$/))){
  const want=m[1].replace(/\s/g,''), nth=+(m[2]||1);
  const tw=document.createTreeWalker(root,NodeFilter.SHOW_TEXT);let chars='',pos=[];
  while(tw.nextNode()){const nd=tw.currentNode;const s=nd.textContent;for(let i=0;i<s.length;i++){if(/\s/.test(s[i]))continue;chars+=s[i];pos.push([nd,i]);}}
  let at=-1;for(let k=0;k<nth;k++){at=chars.indexOf(want,at+1);if(at<0)break;}
  if(at<0)return [];
  const r=document.createRange();r.setStart(pos[at][0],pos[at][1]);const e=pos[at+want.length-1];r.setEnd(e[0],e[1]+1);
  const rs=[...r.getClientRects()].filter(q=>q.width>0&&q.height>0).map(q=>({x:q.left,y:q.top,w:q.width,h:q.height}));
  return rs.length?[rs.reduce(union)]:[];}
 return [];}
D.cues.forEach((c,i)=>{const rs=[];c.targets.split(' + ').forEach(sp=>{const got=resolve(sp.trim());if(!got.length)miss.push(sp);rs.push(...got);});
 if(rs.length)groups.push({rects:mergeRects(rs.map(r=>inflate(r,5))),t:c.t,t2:(i+1<D.cues.length?D.cues[i+1].t:1e9),label:c.label,i});});
window.__miss=miss;
const NS='http://www.w3.org/2000/svg';
const ov=$('#ov');
function mk(t,a,parent){const e=document.createElementNS(NS,t);for(const k in a)e.setAttribute(k,a[k]);(parent||ov).appendChild(e);return e;}
let dim=null;
if(LR && groups.length){
 const defs=mk('defs',{});const mask=mk('mask',{id:'m'},defs);
 mk('rect',{x:0,y:0,width:1920,height:1080,fill:'#fff'},mask);
 groups.forEach(g=>{g.holes=g.rects.map(r=>mk('rect',{x:r.x,y:r.y,width:r.w,height:r.h,rx:8,fill:'#000','fill-opacity':0},mask));});
 dim=mk('rect',{x:LR.x-24,y:LR.y-24,width:LR.w+48,height:LR.h+48,fill:'#f6f3ec',mask:'url(#m)',opacity:0});
}
const chipLayer=document.createElement('div');chipLayer.style.cssText='position:absolute;left:0;top:0;width:1920px;height:1080px;pointer-events:none';document.body.appendChild(chipLayer);
groups.forEach(g=>{
 g.els=g.rects.map(r=>({glow:mk('rect',{fill:'none',stroke:'#e0a100','stroke-width':14,'stroke-opacity':.25,rx:12,opacity:0}),
                       el:mk('rect',{fill:'none',stroke:'#e07a00','stroke-width':5,rx:9,opacity:0}),r}));
 if(g.label){const r=g.rects.reduce((a,b)=>(a.y<b.y||(a.y===b.y&&a.x<b.x))?a:b);
  const c=document.createElement('div');c.className='chip';c.textContent=g.label;chipLayer.appendChild(c);
  const cw=c.offsetWidth,chh=c.offsetHeight;let y=r.y-chh-8;if(y<120)y=r.y+r.h+8;let x=Math.min(Math.max(8,r.x),1912-cw);
  c.style.left=x+'px';c.style.top=y+'px';g.chip=c;}
 g.term=document.querySelector(`.cue[data-i="${g.i}"]`);
});
const vis=(g,t)=>{const a=ez((t-g.t)/0.35);const b=g.t2<1e8?ez((t-g.t2)/0.3):0;return a*(1-b);};
const NOW=$('.ln.now');
const cks=$$('.ck');
const lis=$$('.title-card li');
const prevLn = D.prevNow>=0 ? $$('.ln')[D.prevNow] : null;
function setT(t){
 const pin=ez(t/0.5);
 if(D.boardIn){const b=$('.body'),h=$('.ttl');[b,h].forEach(e=>{if(!e)return;e.style.opacity=pin;e.style.transform=`translateY(${(1-pin)*24}px)`;});}
 if(Lold){const p=cross?ez(t/0.45):1;Lold.style.opacity=cross?1-p:0;Lnew.style.opacity=cross?p:1;}
 if(prevLn){const p=ez(t/0.35);prevLn.style.background=`rgba(255,243,196,${1-p})`;prevLn.style.borderLeftColor=`rgba(224,161,0,${1-p})`;
  prevLn.style.color=`rgb(${lerp(31,107,p)},${lerp(36,112,p)},${lerp(48,128,p)})`;}
 if(NOW&&cks.length){const p=ez((t-D.ck[0])/0.3);NOW.style.background=`rgba(255,243,196,${p})`;NOW.style.borderLeftColor=`rgba(224,161,0,${p})`;}
 cks.forEach((c,k)=>{const p=ez((t-D.ck[k])/0.35);c.style.opacity=p;c.style.display='inline-block';c.style.transform=`translateX(${(1-p)*-22}px)`;
  c.querySelectorAll('.ans').forEach(a=>{const q=cl((t-D.ck[k]-0.1)/0.55);const s=1+0.32*Math.sin(Math.PI*q);a.style.transform=`scale(${s})`;
   a.style.textShadow=q>0&&q<1?`0 0 ${18*Math.sin(Math.PI*q)}px rgba(224,161,0,.9)`:'none';});});
 let dimP=0;
 groups.forEach(g=>{const v=vis(g,t);dimP=Math.max(dimP,v);const s=1+0.18*(1-ez((t-g.t)/0.35));
  g.els.forEach(({glow,el,r})=>{const w=r.w*s,h=r.h*s,x=r.x-(w-r.w)/2,y=r.y-(h-r.h)/2;
   for(const [e,d] of [[el,0],[glow,4]]){e.setAttribute('x',x-d);e.setAttribute('y',y-d);e.setAttribute('width',w+2*d);e.setAttribute('height',h+2*d);e.setAttribute('opacity',v);}});
  if(g.holes)g.holes.forEach(h=>h.setAttribute('fill-opacity',v));
  if(g.chip){g.chip.style.opacity=v;g.chip.style.transform=`translateY(${(1-ez((t-g.t)/0.35))*8}px)`;}
  if(g.term)g.term.classList.toggle('on',v>0.5);});
 if(dim)dim.setAttribute('opacity',0.5*dimP);
 const bar=$('.bar');if(bar)bar.style.width=lerp(D.bar0,D.bar1,ez(t/0.5))+'px';
 lis.forEach((li,i)=>{const p=ez((t-D.it[i])/0.4);li.style.opacity=p;li.style.transform=`translateX(${(1-p)*30}px)`;});
 if(D.title){const e=$('.title-card .t'),n=$('.title-card .n');const p=ez(t/0.6);[n,e].forEach(x=>{x.style.opacity=p;x.style.transform=`translateY(${(1-p)*20}px)`;});}
}
window.setT=setT;setT(0);
})();
"""


def page(ch, st, idx, total, prev, data):
    """prev: 직전 장면(같은 보드면 이전 left/줄 재사용)."""
    bar0 = 1920 * idx / total
    bar1 = 1920 * (idx + 1) / total
    data = dict(data, bar0=bar0, bar1=bar1)
    if st['kind'] == 'title':
        lis = ''.join(f'<li>{x}</li>' for x in st['items'])
        body = (f'<div class="title-card"><div class="n">{getattr(ch, "series", "운영관리 계산문제 강의")} · {st["num"]}편</div>'
                f'<div class="t">{st["name"]}</div><ul>{lis}</ul></div><div class="bar"></div>')
        data['title'] = 1
    else:
        key = lambda x: x.get('key', x['title'])
        same = prev is not None and prev['kind'] == 'board' and key(prev) == key(st)
        data['boardIn'] = 0 if same else 1
        lines = ''
        n = len(st['lines'])
        added = same and n == len(prev['lines']) + 1
        new_line = st['lines'] and (not same or added)
        data['prevNow'] = (n - 2) if (added and n >= 2) else -1
        for i, l in enumerate(st['lines']):
            if i == n - 1 and new_line:
                l = ''.join(f'<span class="ck">{c}</span>' for c in data['chunks'])
            lines += f'<div class="ln{" now" if i == n - 1 else ""}">{l}</div>'
        left = ''
        if st['left']:
            old = ''
            if same and prev['left'] and prev['left'] != st['left']:
                old = f'<div class="L" id="Lold"><div class="Li">{prev["left"]}</div></div>'
            elif same and prev['left'] == st['left']:
                pass
            left = (f'<div class="Lw" style="--lw:{st["lw"]}px">{old}'
                    f'<div class="L" id="Lnew"><div class="Li">{st["left"]}</div></div></div>')
        cap = data['caphtml']
        body = (f'<div class="hd"><div class="tag">{ch.num}편 · {ch.name}</div><div class="ttl">{st["title"]}</div></div>'
                f'<div class="body">{left}<div class="R">{lines}</div></div>'
                f'<div class="ft"><div>{cap}</div></div><div class="bar"></div>')
    data.setdefault('ck', [])
    data.setdefault('cues', [])
    data.setdefault('it', [])
    data.setdefault('prevNow', -1)
    js = JS.replace('__DATA__', json.dumps(data))
    return (f'<html><head><style>{CSS}{EXTRA_CSS}</style></head><body>{body}'
            f'<svg id="ov" xmlns="http://www.w3.org/2000/svg"></svg><script>{js}</script></body></html>')
