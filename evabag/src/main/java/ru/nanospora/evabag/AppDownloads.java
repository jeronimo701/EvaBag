package ru.nanospora.evabag;

import android.app.DownloadManager;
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
import java.util.concurrent.atomic.AtomicBoolean;

/** APK transfer is isolated from model downloads. The system package installer always asks for consent. */
final class AppDownloads {
 private static final long REFRESH_MS=300_000L;
 private static final String APK="application/vnd.android.package-archive";
 private static final ExecutorService queue=Executors.newSingleThreadExecutor();
 private static final ExecutorService checks=Executors.newFixedThreadPool(2);
 private static final AtomicBoolean cleanupQueued=new AtomicBoolean();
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
  if(item.packageName()==null)return null;
  try{return app.getPackageManager().getPackageInfo(item.packageName(),0);}
  catch(PackageManager.NameNotFoundException ex){return null;}
 }
 boolean downloading(AppCatalog.App item){return ledger.contains("job:"+item.repo());}
 boolean isWorking(AppCatalog.App item){return working.containsKey(item.repo());}
 boolean isChecking(AppCatalog.App item){return checking.contains(item.repo());}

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
 void refresh(AppCatalog.App item){refresh(item,false);}
 void refresh(AppCatalog.App item,boolean explicit){
  if(!item.downloadable()||item.packageName()==null||downloading(item)||isWorking(item))return;
  var current=state(item);
  if(!explicit&&current.offerReleasePage())return; // Keep the recovery action until an explicit retry.
  if(!explicit&&current.checked()>0 && SystemClock.elapsedRealtime()-current.checked()<REFRESH_MS)return;
  if(!checking.add(item.repo()))return;
  if(explicit)change(item,null,0,"Проверяю релизы GitHub…",true);
  checks.execute(()->{
   try{
    var present=installed(item);
    var info=AppRelease.latest(item,present==null?null:present.versionName);
    if(!isWorking(item)&&!downloading(item))change(item,info,SystemClock.elapsedRealtime(),null,false);
   }catch(Exception failure){
    if(!isWorking(item)&&!downloading(item))change(item,null,SystemClock.elapsedRealtime(),releaseNotice(failure),false,Problem.RELEASE);
   }finally{checking.remove(item.repo());main.post(repaint);}
  });
 }
 void start(AppCatalog.App item){
  if(item.packageName()==null||downloading(item))return;
  if(manager==null){
   change(item,null,SystemClock.elapsedRealtime(),"Загрузки Android недоступны.",false,Problem.DOWNLOAD);
   return;
  }
  work(item,()->{
   long now=SystemClock.elapsedRealtime();
   change(item,state(item).release(),now,"Проверяю последнюю версию…",true);
   AppRelease.BuildInfo asset;
   try{var installedNow=installed(item);asset=AppRelease.latest(item,installedNow==null?null:installedNow.versionName);}
   catch(Exception failure){
    change(item,null,now,releaseNotice(failure),false,Problem.RELEASE);
    return;
   }
   PackageInfo present=installed(item);
   if(present!=null&&AppRelease.installedIsNewer(item,present.versionName,asset.tag())){
    change(item,asset,now,"GitHub вернул более старый номер. Актуальность ответа не подтверждена; APK не скачиваю.",false);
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
     !AppRelease.isStableTag(item,a.tag())||!AppRelease.matchesStableAsset(item,a.tag(),a.filename())||!AppRelease.isAssetLink(a.url(),item,a.tag(),a.filename())||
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
    File directory=VerifiedApkProvider.directory(app);
    if(!directory.isDirectory()&&!directory.mkdirs())throw new IOException("private storage unavailable");
    File target=new File(directory,job.stored());
    try{
     Files.copy(file.toPath(),target.toPath(),java.nio.file.StandardCopyOption.REPLACE_EXISTING);
     validate(target,job.asset(),item);
     synchronized(ledger){
      String old=ledger.getString("ready:"+item.repo(),null);
      if(!ledger.edit().remove("job:"+item.repo()).putString("ready:"+item.repo(),job.stored())
        .putBoolean("offer:"+item.repo(),!item.custom()).commit())throw new IOException("could not save verified package");
      if(VerifiedApkProvider.safeName(old)&&!job.stored().equals(old))new File(directory,old).delete();
     }
    }catch(Exception failure){target.delete();throw failure;}
    try{manager.remove(job.id());}catch(RuntimeException ignored){}
    change(item,job.asset(),now,"✓ APK проверен. Подтверди установку в Android.",false);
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
 record Identity(String packageName,String signerSha){}
 static Identity discover(Context context,AppCatalog.App item,AppRelease.BuildInfo asset)throws Exception{
  if(!item.custom()||item.packageName()!=null||asset.bytes()<=0||asset.bytes()>AppRelease.MAX_BYTES
   ||!AppRelease.isStableTag(item,asset.tag())||!AppRelease.isAssetLink(asset.url(),item,asset.tag(),asset.filename())
   ||!asset.sha().matches("[a-f0-9]{64}"))throw new IOException("Не удалось подтвердить источник APK.");
  File temporary=File.createTempFile("eva-identity-",".apk",context.getCacheDir());
  try{
   fetchForDiscovery(asset,temporary);
   PackageInfo pkg=verifiedArchive(context,temporary,asset);
   String signer=singleSignerSha(pkg);
   if(signer==null)throw new OtherSigner();
   if(AppCatalog.GROUPS.stream().flatMap(g->g.apps().stream()).anyMatch(a->pkg.packageName.equals(a.packageName())))
    throw new IOException("Такое приложение уже есть в каталоге.");
   AppCatalog.custom(item.repo(),pkg.packageName,signer); // Validate the discovered identity before storage.
   checkInstalled(context.getPackageManager(),pkg);
   return new Identity(pkg.packageName,signer);
  }finally{Files.deleteIfExists(temporary.toPath());}
 }
 private static void fetchForDiscovery(AppRelease.BuildInfo asset,File file)throws Exception{
  java.net.URI u=java.net.URI.create(asset.url());
  final long deadline=SystemClock.elapsedRealtime()+120_000L;
  for(int attempt=0;attempt<4;attempt++){
   String host=u.getHost();
   if(!"https".equals(u.getScheme())||u.getRawUserInfo()!=null||u.getPort()!=-1
      ||!("github.com".equals(host)||"release-assets.githubusercontent.com".equals(host)||"objects.githubusercontent.com".equals(host)))
    throw new IOException("Адрес загрузки не подтверждён.");
   var connection=(javax.net.ssl.HttpsURLConnection)u.toURL().openConnection();
   connection.setInstanceFollowRedirects(false);connection.setConnectTimeout(8000);connection.setReadTimeout(12000);
   connection.setRequestProperty("User-Agent","EvaBag-Android");
   try{
    int status=connection.getResponseCode();
    if(status==301||status==302||status==303||status==307||status==308){
     String to=connection.getHeaderField("Location");
     if(to==null)throw new IOException("Нет адреса APK.");
     java.net.URI next=u.resolve(to);
     if(!"release-assets.githubusercontent.com".equals(next.getHost())&&!"objects.githubusercontent.com".equals(next.getHost()))
       throw new IOException("Неожиданный адрес загрузки.");
     u=next;continue;
    }
    if(status!=200)throw new IOException("GitHub не отдал APK.");
    long size=connection.getContentLengthLong();
    if(size>=0&&size!=asset.bytes())throw new IOException("Не совпадает размер APK.");
    try(InputStream in=connection.getInputStream();var out=Files.newOutputStream(file.toPath())){
     byte[] chunk=new byte[128*1024];long wrote=0;
     for(int n;(n=in.read(chunk))!=-1;){
      if(Thread.currentThread().isInterrupted()||SystemClock.elapsedRealtime()>deadline)throw new IOException("Проверка APK прервана.");
      wrote+=n;if(wrote>asset.bytes())throw new IOException("Размер APK больше опубликованного.");
      out.write(chunk,0,n);
     }
     if(wrote!=asset.bytes())throw new IOException("Неполная загрузка APK.");
    }
    return;
   }finally{connection.disconnect();}
  }
  throw new IOException("Слишком много перенаправлений при загрузке APK.");
 }
 private static String shaSigner(android.content.pm.Signature signature)throws Exception{
  byte[] bytes=MessageDigest.getInstance("SHA-256").digest(signature.toByteArray());
  StringBuilder hex=new StringBuilder(64);
  for(byte b:bytes){hex.append(Character.forDigit((b>>>4)&15,16));hex.append(Character.forDigit(b&15,16));}
  return hex.toString();
 }
 private static String singleSignerSha(PackageInfo app)throws Exception{
  if(app.signingInfo==null)return null;
  var signers=app.signingInfo.getApkContentsSigners();
  return signers!=null&&signers.length==1?shaSigner(signers[0]):null;
 }
 private static boolean pinnedSignerApplies(PackageInfo pkg,String signer)throws Exception{
  if(singleSignerSha(pkg)==null||signer==null)return false;
  if(signer.equals(singleSignerSha(pkg)))return true;
  var history=pkg.signingInfo.getSigningCertificateHistory();
  if(history!=null)for(var known:history)if(signer.equals(shaSigner(known)))return true;
  return false;
 }
 private void validate(File file,AppRelease.BuildInfo asset,AppCatalog.App item)throws Exception{
  PackageInfo pkg=verifiedArchive(app,file,asset);
  if(!item.packageName().equals(pkg.packageName))throw new IOException("wrong package");
  if(item.signerSha()!=null&&!pinnedSignerApplies(pkg,item.signerSha()))throw new OtherSigner();
  if(!AppRelease.matchesStableVersion(item,asset.tag(),pkg.versionName))throw new IOException("wrong APK version");
  checkInstalled(app.getPackageManager(),pkg);
 }
 private static PackageInfo verifiedArchive(Context context,File file,AppRelease.BuildInfo asset)throws Exception{
  if(!file.isFile()||file.length()!=asset.bytes())throw new IOException("wrong size");
  var digest=MessageDigest.getInstance("SHA-256");
  byte[] buf=new byte[128*1024];
  try(InputStream input=Files.newInputStream(file.toPath())){
   for(int n;(n=input.read(buf))!=-1;)digest.update(buf,0,n);
  }
  byte[] hash=digest.digest();
  var expected=new byte[32];for(int i=0;i<32;i++)expected[i]=(byte)Integer.parseInt(asset.sha().substring(i*2,i*2+2),16);
  if(!MessageDigest.isEqual(hash,expected))throw new IOException("wrong SHA");
  try(var zip=new java.util.zip.ZipFile(file)){
   if(!AppRelease.nativeAbisCompatible(zip,android.os.Build.SUPPORTED_ABIS))
    throw new IOException("incompatible APK ABI");
  }
  var pkg=context.getPackageManager().getPackageArchiveInfo(file.getAbsolutePath(),PackageManager.GET_SIGNING_CERTIFICATES);
  if(pkg==null||pkg.signingInfo==null||pkg.signingInfo.getApkContentsSigners()==null
     ||pkg.signingInfo.getApkContentsSigners().length==0)throw new IOException("wrong package/signature");
  return pkg;
 }
 private static void checkInstalled(PackageManager pm,PackageInfo pkg)throws Exception{
  try{
   var current=pm.getPackageInfo(pkg.packageName,PackageManager.GET_SIGNING_CERTIFICATES);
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
 /** ACTION_VIEW result alone does not establish installation. Check Android on return/startup. */
 void cleanupReadyInstalled(){cleanupReadyInstalled(java.util.Collections.emptyList());}
 void cleanupReadyInstalled(java.util.Collection<AppCatalog.App> custom){
  var cleanupApps=new java.util.ArrayList<AppCatalog.App>();
  for(var group:AppCatalog.GROUPS)cleanupApps.addAll(group.apps());
  cleanupApps.addAll(custom);
  if(!cleanupQueued.compareAndSet(false,true))return;
  queue.execute(()->{
   try{
    for(var item:cleanupApps){
     if(!item.downloadable())continue;
     String name=ledger.getString("ready:"+item.repo(),null);
     try{
      File apk=readyFile(name);
      if(apk==null)continue;
      if(!apk.isFile()){
       if(retireReady(item,name,apk))main.post(repaint);
      }else if(isInstalled(item,apk)&&retireReady(item,name,apk)){
       var current=state(item);
       if(!downloading(item)&&!isWorking(item))
        change(item,current.release(),current.checked(),"✓ Приложение установлено. APK удалён.",false);
       else main.post(repaint);
      }
     }catch(RuntimeException | IOException ignored){ /* Unverified or inaccessible APK stays available. */ }
    }
   }finally{cleanupQueued.set(false);}
  });
 }
 private File readyFile(String name)throws IOException{
  if(!VerifiedApkProvider.safeName(name))return null;
  File directory=VerifiedApkProvider.directory(app).getCanonicalFile();
  File file=new File(directory,name);
  return file.equals(file.getCanonicalFile())?file:null;
 }
 private boolean isInstalled(AppCatalog.App item,File file){
  var pm=app.getPackageManager();
  try{
   var staged=pm.getPackageArchiveInfo(file.getAbsolutePath(),PackageManager.GET_SIGNING_CERTIFICATES);
   var present=pm.getPackageInfo(item.packageName(),PackageManager.GET_SIGNING_CERTIFICATES);
   return staged!=null&&InstalledApkRules.covered(item.packageName(),staged.packageName,
      staged.getLongVersionCode(),present.packageName,present.getLongVersionCode(),
      sameOrDescendantSigner(staged.signingInfo,present.signingInfo));
  }catch(PackageManager.NameNotFoundException | RuntimeException failure){return false;}
 }
 private static boolean sameOrDescendantSigner(android.content.pm.SigningInfo staged,android.content.pm.SigningInfo present){
  if(staged==null||present==null)return false;
  var a=staged.getApkContentsSigners();
  var b=present.getApkContentsSigners();
  if(a==null||b==null||a.length==0||b.length==0)return false;
  if(a.length==b.length&&Arrays.asList(a).containsAll(Arrays.asList(b)))return true;
  var lineage=present.getSigningCertificateHistory();
  return a.length==1&&b.length==1&&lineage!=null&&Arrays.asList(lineage).contains(a[0]);
 }
 private boolean retireReady(AppCatalog.App item,String expected,File file)throws IOException{
  synchronized(ledger){
   String ready="ready:"+item.repo();
   if(!expected.equals(ledger.getString(ready,null)))return false;
   Files.deleteIfExists(file.toPath());
   return ledger.edit().remove(ready).remove("offer:"+item.repo()).commit();
  }
 }

 boolean hasReady(AppCatalog.App item){
  String name=ledger.getString("ready:"+item.repo(),null);
  return VerifiedApkProvider.safeName(name)&&new File(VerifiedApkProvider.directory(app),name).isFile();
 }
 Uri readyApk(AppCatalog.App item) {
  String name=ledger.getString("ready:"+item.repo(),null);
  if(!VerifiedApkProvider.safeName(name))return null;
  try {
   File apk=readyFile(name);
   if(apk==null)return null;
   if(!apk.isFile()){retireReady(item,name,apk);return null;}
   var pkg=app.getPackageManager().getPackageArchiveInfo(apk.getAbsolutePath(),item.signerSha()!=null?PackageManager.GET_SIGNING_CERTIFICATES:0);
   if(item.signerSha()!=null&&(pkg==null||!pinnedSignerApplies(pkg,item.signerSha())))return null;
   var current=installed(item);
   if(pkg==null||!item.packageName().equals(pkg.packageName)
       ||current!=null&&current.getLongVersionCode()>pkg.getLongVersionCode()||isInstalled(item,apk)){
    retireReady(item,name,apk);return null;
   }
   return new Uri.Builder().scheme("content").authority(app.getPackageName()+".verified-apk")
      .appendPath(name).build();
  }catch(Exception failure){return null;}
 }
 boolean takeOffer(AppCatalog.App item){
  if(item.custom())return false;
  String key="offer:"+item.repo();
  if(!ledger.getBoolean(key,false))return false;
  return ledger.edit().remove(key).commit();
 }
 private static String releaseNotice(Exception failure){
  if(failure instanceof AppRelease.NoCompatibleAndroidRelease)return "Нет стабильного APK для архитектуры устройства.";
  if(failure instanceof AppRelease.NoStableAndroidRelease)return "Нет подходящего стабильного APK в релизах GitHub.";
  return "Не удалось проверить релиз GitHub.";
 }
 private static final class OlderBuild extends IOException{OlderBuild(){super("На устройстве уже есть версия новее.");}}
 private static final class OtherSigner extends IOException{OtherSigner(){super("Не удалось подтвердить подпись APK или она отличается от установленной.");}}
}
