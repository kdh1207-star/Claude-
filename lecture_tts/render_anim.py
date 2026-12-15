# 애니메이션 버전 렌더러: TTS 음성 + 계산 단계별 등장 + 초점 링 + 카라오케 자막
# 사용: python3 render_anim.py <lec 폴더> <출력 폴더> [c1,c2,...] [--voice M1] [--speed 1.05] [--only 3,4,5]
import sys, os, math, hashlib, subprocess, importlib, argparse, wave, re, html as _h
import numpy as np

ap = argparse.ArgumentParser()
ap.add_argument('src'); ap.add_argument('out')
ap.add_argument('mods', nargs='?', default='c1,c2,c3,c4,c5,c6,c7')
ap.add_argument('--voice', default='M1')
ap.add_argument('--speed', type=float, default=1.05)
ap.add_argument('--steps', type=int, default=10)
ap.add_argument('--work', default=None)
ap.add_argument('--only', default=None, help='미리보기: 장면 번호만 PNG로 (각 장면의 여러 시점)')
a = ap.parse_args()

sys.path.insert(0, os.path.abspath(a.src))
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from base import dur
from ko_norm import norm
from anim import page, split_chunks
from cues import CUES
from playwright.sync_api import sync_playwright

FPS = 30
LEAD, TAIL = 0.35, 0.65
SR = 44100
work = a.work or os.path.join(a.out, '_work')
os.makedirs(a.out, exist_ok=True)
cache_dir = os.path.join(work, 'tts'); os.makedirs(cache_dir, exist_ok=True)
_tts = {}


def speak(text):
    key = hashlib.sha1(f'{a.voice}|{a.speed}|{a.steps}|{text}'.encode()).hexdigest()[:16]
    f = os.path.join(cache_dir, key + '.npy')
    if os.path.exists(f):
        return np.load(f)
    if not _tts:
        from supertonic import TTS
        t = TTS(); _tts['t'] = t; _tts['s'] = t.get_voice_style(a.voice)
    w, _ = _tts['t'].synthesize(text, voice_style=_tts['s'], lang='ko', speed=a.speed, total_steps=a.steps)
    w = np.asarray(w, dtype=np.float32).reshape(-1)
    np.save(f, w)
    return w


def title_prefix(ch):
    return f'운영관리 계산문제 강의 {ch.num}편, {norm(ch.name)}. 이번 편에서 다룰 내용입니다. '


def narration(ch, st):
    if st['kind'] == 'title':
        return title_prefix(ch) + ' '.join(norm(x) + '.' for x in st['items'])
    return norm(st['cap']) if st['cap'].strip() else ''


# ---------- 음성 구간 → 단어 시각 ----------
def segments(w):
    hop = SR // 100
    n = len(w) // hop
    if n == 0:
        return []
    rms = np.sqrt(np.mean(w[:n * hop].reshape(n, hop) ** 2, axis=1))
    v = rms > max(1e-4, 0.07 * rms.max())
    segs, s = [], None
    for i, x in enumerate(v):
        if x and s is None: s = i
        if not x and s is not None: segs.append([s, i]); s = None
    if s is not None: segs.append([s, n])
    out = []
    for sg in segs:  # 0.14초 미만의 틈은 붙임
        if out and sg[0] - out[-1][1] < 14: out[-1][1] = sg[1]
        else: out.append(sg)
    out = [g for g in out if g[1] - g[0] >= 6]
    return [(g[0] / 100, g[1] / 100) for g in out]


def weight(word):
    r = norm(word)
    return max(1.0, len(re.findall('[가-힣]', r)) + 0.5 * len(re.findall('[A-Za-z0-9]', r)))


def word_times(words, w):
    if not words:
        return []
    segs = segments(w) if w is not None else []
    if not segs:
        segs = [(0, len(w) / SR if w is not None else 1.0)]
    # 구 단위 (문장부호 끝)
    phr, cur = [], []
    for i, x in enumerate(words):
        cur.append(i)
        if re.search(r'[,.!?:)]$', x): phr.append(cur); cur = []
    if cur: phr.append(cur)
    strength = lambda p: 0 if re.search(r',$', words[p[-1]]) else 1
    segs = [list(s) for s in segs]
    while len(segs) > len(phr):
        gi = min(range(len(segs) - 1), key=lambda i: segs[i + 1][0] - segs[i][1])
        segs[gi][1] = segs[gi + 1][1]; del segs[gi + 1]
    while len(phr) > len(segs):
        pw = [sum(weight(words[i]) for i in p) for p in phr]
        bi = min(range(len(phr) - 1), key=lambda i: (strength(phr[i]), pw[i] + pw[i + 1]))
        phr[bi] = phr[bi] + phr[bi + 1]; del phr[bi + 1]
    wt = [0.0] * len(words)
    for p, (s, e) in zip(phr, segs):
        ws = [weight(words[i]) for i in p]; tot = sum(ws); c = 0
        for i, x in zip(p, ws):
            wt[i] = LEAD + s + (e - s) * c / tot; c += x
    return wt


