from pathlib import Path
p=Path(__file__).resolve().parents[1]/"evabag/src/main/java/ru/nanospora/evabag/BagActivity.java"
s=p.read_text(encoding="utf-8")
assert 'var update=appBadge(box,neutralText,neutralBadge)' in s
assert 'StatusTone.appRelease(relation,state.checked()>0&&!state.busy()&&state.problem()!=AppDownloads.Problem.RELEASE)' in s
assert 'row.update().setTextColor(statusInk(tone))' in s
assert 'row.update().setBackground(background(statusFill(tone),8))' in s
assert 'paintStatusBadge(row.installed(),StatusTone.installed(installed!=null))' in s
assert 'row.note().setTextColor(state.problem()==AppDownloads.Problem.NONE?muted:statusInk(StatusTone.ERROR))' in s
assert 'view.setTextColor(statusInk(store.ready(pack)?resultTone:StatusTone.NEUTRAL))' in s
assert 'r.status().setTextColor(thisTask&&!busy&&t.error!=null?statusInk(StatusTone.ERROR):muted)' in s
def luminance(x):
 rgb=[int(x[i:i+2],16)/255 for i in (0,2,4)]
 return sum(a*(b/12.92 if b<=.04045 else ((b+.055)/1.055)**2.4) for a,b in zip((.2126,.7152,.0722),rgb))
pairs=[('e2ffeb','345b48'),('17442f','c5ead4'),('ffe387','574317'),('4b3300','ffe59b'),('dadbe4','34343c'),('45464d','e3e4e8'),('ffe0e4','632c37'),('7a1729','fce0e3')]
for ink,fill in pairs:
 a,b=sorted((luminance(ink),luminance(fill)));assert (b+.05)/(a+.05)>=4.5
print("PASS 8 actual UI binding checks + 8 dark/light badge contrast checks")
