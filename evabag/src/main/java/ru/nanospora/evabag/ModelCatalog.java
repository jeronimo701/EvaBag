package ru.nanospora.evabag;

import java.util.*;
import java.net.URI;

final class ModelCatalog {
 // A pinned source can be a whole file or an exact ZIP byte range. A negative start
 // indicates a raw file. Deflate is raw ZIP/DEFLATE, used only by the small tokenizer.
 record Source(URI url,long start,long transferBytes,long containerBytes,boolean deflated){
  boolean ranged(){return start>=0;}
  long end(){return start+transferBytes-1;}
 }
 record Part(String name,long length,String sha,Source source){
  Part(String name,long length,String sha){this(name,length,sha,null);}
 }
 static final String RNNT_ID="gigaam-v4-rnnt";
 static final String IT_ID="gigaam-dev-it-decoder";
 static final String IT_APK_URL="https://github.com/amidexe/govorun-lite/releases/download/v2.2.112/Govorun-Android-2.2.112.apk";
 static final String IT_APK_SHA="9926b4d32dabc5a2019b1c56de2fe8ffeb26f7c5437bc18e85b6a28f7ce980a4";
 static final long IT_APK_BYTES=381050543L;
 static final String IT_DECODER_URL="https://raw.githubusercontent.com/Realmagnum/govorun-lite/169064c82fdb296b634eeef78913e2e2145711a5/android/scripts/gigaam-dev/decoder.onnx";
 static final String IT_DECODER_BLOB="df5fa4aaa2707489743a81f8ea924c46578dca2d";
 record Pack(String id, String label, String summary, URI url, long bytes, String sha, List<Part> parts, boolean speech) {
  boolean embeddings(){return parts.size()>1&&!speech;}
  boolean rnntBase(){return RNNT_ID.equals(id);}
  boolean itAddon(){return IT_ID.equals(id);}
  boolean itSpeech(){return rnntBase()||itAddon();}
  boolean directParts(){return embeddings()||itSpeech();}
  boolean speechArchive(){return speech&&!directParts();}
  URI partUrl(Part part){return part.source()!=null?part.source().url():url.resolve(part.name());}
  long installedBytes(){ return parts.stream().mapToLong(Part::length).sum(); }
 }
 static List<Pack> all;
 static Pack find(String id) {
  for (Pack p : all) if (p.id().equals(id)) return p;
  return null;
 }
 private static Pack speech(String id,String label,String summary,String url,long bytes,String sha,String[] names,long[] sizes,String[] hashes){
  var parts=new ArrayList<Part>(); for(int i=0;i<names.length;i++)parts.add(new Part(names[i],sizes[i],hashes[i]));
  return new Pack(id,label,summary,URI.create(url),bytes,sha,List.copyOf(parts),true);
 }
 private static Pack llm(String id,String label,String repo,String rev,String name,long bytes,String sha){
  String use=switch(id){
   case "lfm-350m" -> "Самая лёгкая текстовая модель в каталоге. Для коротких простых ответов, когда важны размер и нагрузка.";
   case "lfm-12b" -> "Компактная модель для короткого офлайн-чата. Выбирай, если хочется попробовать Liquid и не скачивать крупную модель.";
   case "lfm3-17b" -> "Экспериментальная модель Liquid AI для сравнения стилей и перевода. Текущим Тени и Лапкам понадобится обновление движка. Лицензия: LFM Open License 1.0.";
   case "qwen-08b" -> "Лёгкий вариант для коротких фраз. Подходит для простых правок, но сложные стили и перевод лучше перепроверять.";
   case "qwen-2b" -> "Рекомендую для стилей и перевода RU ↔ EN. Разумный баланс размера и качества для повседневной работы.";
   case "qwen-4b" -> "Самая крупная Qwen в каталоге. Для более сложных запросов, если на телефоне хватает памяти и устраивает задержка.";
   default -> "Локальная модель текста";
  };
  return new Pack(id,label,use,URI.create("https://huggingface.co/"+repo+"/resolve/"+rev+"/"+name),bytes,sha,List.of(new Part(name,bytes,sha)),false);
 }
 private static Pack embeddingGemma(){
  var source=URI.create("https://huggingface.co/ggml-org/embeddinggemma-2-GGUF/resolve/6ea3e3a309d12a4779cfda98b8c19800d2d5da71/");
  var text=new Part("embeddinggemma-2-Q8_0.gguf",309855456L,"2188ac1deca4b77dffefd603c2776a9d76d9d74ec01841392982ebb840b09135");
  var media=new Part("mmproj-embeddinggemma-2-Q8_0.gguf",554821056L,"0531309472a6bc6f4b146c3736eee7795ec9db1903c25490d3c937490cef6dd8");
  return new Pack("embeddinggemma-2-q8","EmbeddingGemma 2 Q8 · 865 МБ",
      "Для поиска по смыслу: модель и модуль для медиа. Мешочек скачивает их и хранит локально, но сам поиск не запускает.",
      source,text.length()+media.length(),text.sha(),List.of(text,media),false);
 }
 private static Pack rnntBase(){
  var apk=URI.create(IT_APK_URL);
  var encoder=new Part("encoder.int8.onnx",242986632L,"1af20471da2556a18af2438b0729c62a020475f72b2f4fce5e01b6fc8f4357c3",new Source(apk,100387816L,242986632L,IT_APK_BYTES,false));
  var tokens=new Part("tokens.txt",5961L,"612c6364586d5f263bff74576767e4282729f1bc7ff89d112ac2300cead6f0d9",new Source(apk,343374512L,2853L,IT_APK_BYTES,true));
  var decoder=new Part("decoder.onnx",6423427L,"e92cd311b5a941d2f2e7cc1864548faa8318dc4d87613c262cedb5094afaad4b",new Source(apk,93964316L,6423427L,IT_APK_BYTES,false));
  return new Pack(RNNT_ID,"GigaAM v4 · RNNT",
    "Отдельная модель речи для совместимой версии Лапок Евы. Экспериментальный режим; обычная CTC-модель остаётся доступной. Энкодер и токены общие для RNNT и дополнения IT (MIT).",
    apk,249412912L,"887c722d9c36787c710a4a4fc059a24bd54e0e1b78bc4d0f6ca6d6481188ccb3",List.of(encoder,tokens,decoder),true);
 }
 private static Pack itAddon(){
  var decoder=new Part("decoder.dev.onnx",6417310L,"646c3bc98d319e1b3df7d04aefe29441c6c108d1b5aa9a5eeeb06a583335a29c",new Source(URI.create(IT_DECODER_URL),-1L,6417310L,6417310L,false));
  return new Pack(IT_ID,"GigaAM-Dev (IT) · дополнение",
    "Экспериментальный декодер технической речи. Нужна база GigaAM v4 RNNT выше. Только для Лапок Евы; обычная диктовка не заменяется, режим включается вручную. MIT.",
    URI.create(IT_DECODER_URL),6417310L,"32c4fd90234c7cdd550d8b080c925340f6568811b9b8c120d494d4e23dfce7de",List.of(decoder),true);
 }
 static {
  all=List.of(
   embeddingGemma(),
   speech("gigaam-v4-ru-en","GigaAM v4 · русский и английский","Рекомендую для Лапок: диктовка на русском и английском с пунктуацией","https://github.com/AndyShaman/BYDMate/releases/download/asr-gigaam-v4/sherpa-onnx-nemo-ctc-gigaam-v4-ru-en-int8.tar.bz2",160261337L,"6191bd6a3f666b4cdeb449d7629b08875de0aaf40afd512426fc27a31b3d064e",new String[]{"model.int8.onnx","tokens.txt"},new long[]{240292346L,841L},new String[]{"17667dcd9f5244a6b58fed7c15882e287ae883b609a03b6b6c2485e7e45560ac","4d2eff5a043cc91a9b42a58640acffd9081465067c300250dd261828b0cb6e86"}),
   rnntBase(),
   itAddon(),
   speech("gigaam-v3","GigaAM v3","Русские команды и простой текст; не расставляет знаки препинания","https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-nemo-ctc-giga-am-v3-russian-2025-12-16.tar.bz2",163286197L,"e1291d704460cab4a01716081170c86c12f6b15338a1534f71cc5956922adb52",new String[]{"model.int8.onnx","tokens.txt"},new long[]{224721476L,196L},new String[]{"f86ebfa0429ced91be6054fc344827e9c6c2572f3c318416cd974b06f66437ec","17cc514451bcceac9c280068c71502f8448f99e9fb1456b8d0761651fd0392f2"}),
   speech("whisper-tiny","Whisper Tiny","Компактный вариант для коротких фраз, когда важен размер модели","https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-whisper-tiny.tar.bz2",116204861L,"c46116994e539aa165266d96b325252728429c12535eb9d8b6a2b10f129e66b1",new String[]{"tiny-encoder.int8.onnx","tiny-decoder.int8.onnx","tiny-tokens.txt"},new long[]{12937772L,89855401L,816730L},new String[]{"d24fb083ae3b1041fc24e97971d60e280c9342201fbb67b0ab428a8b4a51a434","d2fece8dd42771f1df975c6c0445770d0c292bf7547c2cae04a6c0cc57540925","b34b360dbb493e781e479794586d661700670d65564001f23024971d1f2fa126"}),
   speech("gigaam-v3-punct","GigaAM v3 · с пунктуацией","Русская диктовка с заглавными буквами и знаками препинания","https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-nemo-transducer-punct-giga-am-v3-russian-2025-12-16.tar.bz2",170197019L,"f9620a0099019c6afcee26525ef9ed3297fa50dd5691c1902af0c948fc1a470b",new String[]{"encoder.int8.onnx","decoder.onnx","joiner.onnx","tokens.txt"},new long[]{224570820L,4600132L,2712896L,13354L},new String[]{"369f35a71bf288d3b8e0391fabd8dba5f2314088d440bca474056b7b4b6e66bf","38fc7475443ea2a26f63211ca350f73ac50fff824ab7a3876ee2bd610c53bbc4","602ff7017a93311aad34df1437c8d7f49911353c13d6eae7a6ee7b041339465c","39abae20e692998290c574e606f11a9edef2902a1995463fcff63d1490cf22b7"}),
   llm("lfm-350m","Liquid LFM2 350M · 219 МБ","LiquidAI/LFM2-350M-GGUF","8fdc9d526b7ed346b19257551b05816c7912ecc2","LFM2-350M-Q4_0.gguf",219306944L,"8e3ebc1c608dc8683adf8c3b3e6a40e2f4eab22aa33b908bff2ac03a1c16d796"),
   llm("lfm-12b","Liquid LFM2.5 1,2B · 696 МБ","LiquidAI/LFM2.5-1.2B-Instruct-GGUF","8ed288026e23958ad9dfa92d53ed773a8eee7125","LFM2.5-1.2B-Instruct-Q4_0.gguf",695751488L,"2ea801949d760cdf1a2cc04a54262c22c3c0c54f0769d57760c9adeb0e59233f"),
   llm("lfm3-17b","Liquid LFM3 1,7B · 1,10 ГБ","LiquidAI/LFM3-1.7B-GGUF","b3f2ae5d73cd3c91bf40e8ba752c648aa05dffdf","LFM3-1.7B-Q4_K_M.gguf",1099627808L,"3793e1e6e2266919d6e015287221b41100175a98eddaba92e111aed3b05c93c4"),
   llm("qwen-4b","Qwen3.5 4B · 3,03 ГБ","ggml-org/Qwen3.5-4B-GGUF","8d43d974efc48399cb58957ad49c8b26bf5a109c","Qwen3.5-4B-Q4_K_M.gguf",3032091584L,"217002fa8008ef4fc6d548353a3aebef055a96e6ff8e0e2c0953ef8254a89c14"),
   llm("qwen-2b","Qwen3.5 2B · 1,30 ГБ","bartowski/Qwen_Qwen3.5-2B-GGUF","7d26695454df6de5fbcce2e58681e62dae06ce43","Qwen_Qwen3.5-2B-Q4_0.gguf",1296764000L,"91c102fc9a86de80e427057ee938e1e34fcaf3bba956b7296e252406e05f36f6"),
   llm("qwen-08b","Qwen3.5 0,8B · 563 МБ","ggml-org/Qwen3.5-0.8B-GGUF","4c11520cef475dd40ed72ec4a1e68b26721bd769","Qwen3.5-0.8B-Q4_0.gguf",563036064L,"57d1997790d1744fba5b40a7317df71ea5e2acee28c47e78f0cce39c0703f8cf")
  );
 }
}
