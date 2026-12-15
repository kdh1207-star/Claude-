# 화면 공통 CSS (강의 소스 base.py와 같은 스타일)
CSS = """
*{box-sizing:border-box;margin:0;padding:0}
body{width:1920px;height:1080px;font-family:'Noto Sans CJK KR','Noto Sans KR',sans-serif;background:#f6f3ec;color:#1f2430;overflow:hidden;position:relative}
.hd{height:112px;display:flex;align-items:center;padding:0 64px;border-bottom:3px solid #1f2430;gap:28px}
.tag{background:#1f2430;color:#f6f3ec;font-size:26px;font-weight:700;padding:8px 18px;border-radius:6px}
.ttl{font-size:44px;font-weight:800;letter-spacing:-1px}
.body{position:absolute;top:112px;bottom:170px;left:0;right:0;display:flex;padding:34px 64px;gap:48px}
.L{width:var(--lw,800px);flex:none;overflow:hidden}.Li{width:max-content;max-width:none}
.R{flex:1;display:flex;flex-direction:column;gap:14px;min-width:0}
.ln{font-size:34px;line-height:1.38;padding:8px 18px;border-left:6px solid transparent;color:#6b7080}
.ln.now{color:#1f2430;background:#fff3c4;border-left-color:#e0a100}
.ln b,.ln strong{color:inherit}
.ans{font-weight:800;color:#b3261e}
.ln:not(.now) .ans{color:#a0605a}
.ft{position:absolute;left:0;right:0;bottom:0;height:170px;background:#1f2430;color:#f6f3ec;display:flex;align-items:center;padding:0 64px 10px;font-size:36px;line-height:1.4}
.bar{position:absolute;left:0;bottom:0;height:10px;background:#e0a100}
.cap{font-size:26px;color:#6b7080;margin:6px 0 10px;font-weight:700}
table{border-collapse:collapse;font-size:28px;background:#fff}
td,th{border:2px solid #c9c3b5;padding:6px 14px;text-align:center}
th{background:#ebe5d8;font-weight:700}
td.h{background:#ffd966;font-weight:800}
td.z{color:#b3261e;font-weight:800}
td.g{background:#d8ead3}
td.x{background:#f3d6d3}
.frac{display:inline-flex;flex-direction:column;vertical-align:middle;text-align:center;margin:0 6px;font-size:0.9em}
.frac>span:first-child{border-bottom:2px solid currentColor;padding:0 6px}
.box{background:#fff;border:2px solid #c9c3b5;border-radius:10px;padding:20px 26px;font-size:30px;line-height:1.55}
.box+.box{margin-top:18px}
.k{font-weight:800}
.title-card{position:absolute;inset:0;display:flex;flex-direction:column;justify-content:center;padding:0 140px;background:#1f2430;color:#f6f3ec}
.title-card .n{font-size:40px;color:#e0a100;font-weight:700}
.title-card .t{font-size:96px;font-weight:900;letter-spacing:-2px;margin:10px 0 40px}
.title-card li{font-size:40px;margin:10px 0 10px 40px;color:#d9d4c7}
"""
