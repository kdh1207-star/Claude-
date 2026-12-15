# 애니메이션 장면 HTML: 계산 단계별 등장, 초점 링(시선 유도), 카라오케 자막, 장면 전환
import re, json, html as _h
from base import CSS

EXTRA_CSS = """
.Lw{position:relative;width:var(--lw,800px);flex:none}
.Lw>.L{position:absolute;inset:0;width:auto}
.ck{display:inline;opacity:0;white-space:pre-wrap}
.ln.now{position:relative}
.w{color:#7d8290}.w.on{color:#f6f3ec}.w.cur{color:#ffd966}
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
function mergeRects(rs){rs=rs.slice();let ch=true;while(ch){ch=false;
 for(let i=0;i<rs.length;i++)for(let j=i+1;j<rs.length;j++)if(near(rs[i],rs[j],6)){rs[i]=union(rs[i],rs[j]);rs.splice(j,1);ch=true;break;}}
 if(rs.length>6){rs=[rs.reduce(union)];}return rs;}
function sig(el){let s=el.tagName;for(const a of el.attributes||[])s+='|'+a.name+'='+a.value;
 for(const n of el.childNodes)if(n.nodeType===3)s+='#'+n.textContent;return s;}
function diff(a,b,out){
 if(a.tagName!==b.tagName||a.children.length!==b.children.length){out.push(b);return;}
 if(sig(a)!==sig(b)){out.push(b);return;}
 for(let i=0;i<a.children.length;i++)diff(a.children[i],b.children[i],out);}
const Lw=$('.Lw'), Lnew=$('#Lnew'), Lold=$('#Lold');
const LR = Lw? rectOf(Lw):null;
let rings=[], cross=false;
if(Lnew && Lold){
 const ch=[];diff(Lold.querySelector('.Li'),Lnew.querySelector('.Li'),ch);
 let rs=ch.map(e=>inflate(rectOf(e),6)).filter(r=>r.w>0&&r.h>0);
 rs=mergeRects(rs);
 const area=rs.reduce((s,r)=>s+r.w*r.h,0);
 const CR=rectOf(Lnew.querySelector('.Li'));
 if(ch.length && (area > 0.5*CR.w*CR.h || rs.some(r=>r.w*r.h>0.5*CR.w*CR.h))){cross=true;}
 else rs.forEach(r=>rings.push({r,t:0.05}));
}
// 수식 조각의 숫자와 표 칸 매칭 (유일한 칸만)
if(Lnew){
 const cells=[...Lnew.querySelectorAll('td, b')].filter(e=>!e.querySelector('td'));
 const val=s=>{const m=s.replace(/,/g,'').replace(/−/g,'-').match(/^\s*\$?(-?\d+(?:\.\d+)?)/);return m?m[1]:null;};
 const cv=cells.map(e=>val(e.textContent));
 const used=new Set();
 $$('.ck').forEach((ck,k)=>{
  const mine=[];const cp=ck.cloneNode(true);cp.querySelectorAll('.ans').forEach(e=>e.remove());
  const tx=cp.textContent.replace(/−/g,'-');const nums=[];
  for(const m of tx.matchAll(/\d[\d,]*(?:\.\d+)?/g)){
   const pre=tx.slice(0,m.index), nx=tx[m.index+m[0].length]||'';
   const pc=pre.slice(-1);
   if(/[A-Za-z가-힣–(]/.test(pc)||/[–]/.test(nx)||/^[a-zA-Z가-힣]/.test(nx)&&/[a-zA-Z]/.test(nx))continue; // 라벨(업무3, 1–2, A(2))
   if(/^\s*[=→]\s*$/.test(pre)||/[=→]\s*$/.test(pre))continue;          // 결과값
   if(/(남은|총|합|최대|최소)\s*$/.test(pre))continue;
   nums.push(m[0].replace(/,/g,''));}
  for(const n of nums){const idx=[];cv.forEach((v,i)=>{if(v!==null&&parseFloat(v)===parseFloat(n))idx.push(i);});
   if(idx.length===1&&!used.has(idx[0])){used.add(idx[0]);mine.push(inflate(rectOf(cells[idx[0]]),5));}}
  const nx=D.ck[k+1];
  mergeRects(mine).forEach(r=>rings.push({r,t:D.ck[k]+0.05,num:1,k,off:(nx!==undefined?nx:1e9)}));
 });
}
// 이전 장면의 링에서 미끄러져 오기
rings.forEach((g,i)=>{const p=D.prevRings[i];if(p&&!g.num&&!cross)g.from=p;});
const NOW=$('.ln.now');
const NR = NOW? rectOf(NOW):null;
window.__rings = rings.filter(g=>!g.num).map(g=>g.r);
const NS='http://www.w3.org/2000/svg';
const ov=$('#ov');
function mk(t,a){const e=document.createElementNS(NS,t);for(const k in a)e.setAttribute(k,a[k]);ov.appendChild(e);return e;}
let dim=null, mask=null;
if(LR && rings.length){
 const defs=mk('defs',{});mask=document.createElementNS(NS,'mask');mask.setAttribute('id','m');defs.appendChild(mask);
 const base=document.createElementNS(NS,'rect');Object.entries({x:LR.x-20,y:LR.y-20,width:LR.w+40,height:LR.h+40,fill:'#fff'}).forEach(([k,v])=>base.setAttribute(k,v));mask.appendChild(base);
 rings.forEach(g=>{g.hole=document.createElementNS(NS,'rect');g.hole.setAttribute('fill','#000');g.hole.setAttribute('rx',10);mask.appendChild(g.hole);});
 dim=mk('rect',{x:LR.x-20,y:LR.y-20,width:LR.w+40,height:LR.h+40,fill:'#f6f3ec',mask:'url(#m)',opacity:0});
}
let nearest=null;if(NR){let bd=1e9;rings.filter(g=>!g.num).forEach(g=>{const d=Math.hypot(g.r.x+g.r.w-NR.x,g.r.y+g.r.h/2-NR.y-NR.h/2);if(d<bd){bd=d;nearest=g;}});}
rings.forEach(g=>{
 if(NR&&(g.num||g===nearest)){const a=g.r, x1=a.x+a.w, y1=a.y+a.h/2, x2=NR.x-4, y2=NR.y+NR.h/2;
  if(x2>x1+30){g.c=mk('path',{d:`M${x1},${y1} C${x1+(x2-x1)*.5},${y1} ${x1+(x2-x1)*.5},${y2} ${x2},${y2}`,fill:'none',stroke:'#e0a100','stroke-width':3,'stroke-dasharray':'9 7',opacity:0});
   g.clen=g.c.getTotalLength();}}
 g.el=mk('rect',{fill:'none',stroke:g.num?'#e06c00':'#e0a100','stroke-width':g.num?4:5,rx:10,opacity:0});
 g.glow=mk('rect',{fill:'none',stroke:'#e0a100','stroke-width':14,'stroke-opacity':.22,rx:14,opacity:0});
});
// 이전 링 사라짐
const gone=(rings.filter(g=>!g.num).length===0? D.prevRings:[]).map(r=>mk('rect',{x:r.x,y:r.y,width:r.w,height:r.h,fill:'none',stroke:'#e0a100','stroke-width':5,rx:10}));
const words=$$('.w');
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
 rings.forEach(g=>{const p=ez((t-g.t)/0.5);let r=g.r;
  if(g.from){r={x:lerp(g.from.x,g.r.x,p),y:lerp(g.from.y,g.r.y,p),w:lerp(g.from.w,g.r.w,p),h:lerp(g.from.h,g.r.h,p)};g.el.setAttribute('opacity',1);g.glow.setAttribute('opacity',1);}
  else {const s=1+0.25*(1-p);r={x:g.r.x+g.r.w*(1-s)/2,y:g.r.y+g.r.h*(1-s)/2,w:g.r.w*s,h:g.r.h*s};g.el.setAttribute('opacity',p);g.glow.setAttribute('opacity',p);}
  for(const e of [g.el,g.hole]){if(!e)continue;e.setAttribute('x',r.x);e.setAttribute('y',r.y);e.setAttribute('width',r.w);e.setAttribute('height',r.h);}
  if(g.hole&&t<g.t){g.hole.setAttribute('width',0);}
  g.glow.setAttribute('x',r.x-4);g.glow.setAttribute('y',r.y-4);g.glow.setAttribute('width',r.w+8);g.glow.setAttribute('height',r.h+8);
  let fade=1;if(g.num&&rings.some(h=>h.num&&h.k>g.k)){fade=1-0.65*ez((t-g.off)/0.4);g.el.setAttribute('opacity',Math.min(p,1)*fade);g.glow.setAttribute('opacity',Math.min(p,1)*fade);}
  if(g.c){const q=ez((t-g.t-0.25)/0.45);g.c.setAttribute('opacity',q>0?0.75*(fade<1?(fade-0.35)/0.65:1):0);g.c.setAttribute('stroke-dashoffset',0);
   g.c.setAttribute('stroke-dasharray',q<1?`${g.clen*q} ${g.clen}`:'9 7');}
  if(t>=g.t)dimP=Math.max(dimP,ez((t-g.t)/0.45));});
 if(dim)dim.setAttribute('opacity',0.55*(D.prevRings.length&&!cross?1:dimP));
 gone.forEach(e=>e.setAttribute('opacity',1-ez(t/0.3)));
 let cur=-1;words.forEach((w,i)=>{const on=t>=D.wt[i];w.classList.toggle('on',on);if(on)cur=i;});
 words.forEach((w,i)=>w.classList.toggle('cur',i===cur&&t<D.end));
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
        body = (f'<div class="title-card"><div class="n">운영관리 계산문제 강의 · {st["num"]}편</div>'
                f'<div class="t">{st["name"]}</div><ul>{lis}</ul></div><div class="bar"></div>')
        data['title'] = 1
    else:
        same = prev is not None and prev['kind'] == 'board' and prev['title'] == st['title']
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
        cap = ''.join(f'<span class="w">{w}</span> ' for w in data['capwords'])
        body = (f'<div class="hd"><div class="tag">{ch.num}편 · {ch.name}</div><div class="ttl">{st["title"]}</div></div>'
                f'<div class="body">{left}<div class="R">{lines}</div></div>'
                f'<div class="ft"><div>{cap}</div></div><div class="bar"></div>')
        if not same:
            data['prevRings'] = []
    data.setdefault('ck', [])
    data.setdefault('wt', [])
    data.setdefault('it', [])
    data.setdefault('prevNow', -1)
    js = JS.replace('__DATA__', json.dumps(data))
    return (f'<html><head><style>{CSS}{EXTRA_CSS}</style></head><body>{body}'
            f'<svg id="ov" xmlns="http://www.w3.org/2000/svg"></svg><script>{js}</script></body></html>')
