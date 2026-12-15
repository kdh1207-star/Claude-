# pptx 강의 렌더러: 슬라이드 이미지 + Supertonic 나레이션 + 판서 줄 단계별 등장 + 용어→슬라이드 위치 초점 링
# 사용: python3 render_pptx.py deck.pptx <출력 폴더> [--parts 1,2] [--only 2,3] [--work 작업폴더]
# 대본은 lp_script.py (PARTS, TITLE, S).
import sys, os, re, math, hashlib, subprocess, argparse, wave, base64, html as _h
import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
from ko_norm import norm
from anim import page, split_chunks
from timing import word_times, plain, chunk_times, cue_data, SR, LEAD
import lp_script as SC
from playwright.sync_api import sync_playwright

ap = argparse.ArgumentParser()
ap.add_argument('pptx'); ap.add_argument('out')
ap.add_argument('--parts', default=None)
ap.add_argument('--voice', default='M1')
ap.add_argument('--speed', type=float, default=1.05)
ap.add_argument('--steps', type=int, default=10)
ap.add_argument('--work', default=None)
ap.add_argument('--only', default=None, help='미리보기: 이 슬라이드들만 큐 시점 PNG로')
ap.add_argument('--check', action='store_true', help='큐 대상만 검사')
a = ap.parse_args()

FPS, TAIL = 30, 0.65
LW, LH = 973, 730          # 화면 속 슬라이드 크기 (4:3)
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


# ---------- 슬라이드 → PDF → 이미지 · 글자 좌표 ----------
def prepare():
    d = os.path.join(work, 'deck'); os.makedirs(d, exist_ok=True)
    pdf = os.path.join(d, 'deck.pdf')
    if not os.path.exists(pdf):
        import shutil
        src = os.path.join(d, 'deck.pptx'); shutil.copy(a.pptx, src)
        soffice = os.environ.get('SOFFICE', 'soffice')
        cmd = ([sys.executable, soffice] if soffice.endswith('.py') else [soffice])
        subprocess.run(cmd + ['--headless', '--convert-to', 'pdf', '--outdir', d, src], check=True)
    if not os.path.exists(os.path.join(d, 'bbox.html')):
        subprocess.run(['pdftotext', '-bbox-layout', pdf, os.path.join(d, 'bbox.html')], check=True)
    if not any(f.startswith('s-') for f in os.listdir(d)):
        subprocess.run(['pdftoppm', '-jpeg', '-jpegopt', 'quality=92', '-r', '200', pdf, os.path.join(d, 's')], check=True)
    imgs = sorted(f for f in os.listdir(d) if f.startswith('s-'))
    pages = open(os.path.join(d, 'bbox.html'), encoding='utf-8').read().split('<page ')[1:]
    words = []
    for pg in pages:
        ws = []
        for li, m in enumerate(re.finditer(r'<line[^>]*>(.*?)</line>', pg, re.S)):
            for w in re.findall(r'<word xMin="([\d.]+)" yMin="([\d.]+)" xMax="([\d.]+)" yMax="([\d.]+)">(.*?)</word>', m.group(1)):
                ws.append((_h.unescape(w[4]), float(w[0]), float(w[1]), float(w[2]), float(w[3]), li))
        words.append(ws)
    return [os.path.join(d, f) for f in imgs], words


CANON = str.maketrans({'−': '-', '‘': "'", '’': "'", '“': '"', '”': '"', '～': '~', '：': ':'})


def find_text(ws, target):
    """슬라이드 글자 좌표에서 target(공백 무시)의 n번째 위치 → 줄별 사각형 (pt)."""
    m = re.match(r'^(.*?)(?:#(\d+))?$', target)
    want, nth = re.sub(r'\s', '', m.group(1)).translate(CANON), int(m.group(2) or 1)
    chars, pos = '', []
    for wi, w in enumerate(ws):
        t = w[0].translate(CANON)
        n = len(t)
        for ci, c in enumerate(t):
            if c.isspace():
                continue
            chars += c; pos.append((wi, ci, n))
    at = -1
    for _ in range(nth):
        at = chars.find(want, at + 1)
        if at < 0:
            return []
    lines = {}
    for wi, ci, n in pos[at:at + len(want)]:
        t, x0, y0, x1, y1, li = ws[wi]
        cx0 = x0 + (x1 - x0) * ci / n; cx1 = x0 + (x1 - x0) * (ci + 1) / n
        r = lines.setdefault((li, round(y0)), [cx0, y0, cx1, y1])
        r[0] = min(r[0], cx0); r[1] = min(r[1], y0); r[2] = max(r[2], cx1); r[3] = max(r[3], y1)
    return list(lines.values())


