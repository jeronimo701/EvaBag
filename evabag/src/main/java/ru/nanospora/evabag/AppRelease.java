package ru.nanospora.evabag;

import android.os.Build;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import javax.net.ssl.HttpsURLConnection;

final class AppRelease {
 static final long MAX_BYTES=512L*1024*1024;
 private static final String[] ABI={"arm64-v8a","armeabi-v7a","x86_64","x86"};
 record BuildInfo(String tag,String filename,String url,String sha,long bytes){}
 private AppRelease(){}

 static final class NoStableAndroidRelease extends IOException{
  NoStableAndroidRelease(){super("no stable Android APK");}
 }
 static final class NoCompatibleAndroidRelease extends IOException{
  NoCompatibleAndroidRelease(){super("no compatible Android APK for this ABI");}
 }

 static BuildInfo latest(AppCatalog.App app) throws Exception {return latest(app,null);}
 static BuildInfo latest(AppCatalog.App app,String installed) throws Exception {
  if(!app.downloadable())throw new NoStableAndroidRelease();
  String base="https://api.github.com/repos/"+app.owner()+"/"+app.repo()+"/releases";
  // A time bucket bypasses stale intermediary caches without a new URL for each row repaint.
  String check="check="+(System.currentTimeMillis()/300_000L);
  BuildInfo history=null, designated=null;Exception failed=null;
  try{history=selectAndroidFromHistory(new JSONArray(readReleaseResponse(base+"?per_page=20&"+check)),app,Build.SUPPORTED_ABIS);}
  catch(Exception failure){failed=failure;}
  // A missing or older candidate might be a cached page, or a publisher-designated asset outside
  // the first page. The same verified-asset filters apply to /latest. Never blindly prefer it.
  if(history==null||installedIsNewer(app,installed,history.tag())){
   try{
    JSONObject entry=new JSONObject(readReleaseResponse(base+"/latest?"+check));
    if(app.hasSeparateDesktopReleases()&&!entry.optString("tag_name").startsWith("android-v"))throw new NoStableAndroidRelease();
    designated=select(entry,app,Build.SUPPORTED_ABIS);
   }catch(Exception e){if(failed==null)failed=e;}
  }
  BuildInfo chosen=chooseNewest(app,history,designated);
  if(chosen!=null)return chosen;
  if(failed!=null)throw failed;
  throw new NoStableAndroidRelease();
 }
 static BuildInfo chooseNewest(AppCatalog.App app,BuildInfo history,BuildInfo designated){
  if(history==null)return designated;
  if(designated==null)return history;
  return hasUpdate(app,canonicalVersion(app,history.tag()),designated.tag())?designated:history;
 }
 private static String readReleaseResponse(String address)throws Exception{
  var c=(HttpsURLConnection)new URL(address).openConnection();
  c.setConnectTimeout(5000);c.setReadTimeout(7000);c.setInstanceFollowRedirects(false);
  c.setUseCaches(false);
  c.setRequestProperty("Cache-Control","no-cache, max-age=0");
  c.setRequestProperty("Pragma","no-cache");
  c.setRequestProperty("Accept","application/vnd.github+json");
  c.setRequestProperty("User-Agent","EvaBag-Android");
  try{
   int result=c.getResponseCode();
   if(result==404)throw new NoStableAndroidRelease();
   if(result!=200)throw new IOException("release unavailable");
   var data=new ByteArrayOutputStream();
   byte[] block=new byte[8192];
   try(var src=c.getInputStream()){
    int n;
    while((n=src.read(block))!=-1){if(data.size()+n>1024*1024)throw new IOException("release too large");data.write(block,0,n);}
   }
   return new String(data.toByteArray(),StandardCharsets.UTF_8);
  }finally{c.disconnect();}
 }

