package ru.nanospora.evabag;

import android.app.Activity;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.widget.*;

/** Separate explicit user-consent surface. Does not fetch models or trust request package extras. */
public final class ExternalModelRequestActivity extends Activity {
 private ExternalGrantPolicy.Identity caller;
 private ModelCatalog.Pack model;
 private TextView status;
 private Button allow,always;
 private boolean verifying;
 private int text,muted,accent,surface,background;
 private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private TextView label(String value,int size,int color){
  var v=new TextView(this);v.setText(value);v.setTextColor(color);v.setTextSize(size);v.setPadding(dp(8),dp(8),dp(8),dp(8));return v;
 }
 private GradientDrawable bg(int color,int radius){var d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 private Button action(String name,boolean confirm,Runnable onClick){
  var b=new Button(this,null,android.R.attr.borderlessButtonStyle);b.setAllCaps(false);b.setText(name);b.setTextColor(confirm?0xffffffff:text);
  b.setBackground(bg(confirm?0xff63419a:surface,15));b.setMinHeight(dp(52));
  b.setFilterTouchesWhenObscured(true);b.setOnClickListener(v->onClick.run());return b;
 }
 @Override public void onCreate(Bundle state){
  super.onCreate(state);setResult(RESULT_CANCELED);
  if(!ExternalModelBroker.REQUEST.equals(getIntent().getAction())||(caller=ExternalModelBroker.identity(this,getCallingPackage()))==null){
   finish();return;
  }
  String id=getIntent().getStringExtra("model_id");
  model=ModelCatalog.find(id);
  var open=OpenModelPolicy.lookup(model);
  boolean night=(getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
  text=night?0xfff0eafb:0xff23182e;muted=night?0xffc4b9d6:0xff5b506b;accent=night?0xffd2b2ff:0xff63419a;
  surface=night?0xff342843:0xfffaf5ff;background=night?0xff2a2042:0xffeee3fa;
  var scroll=new ScrollView(this);scroll.setBackgroundColor(background);
  var box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(18),dp(22),dp(18),dp(22));scroll.addView(box);setContentView(scroll);
  var title=label("Доступ к модели Мешочка Евы",21,text);title.setTypeface(null,Typeface.BOLD);box.addView(title);
  box.addView(label("Приложение: "+caller.packageName(),16,text));
  box.addView(label("Подпись SHA-256: "+caller.signingSha256(),12,muted));
  boolean available=open!=null&&new PackStore(getNoBackupFilesDir()).ready(model);
  box.addView(label(open==null?"Эта модель недоступна для сторонних приложений.":model.label()+"\nЛицензия: "+open.license()+"\n"+open.source(),16,accent));
  if(open!=null)box.addView(label("Файлы: "+model.parts().stream().map(ModelCatalog.Part::name).collect(java.util.stream.Collectors.joining(", ")),14,muted));
  box.addView(label("Разрешение только на чтение всех перечисленных частей выбранной модели, на 10 минут или бессрочно (новый запрос выдаёт новый временный токен), без доступа к другим моделям. Можно отозвать в Мешочке. Уже открытый файл и скопированные данные отозвать нельзя.",14,muted));
  status=label(available?"Готова к проверке перед выдачей доступа.":"Нет установленного разрешённого файла.",14,muted);box.addView(status);
  allow=action("Разрешить на 10 минут",true,()->approve(false,null));allow.setEnabled(available);box.addView(allow,new LinearLayout.LayoutParams(-1,dp(56)));
  always=action("Разрешить бессрочно",false,()->approve(true,null));always.setEnabled(available);box.addView(always,new LinearLayout.LayoutParams(-1,dp(56)));
  var cancel=action("Отказать",false,this::finish);box.addView(cancel,new LinearLayout.LayoutParams(-1,dp(52)));
  if(available){
   var saved=ExternalModelBroker.consent(this,caller,model.id(),ModelGenerations.key(model));
   if(saved!=null)approve(false,saved);
  }
 }
 private void approve(boolean remember,PersistentConsent saved){
  if(verifying||!allow.isEnabled()||model==null)return;
  verifying=true;allow.setEnabled(false);always.setEnabled(false);status.setText("Проверяю локальный SHA-256…");
  var app=getApplicationContext();var required=caller;
  new Thread(()->{
   boolean verified=false;try{verified=new PackStore(app.getNoBackupFilesDir()).verified(model,()->isFinishing()||isDestroyed());}catch(Exception ignored){}
   final boolean ready=verified;
   runOnUiThread(()->{
    if(isFinishing()||isDestroyed())return;
    if(!ready||!required.equals(ExternalModelBroker.identity(this,getCallingPackage()))||OpenModelPolicy.lookup(model)==null){status.setText("Не удалось проверить модель или приложение.");return;}
    String notice="";
    if("MIT".equals(OpenModelPolicy.lookup(model).license())){
     try(var in=getAssets().open("model-licenses/"+model.id()+".txt")){
      var out=new java.io.ByteArrayOutputStream();
      byte[] buf=new byte[1024];
      for(int n;(n=in.read(buf))!=-1;){if(out.size()+n>8192)throw new java.io.IOException("License too large");out.write(buf,0,n);}
      notice=new String(out.toByteArray(),java.nio.charset.StandardCharsets.UTF_8);
      if(notice.isBlank()){status.setText("Лицензия модели недоступна.");return;}
     }catch(java.io.IOException e){status.setText("Лицензия модели недоступна.");return;}
    }
    var names=new java.util.ArrayList<String>();var hashes=new java.util.ArrayList<String>();long[] sizes=new long[model.parts().size()];
    int index=0;for(var part:model.parts()){names.add(part.name());hashes.add(part.sha());sizes[index++]=part.length();}
    ExternalGrantPolicy.Grant g;
    synchronized(ExternalModelBroker.POLICY){
     if(saved!=null&&!saved.equals(ExternalModelBroker.consent(this,required,model.id(),ModelGenerations.key(model)))){
      status.setText("Бессрочное разрешение отозвано. Повторите запрос.");return;
     }
     if(remember&&!ExternalModelBroker.remember(this,required,model.id(),ModelGenerations.key(model))){
      status.setText("Не удалось сохранить разрешение.");return;
     }
     g=ExternalModelBroker.POLICY.issue(required,model.id(),ModelGenerations.key(model),names);
    }
    if(g==null){status.setText("Не удалось создать разрешение.");return;}
    var uri=ExternalModelBroker.uri(g,names.get(0));
    var clip=ClipData.newRawUri("model parts",uri);
    for(int i=1;i<names.size();i++)clip.addItem(new ClipData.Item(ExternalModelBroker.uri(g,names.get(i))));
    var data=new Intent();data.setData(uri);data.setClipData(clip);
    data.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
    data.putExtra("license",OpenModelPolicy.lookup(model).license());data.putExtra("license_source",OpenModelPolicy.lookup(model).source());data.putExtra("model_id",model.id());data.putExtra("generation",g.generation());data.putExtra("sha256",hashes.get(0));data.putExtra("size",sizes[0]);data.putExtra("ttl_seconds",600);
    data.putExtra("license_notice",notice);data.putStringArrayListExtra("part_names",names);data.putStringArrayListExtra("part_sha256",hashes);data.putExtra("part_sizes",sizes);
    try{setResult(RESULT_OK,data);finish();}catch(RuntimeException denied){ExternalModelBroker.revoke(this,g.token());status.setText("Android не выдал разрешение.");}
   });
  },"evabag-consent-verify").start();
 }
}
