package ru.nanospora.evabag;
import java.util.*;

/** License whitelist for non-Eva applications; no wildcard, no future model ID fallback. */
final class OpenModelPolicy {
 record Open(String id,String sha,String source,String license,List<String> hashes){}
 static List<Open> all(){return List.of(
   new Open("qwen-2b","91c102fc9a86de80e427057ee938e1e34fcaf3bba956b7296e252406e05f36f6",
    "https://huggingface.co/bartowski/Qwen_Qwen3.5-2B-GGUF/tree/7d26695454df6de5fbcce2e58681e62dae06ce43","Apache-2.0",List.of("91c102fc9a86de80e427057ee938e1e34fcaf3bba956b7296e252406e05f36f6")),
   new Open("qwen-4b","217002fa8008ef4fc6d548353a3aebef055a96e6ff8e0e2c0953ef8254a89c14",
    "https://huggingface.co/ggml-org/Qwen3.5-4B-GGUF/tree/8d43d974efc48399cb58957ad49c8b26bf5a109c","Apache-2.0",List.of("217002fa8008ef4fc6d548353a3aebef055a96e6ff8e0e2c0953ef8254a89c14")),
   new Open("gigaam-v4-ru-en","6191bd6a3f666b4cdeb449d7629b08875de0aaf40afd512426fc27a31b3d064e","https://github.com/AndyShaman/BYDMate/releases/tag/asr-gigaam-v4","MIT",List.of("17667dcd9f5244a6b58fed7c15882e287ae883b609a03b6b6c2485e7e45560ac","4d2eff5a043cc91a9b42a58640acffd9081465067c300250dd261828b0cb6e86")),
   new Open("gigaam-v3","e1291d704460cab4a01716081170c86c12f6b15338a1534f71cc5956922adb52","https://huggingface.co/csukuangfj/sherpa-onnx-nemo-ctc-giga-am-v3-russian-2025-12-16/tree/32a4c7cc81809bd132e2d935ab99e9e6ab47fbec","MIT",List.of("f86ebfa0429ced91be6054fc344827e9c6c2572f3c318416cd974b06f66437ec","17cc514451bcceac9c280068c71502f8448f99e9fb1456b8d0761651fd0392f2")),
   new Open("gigaam-v3-punct","f9620a0099019c6afcee26525ef9ed3297fa50dd5691c1902af0c948fc1a470b","https://huggingface.co/csukuangfj/sherpa-onnx-nemo-transducer-punct-giga-am-v3-russian-2025-12-16/tree/a6039be7cee829a9044a69ac0ebaf1c191217c97","MIT",List.of("369f35a71bf288d3b8e0391fabd8dba5f2314088d440bca474056b7b4b6e66bf","38fc7475443ea2a26f63211ca350f73ac50fff824ab7a3876ee2bd610c53bbc4","602ff7017a93311aad34df1437c8d7f49911353c13d6eae7a6ee7b041339465c","39abae20e692998290c574e606f11a9edef2902a1995463fcff63d1490cf22b7")));}
 static Open lookup(ModelCatalog.Pack p){
  if(p==null||p.embeddings())return null;
  for(Open o:all())if(o.id().equals(p.id())&&o.sha().equals(p.sha())&&o.hashes().equals(p.parts().stream().map(ModelCatalog.Part::sha).collect(java.util.stream.Collectors.toList())))return o;
  return null;
 }
}
