package ru.nanospora.evabag.translation;
import android.app.DownloadManager;
import android.content.Context;
import android.database.Cursor;
import android.os.Bundle;
import android.os.SystemClock;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.mlkit.common.model.DownloadConditions;
import com.google.mlkit.common.model.RemoteModelManager;
import com.google.mlkit.nl.translate.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
final class Engine {
 static final String VERSION="1.0.17";
 static final Set<String> URLS=Set.of("https://redirector.gvt1.com/edgedl/translate/offline/v5/high/r29/en_ru.zip","https://dl.google.com/translate/offline/v5/high/r29/en_ru.zip");
 private static volatile Engine instance;
 private static boolean sdkInitialized;
 static synchronized Engine get(Context c){if(!DeviceSupport.supported(c))throw new IllegalStateException("unsupported_device");if(instance==null){Context app=c.getApplicationContext();if(!sdkInitialized){com.google.mlkit.common.MlKit.initialize(app);sdkInitialized=true;}instance=new Engine(app);}return instance;}
 static String knownModelStatus(){Engine e=instance;if(e==null)return "Русский пакет: статус неизвестен · откройте переводчик";String s=e.state;return switch(s){case "ready"->e.ready?"Русский пакет установлен":"Русский пакет: проверяется";case "idle"->"Русский пакет не установлен";case "downloading"->"Русский пакет загружается";case "paused"->"Загрузка русского пакета приостановлена";case "stalled"->"Загрузка русского пакета: нет прогресса";case "cancelling"->"Отмена загрузки русского пакета";case "checking"->"Русский пакет: проверяется";default->"Русский пакет: статус неизвестен · откройте переводчик";};}