def plain(htm):
    return _h.unescape(re.sub('<[^>]+>', '', htm))


def chunk_times(chunks, words, wt, end):
    ts = [None] * len(chunks)
    ts[0] = 0.05
    j = 0
    cw = [w.replace(',', '') for w in words]
    for k in range(1, len(chunks)):
        txt = plain(chunks[k]).replace(',', '')
        toks = re.findall(r'\d+(?:\.\d+)?', txt) + [t for t in re.findall(r'[가-힣A-Za-z]{2,}', txt)]
        hit = None
        for tok in toks:
            for i in range(j, len(cw)):
                if tok in cw[i]:
                    hit = i; break
            if hit is not None: break
        if hit is not None:
            ts[k] = wt[hit]; j = hit
    # 빈 곳 보간
    known = [(i, t) for i, t in enumerate(ts) if t is not None] + [(len(ts), end)]
    for i in range(len(ts)):
        if ts[i] is None:
            (i0, t0), (i1, t1) = max([x for x in known if x[0] < i]), min([x for x in known if x[0] > i])
            ts[i] = t0 + (t1 - t0) * (i - i0) / (i1 - i0)
    for i in range(1, len(ts)):
        ts[i] = min(max(ts[i], ts[i - 1] + 0.3), end)
    return ts


def cue_data(cap_plain, words, wt, cues):
    """큐 trigger의 등장 시각과, trigger를 감싼 자막 HTML."""
    starts, pos = [], 0
    for x in words:
        j = cap_plain.find(x, pos); starts.append(j); pos = j + len(x)
    out, spans, pos = [], [], 0
    for k, (trig, targets, label) in enumerate(cues):
        j = cap_plain.find(trig, pos)
        if j < 0:
            print('  !! trigger 없음:', trig, flush=True); continue
        wi = max([i for i, s0 in enumerate(starts) if s0 <= j] or [0])
        t = wt[wi] if wt else 0.3 + 0.8 * k
        if out and t < out[-1]['t'] + 0.5:
            t = out[-1]['t'] + 0.5
        out.append(dict(t=t, targets=targets, label=label or trig))
        spans.append((j, j + len(trig), len(out) - 1)); pos = j + 1
    htm, last = '', 0
    for a0, b0, k in spans:
        if a0 < last: continue
        htm += _h.escape(cap_plain[last:a0]) + f'<span class="cue" data-i="{k}">' + _h.escape(cap_plain[a0:b0]) + '</span>'
        last = b0
    htm += _h.escape(cap_plain[last:])
    return out, htm


def frames(sec):
    return max(1, math.ceil(sec * FPS))


