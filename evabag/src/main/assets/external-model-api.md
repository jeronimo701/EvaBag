# EvaBag external model API v1

The ordinary signed Eva provider remains unchanged. External apps may request an already installed model without receiving signature-level permission. They cannot start model downloads, browse the model folder, write files, or call inference through this API.

An external app starts an Activity for result:
- action: ru.nanospora.evabag.REQUEST_OPEN_MODEL_V1
- package: ru.nanospora.evabag
- extra model_id: qwen-2b, qwen-4b, gigaam-v3, gigaam-v3-punct, or gigaam-v4-ru-en (only the exact licensed pinned files).

Declare the EvaBag package in your Android manifest queries. Start the Activity for result, rather than sending an implicit browser deep link. A manual consent interface in EvaBag lists the requesting app's actual Android package, signer digest and the selected model. Consent may be for ten minutes or indefinite. Indefinite consent records the actual package, current exact signer set, UID, installation time and selected model generation. Each subsequent request rechecks identity and installed file SHA before issuing a fresh limited token; reinstall or signer/generation change requires fresh consent. No remembered blanket permission or permanent URI. Cancelled or rejected requests return RESULT_CANCELED.

RESULT_OK:
- data URI: content://ru.nanospora.evabag.external-models/v1/<opaque-token>/<filename>
- read-only FLAG_GRANT_READ_URI_PERMISSION only.
- extras: model_id, generation, sha256, size (first part, backward compatibility), ttl_seconds=600, license, license_source, license_notice; part_names, part_sha256 and part_sizes arrays describe all components in ClipData order. All ClipData URIs share one grant token and generation. Open each exact URI separately.
- open via ContentResolver.openFileDescriptor(uri,"r"). Load the model with your own compatible runtime. Verify size and supplied SHA before inference.

The provider is non-exported, with explicit URI grants. Android also binds its access check to the original caller identity: actual UID, package and exact signing certificate SHA set; shared UID ambiguity is rejected. Tokens point to one immutable generation and that model’s exact approved parts. There is no wildcard granting, prefix access, persistence or mutation. The app's UI has Доступ сторонних приложений → Отозвать; indefinite consent and all its current tokens can be revoked together; each token expires after 10 min or Bag process death, whichever is first. Android may end the URI permission earlier when the recipient's Activity/task ends. The original caller can request access again. Revocation only blocks future opens; Android cannot revoke an already opened descriptor or a copy made by the consumer.

Initial approved revisions:
- Qwen3.5 2B Q4_0, converted artifact from bartowski/Qwen_Qwen3.5-2B-GGUF at 7d26695454df6de5fbcce2e58681e62dae06ce43, Apache-2.0.
- Qwen3.5 4B Q4_K_M, ggml-org/Qwen3.5-4B-GGUF at 8d43d974efc48399cb58957ad49c8b26bf5a109c, Apache-2.0.
The exact revision, source link and digest are pinned in source. Three MIT GigaAM bundles are also approved: GigaAM v3 CTC (model + tokens), v3 punctuated transducer (encoder, decoder, joiner, tokens), v4 bilingual CTC (model + tokens). Every ONNX SHA-256 and token hash matches the independently checked publisher-converter revision. The grant response includes the full MIT text/copyright notice. Other models are not exposed, including Qwen 0.8B (this artifact says license other). Respect model notices and license; no authority to redistribute models is implied.

Sample: examples/open-model-client. This small test client requests Qwen 2B or GigaAM v4 permission, opens/closes all returned FDs, reports sizes, does not copy or read model bytes. It uses an unrelated test certificate. The host security test uses only synthetic capability facts; it does not expose fixtures in production. Physical Android grant lifecycle, dialog navigation and actual engine loads remain to test.
