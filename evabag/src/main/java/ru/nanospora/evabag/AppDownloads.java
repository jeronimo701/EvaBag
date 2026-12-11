package ru.nanospora.evabag;

import android.app.DownloadManager;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.MediaStore;
import org.json.JSONObject;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.util.Arrays;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** APK transfer is isolated from model downloads. The app never launches the package installer. */
final class AppDownloads {
 private static final long REFRESH_MS=300_000L;
 private static final String APK="application/vnd.android.package-archive";
 private static final ExecutorService queue=Executors.newSingleThreadExecutor();
 private static final ExecutorService checks=Executors.newFixedThreadPool(2);
 private static final java.util.Set<String> checking=ConcurrentHashMap.newKeySet();
 private static final ConcurrentHashMap<String,State> states=new ConcurrentHashMap<>();
 private static final ConcurrentHashMap<String,Boolean> working=new ConcurrentHashMap<>();
 private final Context app;
 private final SharedPreferences ledger;
 private final DownloadManager manager;
 private final Handler main=new Handler(Looper.getMainLooper());
 private final Runnable repaint;
 enum Problem { NONE, RELEASE, DOWNLOAD }
 record State(AppRelease.BuildInfo release,long checked,String notice,boolean busy,Problem problem){
  boolean offerReleasePage(){return problem!=Problem.NONE;}
 }
 record Job(long id,String stored,AppRelease.BuildInfo asset){}
 AppDownloads(Context active,Runnable repaint){
  app=active.getApplicationContext();this.repaint=repaint;
  ledger=app.getSharedPreferences("app_downloads_v1",Context.MODE_PRIVATE);
  manager=app.getSystemService(DownloadManager.class);
 }
 State state(AppCatalog.App item){return states.getOrDefault(item.repo(),new State(null,0,null,false,Problem.NONE));}
 PackageInfo installed(AppCatalog.App item){
  try{return app.getPackageManager().getPackageInfo(item.packageName(),0);}
  catch(PackageManager.NameNotFoundException ex){return null;}
 }
 boolean downloading(AppCatalog.App item){return ledger.contains("job:"+item.repo());}
 boolean isWorking(AppCatalog.App item){return working.containsKey(item.repo());}

