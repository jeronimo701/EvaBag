# QA 1.0.12
- Baseline exact 1.0.11 final source ZIP SHA256 f33482b211e39cb3e50b4a604b33ef2558de6afbd61f64a9daefa4506b85070d.
- Full Java source compile and D8 release; ZIP CRC, zipalign, AAPT2 package/version checks passed. Package ru.nanospora.evabag, code22, min31 target34.
- 17 persistent authorization fixture checks, 72 existing broker checks, 7 synthetic FD checks, 10 link-only checks, 11 API entry checks, 14 model update UI static checks passed.
- Persistent consent records exact package/UID/current certificate set/first install time/model/generation; no capability token persisted. Internal provider, manifest permission declarations, pinned model catalog and link catalog unchanged.
- Every API request still verifies local model SHA and live caller. Revocation removes persistent consent and matching live tokens; on storage commit failure reports failure. Tokens expire after 10 minutes/process death; previously opened FD or a consumer copy cannot be revoked.
- No real Android device/emulator available: actual Android UI, saved prefs durability, reinstall/UID identity, URI permission lifecycle and model load remain to test. Host tests are not physical Binder tests.
