from pathlib import Path
from re import search
s=(Path(__file__).resolve().parents[1]/'evabag/src/main/java/ru/nanospora/evabag/BagActivity.java').read_text()
entry=s.index('addModelUpdates(col);')
start=s.index('private void addModelUpdates(')
end=s.index('private Button accordionButton()',start)
u=s[start:end]
assert entry<start
assert 'paintAccordion(toggle,section,"Обновления моделей",prefs.getBoolean("expanded",false))' in u
assert 'putBoolean("expanded",expanded)' in u
assert u.index('uiRows.put(row.pack().id(),status)')<u.index('MODEL_CHECK.execute')
assert 'for(var row:ModelUpdateRows.all())' in u
assert 'ModelUpdateRows.installed(store::ready)' in u
assert 'store.verified(pack' in u
assert 'if(total==0){check.setEnabled(true);return;}' in u
assert 'progress.setText("Проверено: "+done+" из "+total)' in u
assert 'view.setText(store.ready(pack)?result:ModelUpdateRows.localState(pack,store))' in u
assert 'catch(Exception failure){status=ModelUpdateRows.failed();tone=StatusTone.ERROR;}' in u
assert 'getBoolean("on_open",false)' in u
assert 'check.performClick()' in u
assert 'wifiDownload.setEnabled(false)' in u
print('PASS 14 static UI entry/state checks; no Android rendering tested')
