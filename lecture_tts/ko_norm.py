# 자막(cap) → TTS용 한국어 읽기 문자열 변환
import re

DIG = '영일이삼사오육칠팔구'
NATIVE = {1: '한', 2: '두', 3: '세', 4: '네', 5: '다섯', 6: '여섯', 7: '일곱', 8: '여덟', 9: '아홉', 10: '열',
          11: '열한', 12: '열두', 13: '열세', 14: '열네', 15: '열다섯', 16: '열여섯', 17: '열일곱', 18: '열여덟',
          19: '열아홉', 20: '스무'}
LETTER = dict(zip('ABCDEFGHIJKLMNOPQRSTUVWXYZ',
                  ['에이', '비', '씨', '디', '이', '에프', '지', '에이치', '아이', '제이', '케이', '엘', '엠', '엔',
                   '오', '피', '큐', '알', '에스', '티', '유', '브이', '더블유', '엑스', '와이', '제트']))
WORDS = [('Minimax Regret', '미니맥스 리그렛'), ('Maximax', '맥시맥스'), ('Maximin', '맥시민'),
         ('Akron', '애크런'), ('Room', '룸'), ('M/M/1', '엠 엠 원'), ('M/M/S', '엠 엠 에스'),
         ('μ', '뮤'), ('λ', '람다'), ('ρ', '로우'), ('Σ', '시그마'), ('²', ' 제곱')]


def sino4(n):  # 0 < n < 10000
    out = ''
    for unit, v in (('천', 1000), ('백', 100), ('십', 10), ('', 1)):
        d = n // v % 10
        if d:
            out += ('' if d == 1 and unit else DIG[d]) + unit
    return out


def sino(n):
    if n == 0:
        return '영'
    out = ''
    for unit, v in (('조', 10**12), ('억', 10**8), ('만', 10**4), ('', 1)):
        part = n // v % 10000
        if part:
            out += ('' if part == 1 and unit == '만' else sino4(part)) + unit
    return out


def num(tok, after=''):
    tok = tok.replace(',', '')
    if '.' in tok:
        a, b = tok.split('.')
        return sino(int(a)) + ' 점 ' + ''.join(DIG[int(c)] for c in b)
    n = int(tok)
    # 1만 → 만, 1천 → 천 (뒤에 단위 글자가 바로 붙은 경우)
    if n == 1 and after[:1] in ('만', '천', '백'):
        return ''
    return sino(n)


NATIVE_CNT = r'(?:명|개(?!월)|대(?![안각])|가지|시간)'


def norm(t):
    t = re.sub('<[^>]+>', '', t).replace('&nbsp;', ' ')
    for a, b in WORDS:
        t = t.replace(a, b)
    t = re.sub(r'\$\s?(\d[\d,]*(?:\.\d+)?)', r'\1달러', t)   # $400 → 400달러
    t = t.replace('"', '').replace('“', '').replace('”', '')
    t = re.sub(r'(?<=[가-힣])(?=\d)', ' ', t)          # 업무4 → 업무 4
    # d1, s2, P0 처럼 기호+숫자는 영어식으로 (d3는 → 디쓰리는)
    t = re.sub(r'(?<![A-Za-z])([A-Za-z])(\d)(?!\d|\.\d)',
               lambda m: m.group(1) + ['제로', '원', '투', '쓰리', '포', '파이브', '식스', '세븐', '에잇', '나인'][int(m.group(2))], t)
    t = re.sub(r'(?<=\d)(?=명|번)', ' ', t)
    t = re.sub(r'\([^)]*\)(?=[가-힣])', '', t)          # 1(왼쪽 위)과 → 1과
    # 기호
    t = re.sub(r'(\w)→(\w+)', r'\1에서 \2로', t)
    t = t.replace('→', ', ')
    t = re.sub(r'(?<=[\d.])\s*~\s*(?=\d)', '에서 ', t)
    t = t.replace('~', '에서 ')
    t = re.sub(r'(?<=\w)\s*[–]\s*(?=\w)', ' ', t)
    t = re.sub(r'(?<=[\dA-Za-z)])\s*[−-]\s*(?=\d)', ' 빼기 ', t)
    t = re.sub(r'(?<=\S)\s+[−-]\s+(?=\d)|(?<=[가-힣])[−-](?=\d)', ' 빼기 ', t)   # 'a − 3', '값−3' (붙은 '−3'은 음수)
    t = re.sub(r'[−-](?=\d)', '마이너스 ', t)
    t = re.sub(r'(?<=\S)[−](?=\S)', ' 빼기 ', t)
    t = re.sub(r'\s*×\s*', ' 곱하기 ', t)
    t = re.sub(r'\s*[÷/]\s*', ' 나누기 ', t)
    t = re.sub(r'\s*\+\s*', ' 더하기 ', t)
    t = re.sub(r'\s*=\s*', '\x01 ', t)
    t = t.replace('%', ' 퍼센트').replace('·', ', ').replace(':', ',')
    t = re.sub(r'\s*\(([^)]*)\)\s*', r', \1, ', t)
    # 월 이름
    t = re.sub(r'\b6월', '유월', t)
    t = re.sub(r'\b10월', '시월', t)
    # 고유어 수사 + 단위
    t = re.sub(r'(?<![\d.,])(\d{1,2})(?![\d.,])(\s?)(?=' + NATIVE_CNT + ')',
               lambda m: (NATIVE[int(m.group(1))] + ' ') if 1 <= int(m.group(1)) <= 20 else m.group(0), t)
    # 나머지 숫자 (한자어)
    t = re.sub(r'\d{1,3}(?:,\d{3})+(?:\.\d+)?|\d+(?:\.\d+)?',
               lambda m: num(m.group(0), t[m.end():m.end() + 1]), t)
    # 남은 로마자는 알파벳 이름으로 읽기 (약어는 붙여서)
    t = re.sub(r'[A-Za-z]+', lambda m: ''.join(LETTER[c.upper()] for c in m.group(0)), t)
    # '=' 자리: 앞 글자 받침에 따라 은/는
    t = re.sub(r'(.)\x01', lambda m: m.group(1) + ('은' if '가' <= m.group(1) <= '힣' and (ord(m.group(1)) - 0xAC00) % 28 else '는'), t)
    t = re.sub(r'\s+([,.?!])', r'\1', t)
    t = re.sub(r',\s*,', ',', t)
    t = re.sub(r'^\s*,\s*|\s*,\s*$', '', t)
    t = re.sub(r'\s+', ' ', t).strip()
    return t


if __name__ == '__main__':
    import sys
    for line in open(sys.argv[1], encoding='utf-8'):
        line = line.strip()
        if line and not line.startswith('=='):
            print(norm(line))
