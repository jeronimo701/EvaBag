from pathlib import Path
s=(Path(__file__).resolve().parents[1]/"evabag/src/main/java/ru/nanospora/evabag/BagActivity.java").read_text()
entry=s.index("addDeveloperApi(col);")
assert s.index("addPackCard(section,p);")<entry<s.index("appScreen=buildAppScreen()")
assert "rows.put(p,new Row" in s[s.index("private void addPackCard("):s.index("private void activate(")]
u=s[s.index("private void addDeveloperApi("):s.index("private void showExternalGrants()")]
assert 'getBoolean("expanded",false)' in u
assert 'putBoolean("expanded",expanded)' in u
assert 'OpenModelPolicy.all()' in u
assert 'newPlainText("EvaBag API example",example)' in u
assert 'getAssets().open("external-model-api.md")' in u
assert 'https://' not in u and 'openConnection' not in u
assert 'this::showExternalGrants' in u
assert "10 минут" in u
assert "part" not in u or "ClipData" in u
assert (Path(__file__).resolve().parents[1]/"evabag/src/main/assets/external-model-api.md").is_file()
print("PASS 11 bottom API disclosure/entry-point checks; no Android rendering tested")
