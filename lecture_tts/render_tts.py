# 자막(cap)을 Supertonic 한국어 TTS로 읽고, 장면 길이를 음성에 맞춰 렌더링
# 사용: python3 render_tts.py <강의소스 lec 폴더> <출력 폴더> [c1,c2,...] [--voice M1] [--speed 1.05]
import sys, os, math, hashlib, subprocess, importlib, argparse, wave
import numpy as np

ap = argparse.ArgumentParser()
ap.add_argument('src'); ap.add_argument('out')
ap.add_argument('mods', nargs='?', default='c1,c2,c3,c4,c5,c6,c7')
ap.add_argument('--voice', default='M1')
ap.add_argument('--speed', type=float, default=1.05)
ap.add_argument('--steps', type=int, default=10)
ap.add_argument('--work', default=None)
a = ap.parse_args()

sys.path.insert(0, os.path.abspath(a.src))
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from base import render_html, dur
from ko_norm import norm
from supertonic import TTS
from playwright.sync_api import sync_playwright

FPS = 30
LEAD, TAIL = 0.35, 0.65          # 장면 시작 후 말 시작까지 / 말 끝난 뒤 여유
work = a.work or os.path.join(a.out, '_work')
os.makedirs(a.out, exist_ok=True)

tts = TTS()
SR = tts.sample_rate
style = tts.get_voice_style(a.voice)
cache_dir = os.path.join(work, 'tts'); os.makedirs(cache_dir, exist_ok=True)


def speak(text):
    key = hashlib.sha1(f'{a.voice}|{a.speed}|{a.steps}|{text}'.encode()).hexdigest()[:16]
    f = os.path.join(cache_dir, key + '.npy')
    if os.path.exists(f):
        return np.load(f)
    w, _ = tts.synthesize(text, voice_style=style, lang='ko', speed=a.speed, total_steps=a.steps)
    w = np.asarray(w, dtype=np.float32).reshape(-1)
    np.save(f, w)
    return w


def narration(ch, st):
    if st['kind'] == 'title':
        return (f'운영관리 계산문제 강의 {ch.num}편, {norm(ch.name)}. 이번 편에서 다룰 내용입니다. '
                + ' '.join(norm(x) + '.' for x in st['items']))
    return norm(st['cap']) if st['cap'].strip() else ''


def frames(sec):
    return max(1, math.ceil(sec * FPS))


with sync_playwright() as p:
    exe = '/opt/pw-browsers/chromium'
    b = p.chromium.launch(executable_path=exe) if os.path.exists(exe) else p.chromium.launch()
    pg = b.new_page(viewport={'width': 1920, 'height': 1080})
    for m in a.mods.split(','):
        ch = importlib.import_module(m).build()
        d = os.path.join(work, m); os.makedirs(d, exist_ok=True)
        n = len(ch.steps)
        clips, nf = [], []
        for i, st in enumerate(ch.steps):
            txt = narration(ch, st)
            w = speak(txt) if txt else None
            if w is not None:
                need = LEAD + len(w) / SR + TAIL
                if st['kind'] == 'title':
                    need = max(need, 5.0)
            else:
                need = dur(st)
            nf.append(frames(need)); clips.append(w)
            pg.set_content(render_html(ch, st, i, n))
            pg.wait_for_timeout(30)
            pg.screenshot(path=f'{d}/{i:03d}.png')
            print(f'{m} {i+1}/{n} {need:5.2f}s  {txt[:50]}', flush=True)

        # 오디오 트랙: 각 장면 시작 + LEAD 위치에 음성 배치
        total_f = sum(nf)
        audio = np.zeros(int(total_f / FPS * SR) + SR, dtype=np.float32)
        t0 = 0
        for k, w in zip(nf, clips):
            if w is not None:
                s = int((t0 / FPS + LEAD) * SR)
                audio[s:s + len(w)] += w
            t0 += k
        audio = audio[:int(total_f / FPS * SR)]
        peak = float(np.max(np.abs(audio))) or 1.0
        audio = audio * min(1.0, 0.95 / peak)
        wav_path = os.path.join(d, 'voice.wav')
        with wave.open(wav_path, 'wb') as wf:
            wf.setnchannels(1); wf.setsampwidth(2); wf.setframerate(SR)
            wf.writeframes((audio * 32767).astype('<i2').tobytes())

        # 영상: 프레임 단위로 정확한 길이 (concat duration)
        lst = os.path.join(d, 'list.txt')
        with open(lst, 'w') as f:
            for i, k in enumerate(nf):
                f.write(f"file '{d}/{i:03d}.png'\nduration {k / FPS:.6f}\n")
            f.write(f"file '{d}/{n-1:03d}.png'\n")
        name = os.path.join(a.out, f'{ch.num:02d}편_{ch.name}.mp4')
        tmp = os.path.join(d, 'tmp.mp4')
        r = subprocess.run(['ffmpeg', '-y', '-v', 'error', '-f', 'concat', '-safe', '0', '-i', lst, '-i', wav_path,
                            '-vf', f'fps={FPS},format=yuv420p', '-c:v', 'libx264', '-crf', '20', '-preset', 'veryfast',
                            '-tune', 'stillimage', '-af', 'loudnorm=I=-16:TP=-1.5:LRA=11', '-c:a', 'aac', '-b:a', '160k', '-ar', '44100',
                            '-t', f'{total_f / FPS:.3f}', '-movflags', '+faststart', tmp])
        if r.returncode == 0:
            os.replace(tmp, name)
        print(f'== {m}: {n} steps, {total_f / FPS / 60:.1f} min -> {name}', flush=True)
    b.close()
