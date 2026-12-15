# 음성 파형 → 단어·판서 조각·큐 시각 (render_anim.py, render_pptx.py 공용)
import re, html as _h
import numpy as np
from ko_norm import norm

SR = 44100
LEAD = 0.35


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


