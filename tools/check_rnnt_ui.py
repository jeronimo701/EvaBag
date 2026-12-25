from pathlib import Path
root=Path(__file__).resolve().parents[1]/"evabag/src/main/java/ru/nanospora/evabag"
s=(root/"BagActivity.java").read_text(encoding="utf-8")
assert "if(!p.itAddon()&&(group==0?" in s
card=s[s.index("private void addPackCard("):s.index("private void activate(")]
assert "if(p.rnntBase())" in card and "addPackCard(sub,addon)" in card
assert "rnntAddonExpanded" in card and "paintAccordion(toggle,sub" in card
act=s[s.index("private void activate("):s.index("private void requestDownload(")]
assert "p.itAddon()&&!store.ready" in act and "setNegativeButton" in act and "requestDownload(p,true)" in act
assert "requestDownload(p,false)" in act
p=(root/"ModelsProvider.java").read_text(encoding="utf-8")
assert 'case "list_ready_speech_v1" -> p.speech()&&!p.itSpeech()' in p
assert 'case "list_ready_it_speech_v1" -> p.itSpeech()&&clientMayRead(p)' in p
assert 'p.itSpeech()?"ru.nanospora.fairykeyboard".equals(client())' in p
assert "store.verified(p,()->false)" in p and "verifiedForLease(exact" in p
assert "MODE_READ_ONLY" in p
print("PASS 9 RNNT nested card, consent entry, narrow-provider and verification static checks")
