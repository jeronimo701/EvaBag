package ru.nanospora.evabag;
import org.json.*;
import java.util.*;
import java.util.regex.Pattern;
import java.nio.file.*;
public final class VerifiedCatalogHostTest{
 static int checks;
 static void yes(boolean b){checks++;if(!b)throw new AssertionError("check "+checks);}
 static final String[] ARM={"arm64-v8a","armeabi-v7a"}, X86={"x86_64"};
 static JSONObject rel(AppCatalog.App a,String tag,boolean pre,String... names){
  var files=new JSONArray();
  for(String name:names)files.put(new JSONObject().put("name",name).put("state","uploaded")
     .put("browser_download_url",a.repositoryPage()+"/releases/download/"+tag+"/"+name)
     .put("size",1024).put("digest","sha256:"+"a".repeat(64)));
  return new JSONObject().put("tag_name",tag).put("draft",false).put("prerelease",pre).put("assets",files);
 }
 static void reject(AppCatalog.App a,JSONObject release,String[] abi)throws Exception{
  checks++;
  try{AppRelease.select(release,a,abi);throw new AssertionError("unexpected release: "+a.repo());}
  catch(AppRelease.NoStableAndroidRelease|AppRelease.NoCompatibleAndroidRelease expected){}
 }
 public static void main(String[] args)throws Exception{
  String[][] data={
    {"Navi","ru.jeronimo701.navi","v0.9.3","Navi-0.9.3-global-root-arm64.apk","3a37ea3125032361ce32634241611cc217f7b167369487be575abf166db62d24"},
    {"Televa","ru.jeronimo701.evatv","v0.2.0","Televa-0.2.0.apk","23181033f6f9f79dd03451e8ad85f8d026a920f582cfb8f9a142ab38d26e20b8"},
    {"Adaptive-TV-Launcher","app.adaptivetv.launcher","v1.1.16","Adaptive-TV-Launcher-1.1.16.apk","23181033f6f9f79dd03451e8ad85f8d026a920f582cfb8f9a142ab38d26e20b8"},
    {"EvaDay","ru.nanospora.evaday","v0.1.27","EvaDay-0.1.27.apk","23181033f6f9f79dd03451e8ad85f8d026a920f582cfb8f9a142ab38d26e20b8"},
    {"EvoRuler","ru.jeronimo701.evoruler","v0.1.12","EvoRuler-0.1.12.apk","c2ec000a31bb11e44412005b68d0f27f48230efedeb607adad6d65e1e16dd928"},
    {"FireLamp-Portable","ru.jeronimo701.firelamp.control","android-v1.2.19","EvaGarland-1.2.19.apk","8d0fa98b95cb7380d59d2d1e48406228a2cd0c4d3ba25b2568c023bdd4121122"}
  };
  var out=new ArrayList<String>();
  for(var d:data){
   var app=AppCatalog.builtIn(d[0]);yes(app!=null&&app.downloadable()&&app.canTrack()&&!app.custom());
   yes(app.packageName().equals(d[1])&&app.signerSha().equals(d[4]));
   yes(AppCatalog.stableApkName(app,d[2]).equals(d[3]));
   yes(AppRelease.select(rel(app,d[2],false,d[3],d[3].replace(".apk","-debug.apk")),app,ARM).filename().equals(d[3]));
   reject(app,rel(app,d[2],true,d[3]),ARM);
   reject(app,rel(app,d[2],false,d[3].replace(".apk","-preview.apk")),ARM);
   reject(app,rel(app,d[2],false,d[3].replaceAll("[0-9]+\\.[0-9]+\\.[0-9]+","99.99.99")),ARM);
   reject(app,rel(app,d[2],false,"wrong-release.apk"),ARM);
   String version=d[2].replaceFirst("^android-v","").replaceFirst("^v","");
   yes(AppRelease.matchesStableVersion(app,d[2],version));
   yes(!AppRelease.matchesStableVersion(app,d[2],version+"-preview"));
   yes(!AppRelease.matchesStableVersion(app,d[2],"99.99.99"));
   yes(AppRelease.relation(app,version,d[2])==StableAppVersion.Relation.CURRENT);
   yes(Pattern.compile(AppCatalog.obtainiumApkRegex(app)).matcher(d[3]).find());
   yes(Pattern.compile(AppCatalog.obtainiumApkRegex(app)).matcher(app.repositoryPage()+"/releases/download/"+d[2]+"/"+d[3]).find());
   yes(!Pattern.compile(AppCatalog.obtainiumApkRegex(app)).matcher(d[3].replace(".apk","-preview.apk")).find());
   yes(!Pattern.compile(AppCatalog.obtainiumApkRegex(app)).matcher("wrong-release.apk").find());
   yes(AppCatalog.storedRepo("https://github.com/jeronimo701/"+d[0]).equals(d[0]));
   checks++;try{AppCatalog.customRepo("https://github.com/jeronimo701/"+d[0]);throw new AssertionError();}catch(IllegalArgumentException expected){}
   out.add(ObtainiumConfig.filtered(app));
  }
  var televa=AppCatalog.builtIn("Televa");
  reject(televa,rel(televa,"v0.2.1-preview29",false,"Televa-0.2.1-preview29.apk"),ARM);
  yes(AppRelease.selectAndroidFromHistory(new JSONArray().put(rel(televa,"v0.2.1-preview29",true,"Televa-0.2.1-preview29.apk")).put(rel(televa,"v0.2.0",false,"Televa-0.2.0.apk")),televa,ARM).tag().equals("v0.2.0"));
  var fire=AppCatalog.builtIn("FireLamp-Portable");
  reject(fire,rel(fire,"v8.8.8",false,"EvaGarland-8.8.8.apk"),ARM);
  yes(AppRelease.selectAndroidFromHistory(new JSONArray().put(rel(fire,"s2mini-3.8.1-evagarland-17.8",false,"firmware.bin")).put(rel(fire,"android-v1.2.26-test7",true,"EvaGarland-1.2.26-test7.apk")).put(rel(fire,"android-v1.2.19",false,"EvaGarland-1.2.19.apk")),fire,ARM).tag().equals("android-v1.2.19"));
  reject(AppCatalog.builtIn("Navi"),rel(AppCatalog.builtIn("Navi"),"v0.9.3",false,"Navi-0.9.3-global-root-arm64.apk"),X86);
  yes(ObtainiumConfig.filtered(AppCatalog.SELF)==null);
  yes(ObtainiumConfig.filtered(AppCatalog.OBTAINIUM)==null);
  for(String repo:List.of("SpeechBlocker","Boris","OkdeskAndroid","OkdeskAssistant","UPScanner"))yes(AppCatalog.builtIn(repo)==null);
  Files.write(Path.of(args[0]),out,java.nio.charset.StandardCharsets.UTF_8);
  System.out.println("PASS "+checks+" verified stable catalog assertions");
 }
}