 private final ExecutorService lane=Executors.newSingleThreadExecutor();
 private final ScheduledExecutorService timer=Executors.newSingleThreadScheduledExecutor();
 private final RemoteModelManager models=RemoteModelManager.getInstance();
 private final TranslateRemoteModel ru=new TranslateRemoteModel.Builder("ru").build();
 private final Map<String,Translator> cache=new HashMap<>();
 private final DownloadManager dm;
 private final android.content.SharedPreferences options;
 private volatile boolean ready=false,wifi=false,active=false,cancelling=false,downloadSettled=true,resetSettled=false,resetOk=false;
 private boolean readyKnown=false,checkingReady=true,deleting=false;
 private Set<Long> rowsBefore=Collections.emptySet();
 private final AtomicBoolean translating=new AtomicBoolean();
 private volatile String state="checking",message="Проверка пакета";
 private volatile long started=0,lastProgress=0,bytes=-1,total=-1;
 private volatile int dmStatus=-1,dmReason=-1;
 private long progressId=-1,progressBytes=-1;
 private Engine(Context c){options=c.getSharedPreferences("translation_options",Context.MODE_PRIVATE);wifi=options.getBoolean("wifi_only",false);dm=(DownloadManager)c.getSystemService(Context.DOWNLOAD_SERVICE);lane.execute(()->refresh(null));timer.scheduleWithFixedDelay(this::observe,1,1,TimeUnit.SECONDS);}
 private static final class Row {long id,bytes,total;int status,reason;}
 private List<Row> rows(){
  if(dm==null)return null;
  try(Cursor c=dm.query(new DownloadManager.Query())){
   if(c==null)return null;List<Row> out=new ArrayList<>();
   while(c.moveToNext()){
    if(!URLS.contains(c.getString(c.getColumnIndexOrThrow(DownloadManager.COLUMN_URI))))continue;
    Row r=new Row();r.id=c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_ID));r.bytes=DownloadPolicy.bytes(c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)));r.total=DownloadPolicy.total(c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)));r.status=c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));r.reason=c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON));out.add(r);
   }return out;
  }catch(Exception ex){return null;}
 }
 private static boolean pending(Row r){return DownloadPolicy.pending(r.status);}
 private static boolean live(Row r){return DownloadPolicy.ongoing(r.status);}
 private static List<Row> liveRows(List<Row> rows){if(rows==null)return null;List<Row> out=new ArrayList<>();for(Row r:rows)if(live(r))out.add(r);return out;}
 private void clearProgress(){bytes=total=-1;dmStatus=dmReason=-1;}
 private void observe(){
  try{
   List<Row> all=rows();List<Row> live=liveRows(all);synchronized(this){
    if(cancelling||deleting||checkingReady||ready)return;
    boolean current=!downloadSettled;
    if(live!=null&&!live.isEmpty()&&!active){active=true;progressId=progressBytes=-1;started=lastProgress=SystemClock.elapsedRealtime();}
    if(!current&&active&&live!=null&&live.isEmpty()){
     checkingReady=true;clearProgress();state="checking";message="Проверка установки модели";lane.execute(()->refresh(null));return;
    }
    if(!active)return;
    Row r=null;boolean installing=false;
    if(live!=null&&live.size()==1)r=live.get(0);
    else if(current&&live!=null&&live.isEmpty()&&all!=null){for(Row v:all)if(DownloadPolicy.installing(v.status,true,rowsBefore.contains(v.id))){if(r!=null){r=null;break;}r=v;}installing=r!=null;}
    if(r==null)clearProgress();
    else{if(r.id!=progressId){progressId=r.id;progressBytes=-1;}if(r.bytes>=0&&r.bytes>progressBytes){progressBytes=r.bytes;lastProgress=SystemClock.elapsedRealtime();}bytes=r.bytes;total=r.total;dmStatus=r.status;dmReason=r.reason;}
    if(installing){state="checking";message="Файл получен, SDK устанавливает модель";}
    else if(r!=null&&r.status==DownloadManager.STATUS_PAUSED){state="paused";message="Загрузка приостановлена Android (код "+r.reason+")";}
    else{state="downloading";message=r!=null&&r.status==DownloadManager.STATUS_PENDING?"Ожидание загрузки Android":"Загрузка русской модели";}
    if(DownloadPolicy.stalled(SystemClock.elapsedRealtime()-Math.max(lastProgress,started))){state="stalled";message="Нет подтверждённого прогресса 20 с; проверьте сеть/Wi-Fi. Повтор не запущен.";}
   }
  }catch(Exception ignored){}
 }
 private boolean actualReady()throws Exception{return Tasks.await(models.getDownloadedModels(TranslateRemoteModel.class),4,TimeUnit.SECONDS).stream().anyMatch(m->"ru".equals(m.getLanguage()));}
 /** Called on serial lane after a model operation has actually settled. */
 private void refresh(String terminalError){
  try{boolean r=actualReady();synchronized(this){ready=r;readyKnown=true;checkingReady=false;active=false;clearProgress();state=r?"ready":terminalError==null?"idle":"error";message=r?(terminalError==null?"Модель установлена":terminalError+" · модель установлена"):terminalError==null?"Скачайте русскую модель":terminalError;}}
  catch(Exception e){synchronized(this){ready=false;readyKnown=false;checkingReady=false;active=false;clearProgress();state="error";message="Не удалось проверить модель";}}
 }
 synchronized Bundle status(){Bundle b=new Bundle();b.putBoolean("ok",true);b.putInt("protocol",1);b.putBoolean("ready_ru",ready);b.putBoolean("ready_en",true);b.putString("version",VERSION);
 b.putString("state",state);b.putLong("bytes",bytes);b.putLong("total",total);b.putInt("dm_status",dmStatus);b.putInt("dm_reason",dmReason);b.putString("message",message);b.putBoolean("wifi_only",wifi);return b;}
 static Bundle error(String s){Bundle b=new Bundle();b.putBoolean("ok",false);b.putBoolean("accepted",false);b.putString("error",s);return b;}
 static Bundle accepted(){Bundle b=new Bundle();b.putBoolean("ok",true);b.putBoolean("accepted",true);return b;}
 synchronized void setWifiOnly(boolean onlyWifi){if(active||checkingReady||deleting||cancelling)return;wifi=onlyWifi;options.edit().putBoolean("wifi_only",onlyWifi).apply();}
 synchronized Bundle download(boolean onlyWifi){
  if(active||checkingReady||deleting||cancelling||translating.get())return error("busy");if(ready)return accepted();
  if(!readyKnown){checkingReady=true;state="checking";message="Проверка модели";lane.execute(()->refresh(null));return error("model_check_pending");}
  List<Row> all=rows();List<Row> live=liveRows(all);if(live!=null&&!live.isEmpty())return error("existing_download");
  if(!DownloadPolicy.canStart(readyKnown,ready,active,translating.get(),live==null?0:live.size()))return error("busy");
  Set<Long> before=new HashSet<>();if(all!=null)for(Row r:all)before.add(r.id);rowsBefore=before;
  active=true;wifi=onlyWifi;options.edit().putBoolean("wifi_only",onlyWifi).apply();downloadSettled=false;state="downloading";message="Загрузка русской модели";started=lastProgress=SystemClock.elapsedRealtime();progressId=progressBytes=-1;clearProgress();
  lane.execute(()->{
   try{
    DownloadConditions.Builder c=new DownloadConditions.Builder();if(onlyWifi)c.requireWifi();
    models.download(ru,c.build()).addOnCompleteListener(lane,t->{synchronized(this){downloadSettled=true;if(cancelling){finishCancel();return;}checkingReady=true;state="checking";message="Проверка модели";}refresh(t.isSuccessful()?null:"Скачивание не удалось");});
   }catch(Exception e){synchronized(this){downloadSettled=true;if(cancelling){finishCancel();return;}checkingReady=true;}refresh("Скачивание не удалось");}
  });return accepted();
 }
 synchronized Bundle delete(boolean confirmed){
  if(!confirmed)return error("confirmation_required");if(active||checkingReady||deleting||cancelling||translating.get())return error("busy");if(!ready||!readyKnown)return error("not_ready");
  active=true;deleting=true;state="checking";message="Удаление модели";clearProgress();
  lane.execute(()->{try{for(Translator t:cache.values())t.close();cache.clear();models.deleteDownloadedModel(ru).addOnCompleteListener(lane,t->{synchronized(this){deleting=false;checkingReady=true;}refresh(t.isSuccessful()?null:"Удаление не подтверждено");});}
   catch(Exception e){synchronized(this){deleting=false;checkingReady=true;}refresh("Удаление не подтверждено");}});return accepted();
 }
 synchronized Bundle cancel(){
  if(!readyKnown||ready||checkingReady||deleting||cancelling||translating.get())return error("cancel_not_safe");
  List<Row> list=liveRows(rows());if(list==null||list.size()!=1||!DownloadPolicy.canCancel(readyKnown,ready,checkingReady||deleting||cancelling,translating.get(),list.size(),list.get(0).status,list.get(0).bytes))return error("cancel_not_safe");
  final long id=list.get(0).id;active=true;cancelling=true;resetSettled=false;resetOk=false;state="cancelling";message="Проверка безопасной отмены";
  lane.execute(()->{
   try{
    if(actualReady())throw new IllegalStateException();
    List<Row> latest=liveRows(rows());if(latest==null||latest.size()!=1||latest.get(0).id!=id||!pending(latest.get(0))||latest.get(0).bytes!=0)throw new IllegalStateException();
    if(dm.remove(id)!=1)throw new IllegalStateException();
    List<Row> after=liveRows(rows());if(after==null||!after.isEmpty()||actualReady())throw new IllegalStateException();
    models.deleteDownloadedModel(ru).addOnCompleteListener(lane,t->{synchronized(this){resetOk=t.isSuccessful();resetSettled=true;finishCancel();}});
   }catch(Exception e){synchronized(this){cancelling=false;active=!downloadSettled;state="error";message="Отмена не подтверждена; повтор не будет запущен";} }
  });
  timer.schedule(()->{synchronized(this){if(cancelling)message="Ожидается подтверждение отмены SDK; повтор пока заблокирован";}},20,TimeUnit.SECONDS);
  return accepted();
 }
 private void finishCancel(){
  if(!cancelling||!resetSettled||!downloadSettled)return;
  cancelling=false;checkingReady=true;clearProgress();state="checking";message="Проверка после отмены";lane.execute(()->refresh(resetOk?null:"Сброс SDK не подтверждён"));
 }
 private static boolean language(String s){return "ru".equals(s)||"en".equals(s);}
 Bundle translate(String text,String source,String target){
  if(text==null||text.length()>16000||text.trim().isEmpty()||!language(source)||!language(target)||source.equals(target))return error("invalid_input");
  synchronized(this){if(active||checkingReady||deleting||cancelling||!translating.compareAndSet(false,true))return error("busy");if(!ready){translating.set(false);return error("not_ready");}}
  Future<Bundle> job=lane.submit(()->{
   boolean taskStarted=false;
   try{if(active||!actualReady()){ready=false;return error("not_ready");}
    String k=source+":"+target;Translator client=cache.get(k);boolean cold=client==null;if(client==null){client=Translation.getClient(new TranslatorOptions.Builder().setSourceLanguage(source).setTargetLanguage(target).build());cache.put(k,client);}
    long start=SystemClock.elapsedRealtime();Task<String> work=client.translate(text);taskStarted=true;work.addOnCompleteListener(Runnable::run,t->translating.set(false));
    String translated=Tasks.await(work,15,TimeUnit.SECONDS);Bundle b=new Bundle();b.putBoolean("ok",true);b.putString("text",translated);b.putLong("inference_ms",SystemClock.elapsedRealtime()-start);b.putBoolean("cold",cold);return b;
   }catch(TimeoutException e){return error("timeout");}catch(Exception e){return error("translation_failed");}finally{if(!taskStarted)translating.set(false);}
  });
  try{return job.get(20,TimeUnit.SECONDS);}catch(Exception e){return error("timeout");}
 }
}