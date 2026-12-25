package ru.nanospora.evabag;
import java.io.IOException;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.os.IBinder;
import java.util.concurrent.CancellationException;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;

public final class ModelDownloadService extends Service {
 static final String START="ru.nanospora.evabag.START", CANCEL="ru.nanospora.evabag.CANCEL", MODEL="model";
 private static final String CHANNEL="model_downloads";
 private static final int NOTIFICATION=4201;
 private final ExecutorService worker=Executors.newSingleThreadExecutor();
 static final String INCLUDE_BASE="include_rnnt_base";
 static final class Task {
  final ModelCatalog.Pack pack; final AtomicBoolean cancelled=new AtomicBoolean();
  volatile int percent; volatile boolean finished; volatile String error;
  Task(ModelCatalog.Pack p){pack=p;}
 }
 static volatile Task task;
 @Override public void onCreate(){
  super.onCreate();
  var manager=getSystemService(NotificationManager.class);
  if(manager!=null){
   var ch=new NotificationChannel(CHANNEL,"Загрузка моделей",NotificationManager.IMPORTANCE_LOW);
   ch.setDescription("Прогресс скачивания офлайн-моделей Мешочка Евы");manager.createNotificationChannel(ch);
  }
 }
 @Override public int onStartCommand(Intent intent,int flags,int startId){
  if(intent==null){stopSelf();return START_NOT_STICKY;}
  Task current=task;
  if(CANCEL.equals(intent.getAction())){
   if(current!=null&&!current.finished)current.cancelled.set(true);else stopSelf();
   return START_NOT_STICKY;
  }
  ModelCatalog.Pack pack=ModelCatalog.find(intent.getStringExtra(MODEL));
  if(!START.equals(intent.getAction())||pack==null){if(current==null||current.finished)stopSelf();return START_NOT_STICKY;}
  if(current!=null&&!current.finished)return START_NOT_STICKY;
  Task next=new Task(pack);task=next;
  startForeground(NOTIFICATION,notification(next),ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC);
  worker.execute(()->{
   try{
    var store=new PackStore(getNoBackupFilesDir());
    var base=ModelCatalog.find(ModelCatalog.RNNT_ID);
    boolean includeBase=pack.itAddon()&&intent.getBooleanExtra(INCLUDE_BASE,false);
    java.util.function.IntConsumer report=v->{
     next.percent=v;
     if(v==0||v==91||v==100||v%2==0){
      var manager=getSystemService(NotificationManager.class);
      if(manager!=null)manager.notify(NOTIFICATION,notification(next));
     }
    };
    if(pack.itAddon()){
     if(includeBase){
      store.download(base,next.cancelled::get,v->report.accept(v*97/100));
     }else if(!store.verified(base,next.cancelled::get)){
      throw new IOException("Нужна проверенная база RNNT: скачайте или восстановите её отдельно");
     }
    }
    store.download(pack,next.cancelled::get,includeBase?v->report.accept(97+v*3/100):report);

   } catch(CancellationException e){next.error="Загрузка отменена";}
   catch(Exception e){next.error=(e.getMessage()==null)?"Не удалось скачать модель":e.getMessage();}
   new android.os.Handler(getMainLooper()).post(()->{
    next.finished=true;
    stopForeground(STOP_FOREGROUND_REMOVE);
    stopSelf();
   });
  });
  return START_NOT_STICKY;
 }
 private Notification notification(Task value){
  var open=PendingIntent.getActivity(this,1,new Intent(this,BagActivity.class)
    .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  var cancel=PendingIntent.getService(this,2,new Intent(this,ModelDownloadService.class).setAction(CANCEL),
    PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
  return new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.stat_sys_download)
    .setContentTitle(value.pack.label()).setContentText(value.percent>=91&&value.pack.speechArchive()?"Проверяю и распаковываю…":"Скачиваю модель · "+value.percent+"%")
    .setProgress(100,value.percent,false).setContentIntent(open).setOnlyAlertOnce(true)
    .setCategory(Notification.CATEGORY_PROGRESS).setOngoing(true)
    .addAction(new Notification.Action.Builder(null,"Отменить",cancel).build()).build();
 }
 @Override public IBinder onBind(Intent ignored){return null;}
 @Override public void onDestroy(){
  Task c=task;if(c!=null&&!c.finished)c.cancelled.set(true);
  worker.shutdown();super.onDestroy();
 }
}
