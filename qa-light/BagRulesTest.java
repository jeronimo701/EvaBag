package ru.nanospora.evabag;
import org.json.*;
import java.util.zip.*;
import java.nio.file.*;
class BagRulesTest {
 static final String[] ARM={"arm64-v8a","armeabi-v7a"},X86={"x86_64"};
 static AppCatalog.App app(String repo){return AppCatalog.GROUPS.stream().flatMap(g->g.apps().stream()).filter(a->repo.equals(a.repo())).findFirst().orElseThrow();}
 static JSONObject r(AppCatalog.App a,String tag,boolean pre,String... files){
  var assets=new JSONArray();
  for(String f:files)assets.put(new JSONObject().put("name",f).put("browser_download_url",a.repositoryPage()+"/releases/download/"+tag+"/"+f).put("digest","sha256:"+"a".repeat(64)).put("size",1).put("state","uploaded"));
  return new JSONObject().put("tag_name",tag).put("draft",false).put("prerelease",pre).put("assets",assets);
 }
 static void check(boolean yes){if(!yes)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  var o=AppCatalog.OBTAINIUM;
  var a=r(o,"v1.7.5",false,"app-arm64-v8a-fdroid-release.apk","app-release.apk","app-arm64-v8a-release.apk","app-x86_64-release.apk");
  check(AppRelease.select(a,o,ARM).filename().equals("app-arm64-v8a-release.apk"));
  check(AppRelease.select(a,o,X86).filename().equals("app-x86_64-release.apk"));
  check(AppRelease.select(a,o,new String[]{"x86"}).filename().equals("app-release.apk"));
  check(!AppRelease.isAssetLink("https://example.com/Obtainium.apk",o,"v1.7.5","Obtainium.apk"));
  var k=app("KomandDok");
  var history=new JSONArray().put(r(k,"windows-v1.9",false,"windows.zip")).put(r(k,"android-v1.5",true,"android.apk")).put(r(k,"android-v1.3",false,"android.apk")).put(r(k,"android-v1.4",false,"android.apk"));
  check(AppRelease.selectAndroidFromHistory(history,k,ARM).tag().equals("android-v1.4"));
  var lp=app("LapkiEva");
  var l=r(lp,"v0.1.0",false,"LapkiEva-0.1.0-arm64-v8a.apk");
  check(AppRelease.select(l,lp,ARM).filename().equals("LapkiEva-0.1.0-arm64-v8a.apk"));
  try{AppRelease.select(l,lp,X86);throw new AssertionError();}catch(AppRelease.NoCompatibleAndroidRelease expected){}
  check(AppRelease.select(r(app("APK-Catalog"),"v1.2",false,"APK-Catalog-v1.2.apk"),app("APK-Catalog"),ARM).tag().equals("v1.2"));
  check(AppRelease.installedIsNewer(lp,"0.1.2","v0.1.0"));
  check(AppRelease.installedIsNewer(lp,"0.1.2-alpha.1","v0.1.0"));
  check(!AppRelease.installedIsNewer(lp,"0.1.0","v0.1.0"));
  check(!AppRelease.installedIsNewer(lp,"0.1.0-alpha.1","v0.1.0"));
  check(AppRelease.hasUpdate(lp,"0.1.0-alpha.1","v0.1.0"));
  check(!AppRelease.installedIsNewer(lp,"custom","v0.1.0"));
  check(!AppRelease.installedIsNewer(lp,null,"v0.1.0"));
  check(AppRelease.installedIsNewer(k,"1.5","android-v1.4"));
  check(AppRelease.installedIsNewer(app("APK-Catalog"),"1.10","v1.2"));
  check(!AppRelease.hasUpdate(lp,"0.1.2","v0.1.0"));
  Path f=Files.createTempFile("abi-test",".apk");
  try{
   try(var z=new ZipOutputStream(Files.newOutputStream(f))){z.putNextEntry(new ZipEntry("lib/arm64-v8a/only.so"));z.closeEntry();}
   try(var z=new ZipFile(f.toFile())){check(AppRelease.nativeAbisCompatible(z,ARM));check(!AppRelease.nativeAbisCompatible(z,X86));}
  }finally{Files.deleteIfExists(f);}
  var self=app("EvaBag");
  check(self==AppCatalog.SELF&&self.downloadable()&&self.canTrack());
  check(self.packageName().equals("ru.nanospora.evabag"));
  check(AppCatalog.GROUPS.get(0).apps().contains(self));
  check(AppCatalog.GROUPS.stream().flatMap(g->g.apps().stream()).filter(self::equals).count()==1);
  check(self.repositoryPage().equals("https://github.com/jeronimo701/EvaBag"));
  check(AppRelease.select(r(self,"v0.1.4",false,"EvaBag-0.1.4.apk"),self,ARM).filename().equals("EvaBag-0.1.4.apk"));
  check(AppRelease.hasUpdate(self,"0.1.3","v0.1.4"));
  check(AppRelease.installedIsNewer(self,"0.1.3","v0.1.0"));
  check(!AppRelease.installedIsNewer(self,"0.1.3","v0.1.3"));
  try{AppRelease.select(r(self,"v0.1.4",true,"EvaBag-0.1.4.apk"),self,ARM);throw new AssertionError();}
  catch(AppRelease.NoStableAndroidRelease expected){}
  var memory=app("MemoryOfShadow");
  check(AppRelease.isStableTag(memory,"v1.13.0"));
  check(AppRelease.isStableTag(memory,"v1.13"));
  check(!AppRelease.isStableTag(memory,"v1.13-beta"));
  check(!AppRelease.isStableTag(lp,"v1.13"));
  check(AppRelease.hasUpdate(memory,"0.2.14","v1.13.0"));
  check(!AppRelease.hasUpdate(memory,"1.13","v1.13.0"));
  check(AppRelease.installedIsNewer(memory,"1.13","v0.2.14"));
  check(AppRelease.hasUpdate(memory,"1.13","v1.14.0"));
  check(AppRelease.select(r(memory,"v1.13.0",false,"MemoryOfShadow-1.13.apk"),memory,ARM).filename().equals("MemoryOfShadow-1.13.apk"));
  check(AppRelease.hasUpdate(self,"0.1.3","v1.0.3"));
  check(AppRelease.hasUpdate(lp,"0.1.9","v1.1.9"));
  var polka=app("EvaBooksTransfer");
  var desk=app("ShadowDesk");
  check(polka.packageName().equals("ru.jeronimo701.evabooks")&&desk.packageName().equals("ru.nanospora.evainbox"));
  var pinned=r(polka,"v0.1.12",true,"EvaBooksTransfer-0.1.12.apk");
  var asset=pinned.optJSONArray("assets").optJSONObject(0);
  asset.put("digest","sha256:7f8c2689b762ec5665a56945c4e5793ef0760bc794dc5f3cfc1744d85827340d").put("size",4602802L);
  check(AppRelease.selectAndroidFromHistory(new JSONArray().put(pinned),polka,ARM).tag().equals("v0.1.12"));
  check(AppRelease.selectAndroidFromHistory(new JSONArray().put(pinned).put(r(polka,"v0.1.11",false,"EvaBooksTransfer-0.1.11.apk")),polka,ARM).tag().equals("v0.1.11"));
  check(AppRelease.installedIsNewer(polka,"0.1.12","v0.1.11"));
  for(var bad:java.util.List.of(r(polka,"v0.1.12",true,"EvaBooksTransfer-0.1.12.apk"),
       r(polka,"v0.1.13",true,"EvaBooksTransfer-0.1.13.apk"),r(desk,"v0.3.4",true,"ShadowDesk-0.3.4.apk"))) {
   try{AppRelease.select(bad,bad.optString("tag_name").startsWith("v0.1")?polka:desk,ARM);throw new AssertionError();}
   catch(AppRelease.NoStableAndroidRelease expected){}
  }
  var staged=AppCatalog.custom("Adaptive-TV-Launcher",null,null);
  var pinnedApp=AppCatalog.custom("Adaptive-TV-Launcher","app.adaptivetv.launcher","a".repeat(64));
  check(staged.custom()&&staged.packageName()==null&&!staged.canTrack()&&pinnedApp.signerSha().equals("a".repeat(64)));
  check(AppCatalog.customRepo("https://github.com/jeronimo701/Adaptive-TV-Launcher/releases/tag/v0.6.19").equals("Adaptive-TV-Launcher"));
  for(String bad:java.util.List.of("https://github.com/another/Repo","https://evil.example/jeronimo701/Repo",
      "http://github.com/jeronimo701/Repo","https://github.com/jeronimo701/EvaBag/releases",
      "https://github.com/jeronimo701/Repo?x=1","https://github.com/jeronimo701/Repo/releases/../x")){
   try{AppCatalog.customRepo(bad);throw new AssertionError();}catch(IllegalArgumentException expected){}
  }
  try{AppRelease.select(r(staged,"v0.6.19",true,"Adaptive-0.6.19.apk"),staged,ARM);throw new AssertionError();}
  catch(AppRelease.NoStableAndroidRelease expected){}
  System.out.println("Existing Bag QA and 11 version-transition assertions passed");
 }
}