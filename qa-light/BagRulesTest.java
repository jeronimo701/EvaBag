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
  System.out.println("Existing Bag QA and 11 version-transition assertions passed");
 }
}