 private void change(AppCatalog.App item,AppRelease.BuildInfo info,long checked,String notice,boolean busy){
  change(item,info,checked,notice,busy,Problem.NONE);
 }
 private void change(AppCatalog.App item,AppRelease.BuildInfo info,long checked,String notice,boolean busy,Problem problem){
  states.put(item.repo(),new State(info,checked,notice,busy,problem));
  main.post(repaint);
 }
 private void work(AppCatalog.App item,Runnable task){
  if(working.putIfAbsent(item.repo(),true)!=null)return;
  queue.execute(()->{try{task.run();}finally{working.remove(item.repo());main.post(repaint);}});
 }
 void refresh(AppCatalog.App item){
  var current=state(item);
  if(current.offerReleasePage())return; // Keep the recovery action until an explicit retry.
  if(current.checked()>0 && SystemClock.elapsedRealtime()-current.checked()<REFRESH_MS)return;
  if(!checking.add(item.repo()))return;
  checks.execute(()->{
   try{
    var info=AppRelease.latest(item);
    if(!isWorking(item)&&!downloading(item))change(item,info,SystemClock.elapsedRealtime(),null,false);
   }catch(Exception failure){
    if(!isWorking(item)&&!downloading(item))change(item,null,SystemClock.elapsedRealtime(),"Не удалось проверить релиз GitHub",false,Problem.RELEASE);
   }finally{checking.remove(item.repo());}
  });
 }
 void start(AppCatalog.App item){
  if(downloading(item))return;
  if(manager==null){
   change(item,null,SystemClock.elapsedRealtime(),"Загрузки Android недоступны.",false,Problem.DOWNLOAD);
   return;
  }
  work(item,()->{
   long now=SystemClock.elapsedRealtime();
   change(item,state(item).release(),now,"Проверяю последнюю версию…",true);
   AppRelease.BuildInfo asset;
   try{asset=AppRelease.latest(item);}
   catch(Exception failure){
    change(item,null,now,"Не удалось проверить релиз GitHub.",false,Problem.RELEASE);
    return;
   }
   try{
    String stored="eva-"+java.util.UUID.randomUUID()+".apk";
    DownloadManager.Request req=new DownloadManager.Request(Uri.parse(asset.url()))
      .setTitle(item.name()+" "+asset.tag())
      .setDescription("Скачивание официального APK из GitHub")
      .setMimeType(APK)
      .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
      .setDestinationInExternalFilesDir(app,Environment.DIRECTORY_DOWNLOADS,stored);
    long id=manager.enqueue(req);
    var values=new JSONObject();
    values.put("id",id);values.put("file",stored);values.put("tag",asset.tag());values.put("filename",asset.filename());
    values.put("url",asset.url());values.put("sha",asset.sha());values.put("bytes",asset.bytes());
    if(!ledger.edit().putString("job:"+item.repo(),values.toString()).commit()){
     manager.remove(id);throw new IOException("could not save download status");
    }
    change(item,asset,now,"Загружаю APK…",false);
   }catch(Exception failure){change(item,null,now,"Не удалось начать загрузку. Попробуй ещё раз.",false,Problem.DOWNLOAD);}
  });
 }
 private Job pending(AppCatalog.App item)throws Exception{
  String raw=ledger.getString("job:"+item.repo(),null);
  if(raw==null)return null;
  var o=new JSONObject(raw);String stored=o.getString("file");
  var a=new AppRelease.BuildInfo(o.getString("tag"),o.getString("filename"),o.getString("url"),o.getString("sha"),o.getLong("bytes"));
  if(!stored.matches("eva-[0-9a-f-]{36}\\.apk")||!a.filename().matches("[A-Za-z0-9][A-Za-z0-9._-]{0,140}\\.apk")||
     !AppRelease.isStableTag(item,a.tag())||!AppRelease.isAssetLink(a.url(),item,a.tag(),a.filename())||
     a.bytes()<=0||a.bytes()>AppRelease.MAX_BYTES||!a.sha().matches("[0-9a-f]{64}"))throw new IOException("invalid download record");
  return new Job(o.getLong("id"),stored,a);
 }
 void poll(AppCatalog.App item){
  if(manager==null||!downloading(item))return;
  work(item,()->{
   Job job=null;long now=SystemClock.elapsedRealtime();
   try{
    job=pending(item);
    if(job==null)return;
    try(var c=manager.query(new DownloadManager.Query().setFilterById(job.id()))){
     if(c==null||!c.moveToFirst())throw new IOException("download missing");
     int status=c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
     if(status==DownloadManager.STATUS_FAILED)throw new IOException("download failed");
     if(status!=DownloadManager.STATUS_SUCCESSFUL){
      long got=c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
      String note=status==DownloadManager.STATUS_PAUSED?"Жду сеть…":"Загрузка APK: "+Math.min(99,Math.max(0,100*got/job.asset().bytes()))+"%";
      change(item,job.asset(),now,note,false);return;
     }
    }
    change(item,job.asset(),now,"Проверяю APK…",true);
    File folder=app.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
    if(folder==null)throw new IOException("storage unavailable");
    File file=new File(folder,job.stored());
    validate(file,job.asset(),item);
    // Only the verified file goes to shared Downloads. File Manager can open it with Android consent.
    export(file,job.asset().filename());
    manager.remove(job.id());
    ledger.edit().remove("job:"+item.repo()).commit();
    change(item,job.asset(),now,"✓ APK в папке «Загрузки»",false);
   }catch(Exception failure){
    if(job!=null)try{manager.remove(job.id());}catch(RuntimeException ignored){}
    ledger.edit().remove("job:"+item.repo()).apply();
    change(item,state(item).release(),now,failure instanceof OlderBuild?
     "На телефоне уже версия новее. APK не сохранён.":
     failure instanceof OtherSigner?"Подпись APK отличается от установленного приложения.":
     "APK не прошёл загрузку или проверку. Попробуй ещё раз.",false,
     failure instanceof OlderBuild||failure instanceof OtherSigner?Problem.NONE:Problem.DOWNLOAD);
   }
  });
 }
 private void validate(File file,AppRelease.BuildInfo asset,AppCatalog.App item)throws Exception{
  if(!file.isFile()||file.length()!=asset.bytes())throw new IOException("wrong size");
  var digest=MessageDigest.getInstance("SHA-256");
  byte[] buf=new byte[128*1024];
  try(InputStream input=Files.newInputStream(file.toPath())){
   for(int n;(n=input.read(buf))!=-1;)digest.update(buf,0,n);
  }
  byte[] hash=digest.digest();
  var expected=new byte[32];for(int i=0;i<32;i++)expected[i]=(byte)Integer.parseInt(asset.sha().substring(i*2,i*2+2),16);
  if(!MessageDigest.isEqual(hash,expected))throw new IOException("wrong SHA");
  var pm=app.getPackageManager();
  var pkg=pm.getPackageArchiveInfo(file.getAbsolutePath(),PackageManager.GET_SIGNING_CERTIFICATES);
  if(pkg==null||!item.packageName().equals(pkg.packageName)||pkg.signingInfo==null)throw new IOException("wrong package/signature");
  try{
   var current=pm.getPackageInfo(item.packageName(),PackageManager.GET_SIGNING_CERTIFICATES);
   if(current.getLongVersionCode()>pkg.getLongVersionCode())throw new OlderBuild();
   if(current.signingInfo!=null){
    var signer=pkg.signingInfo.getApkContentsSigners();
    var installed=current.signingInfo.getApkContentsSigners();
    if(signer==null||installed==null||signer.length==0||installed.length==0)throw new OtherSigner();
    boolean exact=signer.length==installed.length&&Arrays.asList(signer).containsAll(Arrays.asList(installed));
    var chain=pkg.signingInfo.getSigningCertificateHistory();
    if(!exact&&(signer.length!=1||installed.length!=1||chain==null||!Arrays.asList(chain).contains(installed[0])))throw new OtherSigner();
   }
  }catch(PackageManager.NameNotFoundException ignored){}
 }
 private void export(File file,String name)throws IOException{
  var resolver=app.getContentResolver();
  var values=new ContentValues();
  values.put(MediaStore.Downloads.DISPLAY_NAME,name);
  values.put(MediaStore.Downloads.MIME_TYPE,APK);
  values.put(MediaStore.Downloads.RELATIVE_PATH,Environment.DIRECTORY_DOWNLOADS);
  values.put(MediaStore.Downloads.IS_PENDING,1);
  Uri target=resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
  if(target==null)throw new IOException("Downloads unavailable");
  boolean ok=false;
  try{
   try(var src=Files.newInputStream(file.toPath());var out=resolver.openOutputStream(target,"w")){
    if(out==null)throw new IOException("Downloads unavailable");
    byte[] buf=new byte[128*1024];for(int n;(n=src.read(buf))!=-1;)out.write(buf,0,n);
   }
   values.clear();values.put(MediaStore.Downloads.IS_PENDING,0);
   if(resolver.update(target,values,null,null)!=1)throw new IOException("could not save APK");
   ok=true;
  }finally{if(!ok)resolver.delete(target,null,null);}
 }
 static Intent downloadsScreen(){return new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS);}
 private static final class OlderBuild extends IOException{}
 private static final class OtherSigner extends IOException{}
}