def resolve_targets(ws, spec):
    out, miss = [], []
    for sp in spec.split(' + '):
        sp = sp.strip()
        if sp.startswith('b:'):
            x0, y0, x1, y1 = map(float, sp[2:].split(','))
            rs = [[x0, y0, x1, y1]]
        elif sp.startswith('t:'):
            rs = find_text(ws, sp[2:])
        else:
            rs = []
        if not rs:
            miss.append(sp)
        out += [f'rect:{r[0] - 1:.1f},{r[1] - 1:.1f},{r[2] - r[0] + 2:.1f},{r[3] - r[1] + 2:.1f}' for r in rs]
    return ' + '.join(out), miss


def slide_title(n, ws):
    if n in SC.TITLE:
        return SC.TITLE[n]
    # 가장 위의 큰 글자 줄
    if not ws:
        return f'슬라이드 {n}'
    big = max(w[4] - w[2] for w in ws)
    top = [w for w in ws if w[4] - w[2] > 0.8 * big]
    li = min(top, key=lambda w: w[2])[5]
    return ' '.join(w[0] for w in ws if w[5] == li).replace(' ( ', '(').replace(' )', ')').replace('( ', '(')


class Part:
    def __init__(self, d):
        self.num, self.name, self.series = d['num'], d['name'], d['series']


def build_steps(part, imgs, words):
    steps = [dict(kind='title', num=part['num'], name=part['name'], items=part['items'], cap='')]
    for n in part['slides']:
        ws = words[n - 1]
        b64 = base64.b64encode(open(imgs[n - 1], 'rb').read()).decode()
        left = (f'<img src="data:image/jpeg;base64,{b64}" style="display:block;width:{LW}px;height:{LH}px;'
                f'background:#fff;box-shadow:0 0 0 2px #c9c3b5">')
        title = slide_title(n, ws)
        lines = []
        for line, cap, cues in SC.S.get(n, []):
            if line:
                lines = lines + [line]
            rcues, miss, at = [], [], 0
            for trig, tgt, label in cues:
                j = cap.find(trig, at)
                if j < 0:
                    miss.append(f'자막에 없거나 순서가 다름: {trig}')
                else:
                    at = j + 1
                spec, ms = resolve_targets(ws, tgt)
                miss += ms
                if spec:
                    rcues.append((trig, spec, label))
            steps.append(dict(kind='board', title=title, key=f's{n}', left=left, lw=LW, lines=list(lines), cap=cap,
                              cues=rcues, miss=miss, slide=n))
    return steps


def title_prefix(part):
    return f'{part["series"]} {part["num"]}편, {norm(part["name"])}. 이번 편에서 다룰 내용입니다. '


def frames(sec):
    return max(1, math.ceil(sec * FPS))