def render_chapter(pg, m):
    ch = importlib.import_module(m).build()
    d = os.path.join(work, 'anim_' + m); os.makedirs(d, exist_ok=True)
    n = len(ch.steps)
    only = [int(x) for x in a.only.split(',')] if a.only else None
    clips, nfs, lst = [], [], []
    prev = None
    cmap = CUES.get(m, {})
    for i, st in enumerate(ch.steps):
        txt = narration(ch, st)
        w = speak(txt) if txt else None
        speech = len(w) / SR if w is not None else 0
        need = (LEAD + speech + TAIL) if w is not None else dur(st)
        if st['kind'] == 'title': need = max(need, 5.0)
        nf = frames(need)
        end = LEAD + speech if w is not None else need * 0.7
        data = dict(end=end + 0.1)
        windows = [(0, 0.65)]
        if st['kind'] == 'title':
            words = txt.split()
            wt = word_times(words, w)
            k = len(title_prefix(ch).split()); it = []
            for x in st['items']:
                it.append(wt[k] if k < len(wt) else 0.5); k += len(norm(x).split())
            data['it'] = it
            windows += [(t, 0.5) for t in it]
        else:
            words = plain(st['cap']).split()
            wt = word_times(words, w) if w is not None else []
            data['cues'], data['caphtml'] = cue_data(plain(st['cap']), words, wt, cmap.get(i, []))
            windows += [(c['t'], 0.7) for c in data['cues']]
            same = prev is not None and prev['kind'] == 'board' and prev['title'] == st['title']
            if st['lines'] and (not same or len(st['lines']) == len(prev['lines']) + 1):
                chunks = split_chunks(st['lines'][-1])
                data['chunks'] = chunks
                data['ck'] = chunk_times(chunks, words, wt, max(0.2, end - 0.2)) if wt else [0.15 * (k + 1) for k in range(len(chunks))]
                windows += [(t, 0.85) for t in data['ck']]
            else:
                data['chunks'] = []
        HTML = page(ch, st, i, n, prev, data)
        pg.set_content(HTML)
        pg.wait_for_timeout(20)
        miss = pg.evaluate('window.__miss || []')
        if miss: print(f'  !! {m} 장면 {i}: 대상 못 찾음 {miss}', flush=True)
        idx = {0, nf - 1}
        for s0, ln in windows:
            for f in range(int(s0 * FPS), min(nf, math.ceil((s0 + ln) * FPS) + 1)):
                idx.add(f)
        idx = sorted(x for x in idx if 0 <= x < nf)
        if only is not None:
            if i in only:
                ts = [c['t'] + 0.45 for c in data.get('cues', [])] or [nf / 3 / FPS]
                for f in [min(nf - 1, int(t * FPS)) for t in ts]:
                    pg.evaluate(f'setT({f / FPS})')
                    pg.screenshot(path=f'{a.out}/prev_{m}_{i:03d}_{f:04d}.png')
        else:
            for k, f in enumerate(idx):
                pg.evaluate(f'setT({f / FPS})')
                p = f'{d}/{i:03d}_{f:05d}.jpg'
                pg.screenshot(path=p, type='jpeg', quality=92)
                nxt = idx[k + 1] if k + 1 < len(idx) else nf
                lst.append((p, (nxt - f) / FPS))
        clips.append(w); nfs.append(nf)
        print(f'{m} {i+1}/{n} {need:5.2f}s frames={len(idx)}', flush=True)
        prev = st if st['kind'] == 'board' else None
    if only is not None:
        return
    total_f = sum(nfs)
    audio = np.zeros(int(total_f / FPS * SR) + SR, dtype=np.float32)
    t0 = 0
    for k, w in zip(nfs, clips):
        if w is not None:
            s = int((t0 / FPS + LEAD) * SR); audio[s:s + len(w)] += w
        t0 += k
    audio = audio[:int(total_f / FPS * SR)]
    audio *= min(1.0, 0.95 / (float(np.max(np.abs(audio))) or 1.0))
    wav_path = os.path.join(d, 'voice.wav')
    with wave.open(wav_path, 'wb') as wf:
        wf.setnchannels(1); wf.setsampwidth(2); wf.setframerate(SR)
        wf.writeframes((audio * 32767).astype('<i2').tobytes())
    lf = os.path.join(d, 'list.txt')
    with open(lf, 'w') as f:
        for p, du in lst:
            f.write(f"file '{p}'\nduration {du:.6f}\n")
        f.write(f"file '{lst[-1][0]}'\n")
    name = os.path.join(a.out, f'{ch.num:02d}편_{ch.name}.mp4')
    tmp = os.path.join(d, 'tmp.mp4')
    r = subprocess.run(['ffmpeg', '-y', '-v', 'error', '-f', 'concat', '-safe', '0', '-i', lf, '-i', wav_path,
                        '-vf', f'fps={FPS},format=yuv420p', '-c:v', 'libx264', '-crf', '20', '-preset', 'veryfast',
                        '-af', 'loudnorm=I=-16:TP=-1.5:LRA=11', '-c:a', 'aac', '-b:a', '160k', '-ar', '44100',
                        '-t', f'{total_f / FPS:.3f}', '-movflags', '+faststart', tmp])
    if r.returncode == 0:
        os.replace(tmp, name)
        for p, _ in lst:
            os.remove(p)
    print(f'== {m}: {n} steps, {total_f / FPS / 60:.1f} min, {len(lst)} frames -> {name}', flush=True)


with sync_playwright() as p:
    exe = '/opt/pw-browsers/chromium'
    b = p.chromium.launch(executable_path=exe) if os.path.exists(exe) else p.chromium.launch()
    pg = b.new_page(viewport={'width': 1920, 'height': 1080})
    for m in a.mods.split(','):
        render_chapter(pg, m)
    b.close()