 // GitHub's /latest is publisher-designated and may point to an older or non-Android release.
 // Rank compatible stable Android assets from the first bounded page by version, not publication date.
 static BuildInfo selectAndroidFromHistory(JSONArray releases,AppCatalog.App app,String[] abis)throws IOException{
  BuildInfo chosen=null, preview=null;
  IOException unusable=null;
  for(int i=0;i<releases.length();i++){
   JSONObject entry=releases.optJSONObject(i);
   if(entry==null)continue;
   String tag=entry.optString("tag_name");
   if(app.hasSeparateDesktopReleases()&&!tag.startsWith("android-v"))continue;
   try{
    BuildInfo candidate=select(entry,app,abis);
    if(entry.optBoolean("prerelease",true)){preview=candidate;continue;}
    if(chosen==null||hasUpdate(app,canonicalVersion(app,chosen.tag()),candidate.tag()))chosen=candidate;
   }catch(NoStableAndroidRelease ignored){
    // A release without an eligible Android asset is not an update.
   }catch(IOException failure){
    if(unusable==null||!(failure instanceof NoCompatibleAndroidRelease))unusable=failure;
   }
  }
  if(chosen!=null)return chosen;
  if(preview!=null)return preview;
  if(unusable!=null)throw unusable;
  throw new NoStableAndroidRelease();
 }