def render_part(pg, part, imgs, words):
    ch = Part(part)
    steps = build_steps(part, imgs, words)
    bad = 0
    for st in steps:
        if st['kind'] != 'board':
            continue
        if st['miss']:
            print(f'  !! 슬라이드 {st["slide"]}: 대상 없음 {st["miss"]}'); bad += 1
    if a.check:
        print(f'== {part["num"]}부: {len(steps)} steps, 문제 {bad}')
        return
    d = os.path.join(work, f'part{part["num"]}'); os.makedirs(d, exist_ok=True)
    only = [int(x) for x in a.only.split(',')] if a.only else None
    n = len(steps)
    clips, nfs, lst = [], [], []
    prev = None
    for i, st in enumerate(steps):
        if only is not None and st.get('slide') not in only:
            prev = st if st['kind'] == 'board' else None
            continue
        if st['kind'] == 'title':
            txt = title_prefix(part) + ' '.join(norm(x) + '.' for x in st['items'])
        else:
            txt = norm(st['cap'])
        w = speak(txt)
        speech = len(w) / SR
        need = LEAD + speech + TAIL
        if st['kind'] == 'title': need = max(need, 5.0)
        nf = frames(need)
        end = LEAD + speech
        data = dict(end=end + 0.1, slideW=720)
        windows = [(0, 0.65)]
        if st['kind'] == 'title':
            wds = txt.split(); wt = word_times(wds, w)
            k = len(title_prefix(part).split()); it = []
            for x in st['items']:
                it.append(wt[k] if k < len(wt) else 0.5); k += len(norm(x).split())
            data['it'] = it
            windows += [(t, 0.5) for t in it]
        else:
            wds = plain(st['cap']).split()
            wt = word_times(wds, w)
            data['cues'], data['caphtml'] = cue_data(plain(st['cap']), wds, wt, st['cues'])
            windows += [(c['t'], 0.7) for c in data['cues']]
            same = prev is not None and prev['kind'] == 'board' and prev['key'] == st['key']
            if st['lines'] and (not same or len(st['lines']) == len(prev['lines']) + 1):
                chunks = split_chunks(st['lines'][-1])
                data['chunks'] = chunks
                data['ck'] = chunk_times(chunks, wds, wt, max(0.2, end - 0.2))
                windows += [(t, 0.85) for t in data['ck']]
            else:
                data['chunks'] = []
        pg.set_content(page(ch, st, i, n, prev, data))
        pg.wait_for_function('[...document.images].every(i => i.complete)')
        pg.evaluate('setT(0)')
        miss = pg.evaluate('window.__miss || []')
        if miss: print(f'  !! 장면 {i}: 대상 못 찾음 {miss}', flush=True)
        idx = {0, nf - 1}
        for s0, ln in windows:
            for f in range(int(s0 * FPS), min(nf, math.ceil((s0 + ln) * FPS) + 1)):
                idx.add(f)
        idx = sorted(x for x in idx if 0 <= x < nf)
        if only is not None:
            ts = [c['t'] + 0.45 for c in data.get('cues', [])] or [nf / 2 / FPS]
            for f in [min(nf - 1, int(t * FPS)) for t in ts]:
                pg.evaluate(f'setT({f / FPS})')
                pg.screenshot(path=f'{a.out}/prev_{part["num"]}_{i:03d}_{f:04d}.png')
        else:
            for k, f in enumerate(idx):
                pg.evaluate(f'setT({f / FPS})')
                p = f'{d}/{i:03d}_{f:05d}.jpg'
                pg.screenshot(path=p, type='jpeg', quality=92)
                nxt = idx[k + 1] if k + 1 < len(idx) else nf
                lst.append((p, (nxt - f) / FPS))
        clips.append(w); nfs.append(nf)
        print(f'{part["num"]}부 {i + 1}/{n} {need:5.2f}s frames={len(idx)}', flush=True)
        prev = st if st['kind'] == 'board' else None
    if only is not None:
        return
    total_f = sum(nfs)
    audio = np.zeros(int(total_f / FPS * SR) + SR, dtype=np.float32)
    t0 = 0
    for k, w in zip(nfs, clips):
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
    name = os.path.join(a.out, f'{part["num"]:02d}편_{part["name"]}.mp4')
    tmp = os.path.join(d, 'tmp.mp4')
    r = subprocess.run(['ffmpeg', '-y', '-v', 'error', '-f', 'concat', '-safe', '0', '-i', lf, '-i', wav_path,
                        '-vf', f'fps={FPS},format=yuv420p', '-c:v', 'libx264', '-crf', '20', '-preset', 'veryfast',
                        '-af', 'loudnorm=I=-16:TP=-1.5:LRA=11', '-c:a', 'aac', '-b:a', '160k', '-ar', '44100',
                        '-t', f'{total_f / FPS:.3f}', '-movflags', '+faststart', tmp])
    if r.returncode == 0:
        os.replace(tmp, name)
        for p, _ in lst:
            os.remove(p)
    print(f'== {part["num"]}부: {n} steps, {total_f / FPS / 60:.1f} min, {len(lst)} frames -> {name}', flush=True)


imgs, words = prepare()
parts = [p for p in SC.PARTS if a.parts is None or str(p['num']) in a.parts.split(',')]
if a.check:
    for p in parts:
        render_part(None, p, imgs, words)
    sys.exit()
with sync_playwright() as p:
    exe = '/opt/pw-browsers/chromium'
    b = p.chromium.launch(executable_path=exe) if os.path.exists(exe) else p.chromium.launch()
    pg = b.new_page(viewport={'width': 1920, 'height': 1080})
    for part in parts:
        render_part(pg, part, imgs, words)
    b.close()
