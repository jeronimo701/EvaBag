# QA EvaBag 1.0.13

24 Dec 2026: public GitHub REST API history and latest for LapkiEva both returned v1.1.15, official asset LapkiEva-1.1.15-arm64.apk, SHA256 74e4f593613394ac91a57541c0577cf25183658b7d1a655ab096150c60751c64. Previous parser explicitly rejected -arm64.apk as an unknown ABI suffix, accepted old v1.1.12-arm64-v8a.apk and falsely labelled the installed version newer. Explicit arm64 alias now maps only to arm64-v8a; actual native ZIP ABI/package/signer/versionCode/download digest verification remains unchanged.

All direct built-in GitHub routes checked (public JSON metadata, not downloading APKs): Lapki v1.1.15, EvaShadow v2.0.10, MemoryOfShadow v1.13.0, EvaBag v1.0.8 (public), EvaDocs v1.1.9, EvaFiles v1.1.22, EvaBooksTransfer v0.1.12 (qualified exact preview), ShadowDesk v0.3.5, KomandDok android-v1.4 (snapshot excluded), NeonPlayer/NeonTorr v0.7.6, JacRed-Android v0.2.1, Ugol v0.5.4, ShadeRoutes v1.0.2 (GL variant excluded), na-rayone-rooms v0.2.13, APK-Catalog v1.2, Obtainium v1.7.6 (F-Droid assets excluded). APK digests present. No catalog version hard-coding. The 10 link-only cards remain unchanged.

Requests use no-cache/max-age=0, disabled connection cache and five-minute timestamp bucket. When compatible release history is missing or older than installed, revalidate /latest with same asset restrictions and keep the newer valid candidate. If still older, no download or downgrade; state says GitHub result has unconfirmed recency and shows check time. Recheck button checks metadata only. Rate limits and network errors continue to yield explicit failure and manual retry.

Physical device UI and actual installed versionCode not observed. Host-style tests and static UI checks only (no Binder, installer, or external app data touched).