 static BuildInfo select(JSONObject release,AppCatalog.App app,String[] abis) throws IOException {
  String tag=release.optString("tag_name");
  boolean preview=release.optBoolean("prerelease",true);
  if(release.optBoolean("draft",true)||!isStableTag(app,tag)
      ||preview&&!(AppCatalog.polka(app)&&"v0.1.12".equals(tag)))
   throw new NoStableAndroidRelease();
  JSONArray assets=release.optJSONArray("assets");
  if(assets==null)throw new NoStableAndroidRelease();
  BuildInfo winner=null;
  int score=Integer.MIN_VALUE;
  boolean duplicate=false, signedAndroidAsset=false;
  for(int i=0;i<assets.length();i++){
   JSONObject a=assets.optJSONObject(i);
   if(a==null||!"uploaded".equals(a.optString("state")))continue;
   String name=a.optString("name"), link=a.optString("browser_download_url"), digest=a.optString("digest");
   long count=a.optLong("size",-1);
   if(!name.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,140}\\.apk")||count<=0||count>MAX_BYTES||
      !digest.matches("sha256:[a-f0-9]{64}")||!isAssetLink(link,app,tag,name))continue;
   String low=name.toLowerCase(Locale.ROOT);
   if(low.matches(".*(?:^|[-_.])(debug|unsigned|test|split|beta|alpha)(?:[-_.]|$).*"))continue;
   if(!isAllowedAssetName(app,low)||!matchesStableAsset(app,tag,name))continue;
   if(preview&&!("EvaBooksTransfer-0.1.12.apk".equals(name)&&count==4602802L
       &&"sha256:7f8c2689b762ec5665a56945c4e5793ef0760bc794dc5f3cfc1744d85827340d".equals(digest)))continue;
   signedAndroidAsset=true;
   int fit=abiScore(app.obtainium()?low.replaceFirst("-release\\.apk$",".apk"):low,abis);
   if(fit<0)continue;
   if(fit>score){winner=new BuildInfo(tag,name,link,digest.substring(7),count);score=fit;duplicate=false;}
   else if(fit==score)duplicate=true;
  }
  if(winner==null)throw signedAndroidAsset?new NoCompatibleAndroidRelease():new NoStableAndroidRelease();
  if(duplicate)throw new IOException("no unique compatible signed release asset");
  return winner;
 }

 static boolean isAssetLink(String link,AppCatalog.App app,String tag,String name){
  try{
   URI u=URI.create(link);
   return "https".equals(u.getScheme())&&"github.com".equals(u.getHost())&&u.getPort()==-1&&
    u.getUserInfo()==null&&u.getRawQuery()==null&&u.getRawFragment()==null&&
    ("/"+app.owner()+"/"+app.repo()+"/releases/download/"+tag+"/"+name).equals(u.getRawPath());
  }catch(IllegalArgumentException ex){return false;}
 }

 // Only selected projects accept two-component versions. No global coercion.
 private static String canonicalVersion(AppCatalog.App app,String version){
  if(version==null)return null;
  String shortCore="(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)";
  boolean twoComponent = "APK-Catalog".equals(app.repo()) ||
   ("MemoryOfShadow".equals(app.repo()) && "ru.nanospora.evashadow.notebook".equals(app.packageName()));
  if(twoComponent&&version.matches("v?"+shortCore))
   return version+".0";
  if(app.hasSeparateDesktopReleases()){
   version=version.replaceFirst("^android-v","");
   if(version.matches("v?"+shortCore))return version+".0";
  }
  return version;
 }

 static boolean isStableTag(AppCatalog.App app,String tag){
  return tag!=null&&(!app.hasSeparateDesktopReleases()||tag.startsWith("android-v"))&&StableAppVersion.isStableTag(canonicalVersion(app,tag));
 }

 static StableAppVersion.Relation relation(AppCatalog.App app,String installed,String tag){
  return StableAppVersion.relation(canonicalVersion(app,installed),canonicalVersion(app,tag));
 }

 static boolean hasUpdate(AppCatalog.App app,String installed,String tag){
  return relation(app,installed,tag)==StableAppVersion.Relation.UPDATE;
 }

 static boolean installedIsNewer(AppCatalog.App app,String installed,String tag){
  return relation(app,installed,tag)==StableAppVersion.Relation.LOCAL_NEWER;
 }

 static boolean matchesStableAsset(AppCatalog.App app,String tag,String filename){
  if(AppCatalog.stableApkPrefix(app)==null)return true;
  String expected=AppCatalog.stableApkName(app,tag);
  return expected!=null&&expected.equals(filename);
 }
 static boolean matchesStableVersion(AppCatalog.App app,String tag,String version){
  if(AppCatalog.stableApkPrefix(app)==null)return true;
  String expected=canonicalVersion(app,tag);
  return expected!=null&&version!=null&&expected.replaceFirst("^v","").equals(version);
 }
 static boolean isAllowedAssetName(AppCatalog.App app,String low){
  if(app.obtainium())return low.matches("app(?:-arm64-v8a|-armeabi-v7a|-x86_64)?-release\\.apk");
  return !("ShadeRoutes".equals(app.repo())&&low.endsWith("-gl.apk"));
 }

 static boolean nativeAbisCompatible(java.util.zip.ZipFile apk,String[] abis){
  boolean nativeCode=false;
  var entries=apk.entries();
  while(entries.hasMoreElements()){
   String path=entries.nextElement().getName();
   String[] parts=path.split("/");
   if(parts.length!=3||!"lib".equals(parts[0])||!parts[2].endsWith(".so"))continue;
   nativeCode=true;
   for(String abi:abis)if(abi.equals(parts[1]))return true;
  }
  return !nativeCode;
 }

 static int abiScore(String name,String[] abis){
  // Explicitly recognized publisher naming alias. Actual native libraries remain checked
  // against SUPPORTED_ABIS after verified APK download; this is not universal fallback.
  if(name.endsWith("-arm64.apk"))name=name.substring(0,name.length()-10)+"-arm64-v8a.apk";
  for(String arch:ABI){
   if(!name.endsWith("-"+arch+".apk"))continue;
   for(int i=0;i<abis.length;i++)if(arch.equals(abis[i]))return 100-i;
   return -1;
  }
  if(name.endsWith("-universal.apk"))return 20;
  // No ABI suffix: the verified repositories may publish one universal APK.
  // Never treat unknown architecture aliases as a universal build.
  if(name.matches(".*[-_.](arm(?:v[0-9]+|64|hf|el)?|aarch64|x86(?:-64)?|mips[0-9]*|riscv[0-9]*)([-_.].*)?\\.apk"))return -1;
  return 10;
 }
}
