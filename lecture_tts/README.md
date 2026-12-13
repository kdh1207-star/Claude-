# 강의 영상 TTS 렌더러

운영관리 계산문제 강의(7편) 소스의 자막(`cap`)을 **Supertonic 한국어 TTS**로 읽어 음성을 넣고,
각 장면 길이를 음성 길이에 맞춰 다시 렌더링합니다.

- `ko_norm.py` — 자막을 TTS가 읽을 수 있는 한국어로 변환 (숫자 → 한자어/고유어 수사, ×÷=+−% 등 기호,
  알파벳·약어, d1/s2/P0 같은 기호+숫자, 은/는 조사 처리)
- `render_tts.py` — 장면별 음성 생성(캐시) → 장면 길이 = 0.35초 + 음성 + 0.65초 → PNG 프레임 →
  오디오 트랙 배치 → ffmpeg(H.264 + AAC, loudnorm -16 LUFS)

타이틀 장면은 자막이 없어서 "운영관리 계산문제 강의 N편, 제목. 이번 편에서 다룰 내용입니다. …" 를 읽습니다(최소 5초).

## 실행

```bash
pip install supertonic playwright
apt-get install -y fonts-noto-cjk ffmpeg
python3 render_tts.py <lec 폴더> out              # 7편 전부
python3 render_tts.py <lec 폴더> out c3,c5 --voice F1 --speed 1.1
```

옵션: `--voice` (M1–M5, F1–F5, 기본 M1), `--speed` (기본 1.05), `--steps` (합성 단계, 기본 10).
