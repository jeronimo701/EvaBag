package ru.nanospora.evabag;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.content.res.Configuration;
import android.graphics.Typeface;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup.LayoutParams;
import android.widget.*;
import java.util.LinkedHashMap;
import java.util.Locale;

public final class BagActivity extends Activity {
 private ModelCatalog.Pack queued;
 private boolean queuedIncludeBase,rnntAddonExpanded;
 private static boolean recommended(ModelCatalog.Pack p){return p.id().equals("gigaam-v4-ru-en")||p.id().equals("qwen-2b")||p.rnntBase();}
 private final Handler handler=new Handler(Looper.getMainLooper());
 private final Runnable ticker=new Runnable(){public void run(){paint();handler.postDelayed(this,300);}};
 private final LinkedHashMap<ModelCatalog.Pack,Row> rows=new LinkedHashMap<>();
 private record Row(LinearLayout box,TextView installed,TextView status,ProgressBar progress,Button button) {}
 private PackStore store;
 private final LinkedHashMap<AppCatalog.App,AppRow> appRows=new LinkedHashMap<>();
 private record AppRow(TextView installed,TextView update,TextView note,Button action,Button check,Button releasePage){}
 private AppDownloads downloads;
 private static final int ENABLE_INSTALLS=2237,INSTALL_APK=2238;
 private String pendingInstallRepo;
 private boolean installerOpen,resumed;
 private boolean screenActive,otherModelsExpanded;
 private static final String[] CATALOGS={"Основной каталог","Другие проекты","Добавлено вручную"};
 private static final java.util.concurrent.ExecutorService MODEL_CHECK=java.util.concurrent.Executors.newSingleThreadExecutor();
 private static final java.util.concurrent.ExecutorService CUSTOM_WORK=java.util.concurrent.Executors.newSingleThreadExecutor();
 private int catalogPage;
 private Button catalogToggle;
 private PopupWindow catalogPopup;
 private LinearLayout coreAppsContent,otherProjectsContent,customContent;
 private CustomAppStore customStore;
 private final LinkedHashMap<String,AppCatalog.App> customItems=new LinkedHashMap<>();
 private final LinkedHashMap<String,View> publicLinkCards=new LinkedHashMap<>();
 private final java.util.HashSet<String> checkingCustom=new java.util.HashSet<>();
 private final java.util.HashMap<String,String> customMessages=new java.util.HashMap<>();
 private final Runnable appTicker=new Runnable(){public void run(){
  if(!screenActive||!showingApps)return;
  for(var item:appRows.keySet())if(downloads.downloading(item))downloads.poll(item);
  paintApps();
  handler.postDelayed(this,1800);
 }};
 private ScrollView modelScreen,appScreen;
 private BagDeck deck;
 private TextView pageTitle,translatorStatus;
 private String translatorStatusLast;
 private boolean showingApps;
 private int text,muted,card,accent,readyCard,readyBadge,readyText,updateBadge,updateText,neutralBadge,neutralText,errorBadge,errorText;
 private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
 private TextView label(String value,int size,int color,int weight){
  TextView v=new TextView(this);v.setText(value);v.setTextSize(size);v.setTextColor(color);
  v.setTypeface(Typeface.create("sans-serif",weight));return v;
 }
 private android.graphics.drawable.GradientDrawable background(int color,int radius){
  var d=new android.graphics.drawable.GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;
 }
 @Override protected void onCreate(Bundle state){
  super.onCreate(state);
  store=new PackStore(getNoBackupFilesDir());
  downloads=new AppDownloads(this,this::paintApps);
  customStore=new CustomAppStore(this);
  if(state!=null){
   pendingInstallRepo=state.getString("pending_install_repo");
   installerOpen=state.getBoolean("installer_open");
   queued=ModelCatalog.find(state.getString("queued"));
   queuedIncludeBase=state.getBoolean("queued_include_base");
   rnntAddonExpanded=state.getBoolean("rnnt_addon_expanded");
   catalogPage=Math.max(0,Math.min(CATALOGS.length-1,state.getInt("catalog_page",0)));
   otherModelsExpanded=state.getBoolean("other_models_expanded");
  }
  boolean night=(getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
  text=night?0xfff0eafb:0xff23182e;muted=night?0xffc4b9d6:0xff5b506b;card=night?0xed342843:0xebfaf5ff;accent=night?0xffd2b2ff:0xff63419a;
  readyCard=night?0xff20362f:0xffe7f4ec;
  readyBadge=night?0xff345b48:0xffc5ead4;
  readyText=night?0xffe2ffeb:0xff17442f;
  updateBadge=night?0xff574317:0xffffe59b;
  updateText=night?0xffffe387:0xff4b3300;
  neutralBadge=night?0xff34343c:0xffe3e4e8;
  neutralText=night?0xffdadbe4:0xff45464d;
  errorBadge=night?0xff632c37:0xfffce0e3;
  errorText=night?0xffffe0e4:0xff7a1729;
  getWindow().setStatusBarColor(night?0xff2a2042:0xffeee3fa);
  getWindow().setNavigationBarColor(night?0xff17162b:0xffecebfb);
  LinearLayout header=new LinearLayout(this);header.setOrientation(LinearLayout.HORIZONTAL);
  header.setGravity(android.view.Gravity.CENTER_VERTICAL);
  header.setPadding(dp(17),0,dp(15),0);
  var mark=new ImageView(this);mark.setImageResource(R.drawable.evabag_mark);
  header.addView(mark,new LinearLayout.LayoutParams(dp(34),dp(34)));
  var brandTitle=label("Мешочек Евы",20,text,Typeface.BOLD);
  brandTitle.setPadding(dp(9),0,dp(7),0);
  header.addView(brandTitle,new LinearLayout.LayoutParams(0,LayoutParams.WRAP_CONTENT,1));
  pageTitle=label("",13,accent,Typeface.BOLD);header.addView(pageTitle);
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);modelScreen=scroll;
  LinearLayout col=new LinearLayout(this);col.setOrientation(LinearLayout.VERTICAL);col.setPadding(dp(18),0,dp(18),dp(28));
  scroll.addView(col,new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT));
  if(ru.nanospora.evabag.translation.TranslationActivity.isSupported(this))addTranslatorCard(col,night);
  var tip=label("Общие офлайн-модели для приложений Евы. Выбери, что скачать; ничего не качается само.",15,muted,Typeface.NORMAL);
  tip.setPadding(0,dp(6),0,dp(12));col.addView(tip);
  addModelUpdates(col);



  var otherModelsContent=new LinearLayout(this);
  otherModelsContent.setOrientation(LinearLayout.VERTICAL);
  for(int group=0;group<4;group++){
   if(group==1){
    var toggle=accordionButton();
    toggle.setOnClickListener(v->{
     otherModelsExpanded=!otherModelsExpanded;
     paintAccordion(toggle,otherModelsContent,"Другие модели",otherModelsExpanded);
    });
    col.addView(toggle,new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,dp(54)));
    col.addView(otherModelsContent,new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT));
    paintAccordion(toggle,otherModelsContent,"Другие модели",otherModelsExpanded);
   }
   var section=group==0?col:otherModelsContent;
   var title=label(group==0?"Рекомендуем":group==1?"Модели речи":group==2?"Модели текста":"Модели поиска",19,accent,Typeface.BOLD);
   title.setPadding(0,dp(11),0,dp(8));section.addView(title);
   for(var p:ModelCatalog.all)if(!p.itAddon()&&(group==0?recommended(p):!recommended(p)&&(group==3?p.embeddings():!p.embeddings()&&p.speech()==(group==1))))addPackCard(section,p);
  }
  addDeveloperApi(col);
  appScreen=buildAppScreen();
  deck=new BagDeck(this,header,modelScreen,appScreen,night,()->showApps(!showingApps));
  setContentView(deck);
  deck.post(()->{
   var insets=deck.getWindowInsetsController();
   if(insets!=null){
    int bars=android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS|
       android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
    insets.setSystemBarsAppearance(night?0:bars,bars);
   }
  });
  showApps(state!=null&&state.getBoolean("showing_apps"));
  if(state!=null){
   final int modelY=state.getInt("models_scroll");
   final int appY=state.getInt("apps_scroll");
   restoreScroll(modelScreen,modelY);
   restoreScroll(appScreen,appY);
  }
  paint();
 }
 private static void restoreScroll(ScrollView screen,int position){
  if(position<=0)return;
  screen.addOnLayoutChangeListener(new View.OnLayoutChangeListener(){
   @Override public void onLayoutChange(View view,int l,int t,int r,int b,int oldL,int oldT,int oldR,int oldB){
    if(screen.getVisibility()!=View.VISIBLE||r<=l||b<=t)return;
    screen.removeOnLayoutChangeListener(this);
    screen.scrollTo(0,position);
   }
  });
 }
 private void showApps(boolean apps){
  showingApps=apps;
  deck.expose(apps);
  pageTitle.setText(apps?"Приложения":"Модели");
  handler.removeCallbacks(appTicker);
  if(apps&&screenActive)refreshApps();
 }
 private void refreshApps(){
  for(var item:appRows.keySet()){
   if(downloads.downloading(item))downloads.poll(item);
   else if(visibleApp(item)&&(customItems.containsValue(item)||downloads.installed(item)!=null))downloads.refresh(item);
  }
  paintApps();handler.removeCallbacks(appTicker);handler.postDelayed(appTicker,1800);
 }
 private ScrollView buildAppScreen(){
  ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);
  LinearLayout col=new LinearLayout(this);col.setOrientation(LinearLayout.VERTICAL);
  col.setPadding(dp(18),0,dp(18),dp(28));
  scroll.addView(col,new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT));
  var tip=label("Тап по приложению скачивает стабильный APK с GitHub. После проверки откроется установщик Android. Установку подтверждаешь сам.",15,muted,Typeface.NORMAL);
  tip.setPadding(0,dp(6),0,dp(12));col.addView(tip);
  catalogToggle=accordionButton();
  catalogToggle.setBackground(background(card,14));
  catalogToggle.setPadding(dp(14),0,dp(12),0);
  catalogToggle.setOnClickListener(v->showCatalogMenu());
  col.addView(catalogToggle,new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,dp(54)));
  coreAppsContent=new LinearLayout(this);coreAppsContent.setOrientation(LinearLayout.VERTICAL);
  col.addView(coreAppsContent,new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT));
  var core=AppCatalog.GROUPS.get(0);addApps(coreAppsContent,core.title(),core.apps());
  otherProjectsContent=new LinearLayout(this);otherProjectsContent.setOrientation(LinearLayout.VERTICAL);
  col.addView(otherProjectsContent,new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT));
  for(var group:AppCatalog.GROUPS.subList(1,AppCatalog.GROUPS.size()))
   addApps(otherProjectsContent,group.title(),group.apps());
  customContent=new LinearLayout(this);customContent.setOrientation(LinearLayout.VERTICAL);customContent.setPadding(0,dp(10),0,0);
  col.addView(customContent,new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT));
  paintCustomList();paintCatalog();
  return scroll;
 }
 private void addDeveloperApi(LinearLayout parent){
  var content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);
  var prefs=getSharedPreferences("developer_api_ui",MODE_PRIVATE);
  var toggle=accordionButton();
  toggle.setOnClickListener(v->{
   boolean expanded=content.getVisibility()!=View.VISIBLE;
   prefs.edit().putBoolean("expanded",expanded).apply();
   paintAccordion(toggle,content,"API для разработчиков",expanded);
  });
  parent.addView(toggle,new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,dp(54)));
  parent.addView(content,new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT));
  paintAccordion(toggle,content,"API для разработчиков",prefs.getBoolean("expanded",false));
  var box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(12),dp(8),dp(12),dp(12));box.setBackground(background(card,14));content.addView(box);
  box.addView(label("Стороннее приложение может получить уже скачанные открытые модели. Мешочек выдаёт файлы, а не запускает нейросеть.",15,text,Typeface.NORMAL));
  box.addView(label("1. Запустить Intent ru.nanospora.evabag.REQUEST_OPEN_MODEL_V1 для результата с package ru.nanospora.evabag и extra model_id.\n2. Пользователь разрешает доступ.\n3. RESULT_OK возвращает URI (ClipData со всеми частями), поколение, имена, размеры и SHA-256. Открывать через ContentResolver в режиме r.",14,muted,Typeface.NORMAL));
  box.addView(label("Модели для сторонних приложений",15,accent,Typeface.BOLD));
  for(var open:OpenModelPolicy.all())box.addView(label(open.id()+" · "+open.license(),14,text,Typeface.NORMAL));
  box.addView(label("Разрешение на одну модель, только чтение: на 10 минут или бессрочно. Для бессрочного доступа каждый запрос создаёт новый временный токен. Отзыв блокирует будущие открытия, но не уже открытые файлы и копии.",14,muted,Typeface.NORMAL));
  String example=String.join("\n","Intent request = new Intent(\"ru.nanospora.evabag.REQUEST_OPEN_MODEL_V1\");","request.setPackage(\"ru.nanospora.evabag\");","request.putExtra(\"model_id\", \"gigaam-v4-ru-en\");","startActivityForResult(request, 10);","","// RESULT_OK: data.getClipData() → URI каждой части.","// getContentResolver().openFileDescriptor(uri, \"r\");");
  var codeView=label(example,12,text,Typeface.NORMAL);codeView.setTypeface(Typeface.MONOSPACE);codeView.setTextIsSelectable(true);codeView.setBackground(background(accentOverlay(11),10));box.addView(codeView);
  box.addView(customButton("Скопировать пример",()->{
   var clipboard=getSystemService(android.content.ClipboardManager.class);
   if(clipboard!=null){clipboard.setPrimaryClip(android.content.ClipData.newPlainText("EvaBag API example",example));}
  }));
  box.addView(customButton("Полное описание API",this::showApiDocumentation));
  box.addView(customButton("Доступ сторонних приложений",this::showExternalGrants));
 }
 private void showApiDocumentation(){
  String docs;
  try(var in=getAssets().open("external-model-api.md");var out=new java.io.ByteArrayOutputStream()){
   byte[] buf=new byte[2048];for(int n;(n=in.read(buf))!=-1;){if(out.size()+n>32*1024)throw new java.io.IOException("Too large");out.write(buf,0,n);}
   docs=new String(out.toByteArray(),java.nio.charset.StandardCharsets.UTF_8);
  }catch(java.io.IOException failure){Toast.makeText(this,"Описание недоступно",Toast.LENGTH_SHORT).show();return;}
  var panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(16),dp(16),dp(16),dp(16));panel.setBackground(popupSurface());
  var dialog=new android.app.Dialog(this);panel.addView(label("Полное описание API",19,text,Typeface.BOLD));
  var scroll=new ScrollView(this);var body=label(docs,13,text,Typeface.NORMAL);body.setTextIsSelectable(true);scroll.addView(body);
  panel.addView(scroll,new LinearLayout.LayoutParams(-1,Math.min(dp(480),getResources().getDisplayMetrics().heightPixels/2)));
  panel.addView(customButton("Закрыть",dialog::dismiss));dialog.setContentView(panel);dialog.show();
  var window=dialog.getWindow();if(window!=null){window.setBackgroundDrawableResource(android.R.color.transparent);window.setLayout(Math.min(getResources().getDisplayMetrics().widthPixels-dp(32),dp(500)),-2);}
 }

 private void showExternalGrants(){
  var panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);
  var dialog=new android.app.Dialog(this);dialog.setContentView(panel);
  panel.setPadding(dp(16),dp(16),dp(16),dp(16));panel.setBackground(background(card,18));
  panel.addView(label("Доступ сторонних приложений",19,text,Typeface.BOLD));
  panel.addView(label("Только открытые модели. Бессрочное согласие действует для данной установки приложения и точной версии модели. Отзыв блокирует будущие открытия файла, но не уже открытый файл и не копии.",13,muted,Typeface.NORMAL));
  var list=new LinearLayout(this);list.setOrientation(LinearLayout.VERTICAL);
  var scroll=new ScrollView(this);scroll.addView(list);
  panel.addView(scroll,new LinearLayout.LayoutParams(-1,dp(280)));
  Runnable refresh=()->{
   list.removeAllViews();var grants=ExternalModelBroker.POLICY.list();
   var consents=ExternalModelBroker.consents(this);
   for(var consent:consents){
    var box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(0,dp(6),0,dp(5));
    box.addView(label(consent.identity().packageName(),14,text,Typeface.BOLD));
    var live=ExternalModelBroker.identity(this,consent.identity().packageName());
    boolean current=consent.identity().equals(live);
    box.addView(label(consent.model()+" · Бессрочно"+(current?"":" · установка не подтверждена"),13,muted,Typeface.NORMAL));
    box.addView(label("SHA-256: "+consent.identity().signingSha256(),12,muted,Typeface.NORMAL));
    box.addView(customButton("Отозвать бессрочное согласие",()->{
     boolean ok=ExternalModelBroker.revokeConsent(this,consent);dialog.dismiss();showExternalGrants();
     if(!ok)Toast.makeText(this,"Не удалось сохранить отзыв. Повторите.",Toast.LENGTH_LONG).show();
    }));
    list.addView(box);
   }
   if(grants.isEmpty()&&consents.isEmpty())list.addView(label("Нет активных разрешений.",14,muted,Typeface.NORMAL));
   for(var grant:grants){
    var box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(0,dp(6),0,dp(5));
    box.addView(label(grant.identity().packageName(),14,text,Typeface.BOLD));
    box.addView(label(grant.model()+" · Временный токен · "+Math.max(0,(grant.expires()-android.os.SystemClock.elapsedRealtime())/1000)+" сек.",13,muted,Typeface.NORMAL));
    box.addView(customButton("Отозвать",()->{ExternalModelBroker.revoke(this,grant.token());dialog.dismiss();showExternalGrants();}));
    list.addView(box);
   }
  };
  refresh.run();
  panel.addView(customButton("Закрыть",dialog::dismiss));
  dialog.show();var window=dialog.getWindow();
  if(window!=null){window.setBackgroundDrawableResource(android.R.color.transparent);window.setLayout(Math.min(getResources().getDisplayMetrics().widthPixels-dp(32),dp(450)),-2);}
 }
 private void addModelUpdates(LinearLayout parent){
  var prefs=getSharedPreferences("model_checks_v2",MODE_PRIVATE);
  var section=new LinearLayout(this);section.setOrientation(LinearLayout.VERTICAL);
  var toggle=accordionButton();
  toggle.setOnClickListener(v->{
   boolean expanded=section.getVisibility()!=View.VISIBLE;
   prefs.edit().putBoolean("expanded",expanded).apply();
   paintAccordion(toggle,section,"Обновления моделей",expanded);
  });
  parent.addView(toggle,new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,dp(54)));
  parent.addView(section,new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT));
  paintAccordion(toggle,section,"Обновления моделей",prefs.getBoolean("expanded",false));
  var hint=label("Проверяются только установленные модели. Новые файлы не скачиваются.",13,muted,Typeface.NORMAL);
  section.addView(hint);
  var check=customButton("Проверить версии моделей",()->{});
  section.addView(check);
  var progress=label("Проверка ещё не запускалась",13,muted,Typeface.NORMAL);
  section.addView(progress);
  var uiRows=new LinkedHashMap<String,TextView>();
  String heading="";
  for(var row:ModelUpdateRows.all()){
   if(!heading.equals(row.group())){
    heading=row.group();
    var group=label(heading,15,accent,Typeface.BOLD);group.setPadding(0,dp(8),0,dp(4));section.addView(group);
   }
   var name=label(row.name(),14,text,Typeface.BOLD);name.setPadding(0,dp(6),0,0);section.addView(name);
   var status=label(ModelUpdateRows.localState(row.pack(),store),13,neutralText,Typeface.NORMAL);status.setPadding(0,0,0,dp(6));section.addView(status);
   uiRows.put(row.pack().id(),status);
  }
  check.setOnClickListener(v->{
   if(!check.isEnabled())return;
   check.setEnabled(false);
   var installed=ModelUpdateRows.installed(store::ready);
   for(var row:ModelUpdateRows.all()){
    uiRows.get(row.pack().id()).setTextColor(neutralText);
    uiRows.get(row.pack().id()).setText(store.ready(row.pack())?"В очереди":ModelUpdateRows.localState(row.pack(),store));
   }
   int total=installed.size();
   progress.setText(total==0?"Нет установленных моделей для проверки":"Проверено: 0 из "+total);
   if(total==0){check.setEnabled(true);return;}
   MODEL_CHECK.execute(()->{
    int count=0;
    for(var row:installed){
     if(isFinishing()||isDestroyed())break;
     var pack=row.pack();var view=uiRows.get(pack.id());
     runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())view.setText("Проверяю локальные файлы…");});
     String status;
     StatusTone tone=StatusTone.NEUTRAL;
     try{
      if(!store.verified(pack,()->isFinishing()||isDestroyed())){
       tone=StatusTone.failure(store.ready(pack));
       status=store.ready(pack)?"Локальные файлы не прошли проверку SHA-256":ModelUpdateRows.localState(pack,store);
      }else if(!store.ready(pack))status=ModelUpdateRows.localState(pack,store);
      else {var checked=ModelUpdateCheck.check(pack);status=ModelUpdateRows.status(checked);tone=StatusTone.modelRelease(checked.state());}
     }catch(Exception failure){status=ModelUpdateRows.failed();tone=StatusTone.ERROR;}
     final String result=status;final StatusTone resultTone=tone;final int done=++count;
     runOnUiThread(()->{
      if(isFinishing()||isDestroyed())return;
      view.setText(store.ready(pack)?result:ModelUpdateRows.localState(pack,store));
      view.setTextColor(statusInk(store.ready(pack)?resultTone:StatusTone.NEUTRAL));
      progress.setText("Проверено: "+done+" из "+total);
      if(done==total)check.setEnabled(true);
     });
    }
   });
  });
  var modelAutoCheck=new android.widget.CheckBox(this);
  modelAutoCheck.setText("Проверять при открытии Мешочка (до раза в сутки)");
  modelAutoCheck.setTextColor(text);
  modelAutoCheck.setButtonTintList(android.content.res.ColorStateList.valueOf(accent));
  modelAutoCheck.setChecked(prefs.getBoolean("on_open",false));
  modelAutoCheck.setOnCheckedChangeListener((button,checked)->prefs.edit().putBoolean("on_open",checked).apply());
  section.addView(modelAutoCheck);
  var wifiDownload=new android.widget.CheckBox(this);
  wifiDownload.setText("Автоскачивание по Wi-Fi");wifiDownload.setEnabled(false);wifiDownload.setTextColor(muted);
  section.addView(wifiDownload);
  section.addView(label("Недоступно: нет проверенных обновлений для текущих движков.",13,muted,Typeface.NORMAL));
  long last=prefs.getLong("last_auto",0),now=System.currentTimeMillis();
  if(modelAutoCheck.isChecked()&&(now<last||now-last>=86_400_000L)){
   check.post(()->{
    if(isFinishing()||isDestroyed()||!modelAutoCheck.isChecked()||!check.isEnabled())return;
    prefs.edit().putLong("last_auto",System.currentTimeMillis()).apply();
    check.performClick();
   });
  }
 }

 private Button accordionButton(){
  var toggle=new Button(this,null,android.R.attr.borderlessButtonStyle);
  toggle.setAllCaps(false);toggle.setTextColor(accent);
  toggle.setGravity(android.view.Gravity.START|android.view.Gravity.CENTER_VERTICAL);
  return toggle;
 }
 private static void paintAccordion(Button toggle,View content,String title,boolean expanded){
  toggle.setText(title+(expanded?"  ▾":"  ▸"));
  toggle.setContentDescription(title+(expanded?", свернуть список":", развернуть список"));
  content.setVisibility(expanded?View.VISIBLE:View.GONE);
 }
 private void showCatalogMenu(){
  if(catalogPopup!=null&&catalogPopup.isShowing()){catalogPopup.dismiss();return;}
  var panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(6),dp(6),dp(6),dp(6));
  var scroll=new ScrollView(this);scroll.setFillViewport(false);scroll.setVerticalScrollBarEnabled(false);
  scroll.addView(panel,new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT));
  scroll.setAccessibilityPaneTitle("Каталоги приложений");
  var popup=new PopupWindow(scroll,catalogToggle.getWidth(),LayoutParams.WRAP_CONTENT,true);
  catalogPopup=popup;
  popup.setBackgroundDrawable(popupSurface());
  popup.setElevation(dp(12));popup.setOutsideTouchable(true);popup.setClippingEnabled(true);
  popup.setInputMethodMode(PopupWindow.INPUT_METHOD_NOT_NEEDED);
  popup.setOnDismissListener(()->{if(catalogPopup==popup)catalogPopup=null;});
  for(int i=0;i<CATALOGS.length;i++){
   final int position=i;boolean selected=position==catalogPage;
   var row=new LinearLayout(this);row.setGravity(android.view.Gravity.CENTER_VERTICAL);
   row.setPadding(dp(12),dp(7),dp(10),dp(7));row.setMinimumHeight(dp(49));row.setFocusable(true);
   row.setBackground(controlBackground(selected));row.setSelected(selected);
   row.setContentDescription(CATALOGS[i]);if(selected)row.setStateDescription("Выбрано");
   var name=label(CATALOGS[i],15,text,selected?Typeface.BOLD:Typeface.NORMAL);
   name.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
   row.addView(name,new LinearLayout.LayoutParams(0,LayoutParams.WRAP_CONTENT,1));
   var mark=label(selected?"✓":"",17,accent,Typeface.BOLD);mark.setGravity(android.view.Gravity.CENTER);
   mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
   row.addView(mark,new LinearLayout.LayoutParams(dp(24),LayoutParams.WRAP_CONTENT));
   var lp=new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT);
   if(i>0)lp.topMargin=dp(3);panel.addView(row,lp);
   row.setOnClickListener(v->{catalogPage=position;popup.dismiss();paintCatalog();if(showingApps&&screenActive)refreshApps();});
  }
  int width=Math.max(1,catalogToggle.getWidth());
  panel.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
  int available=popup.getMaxAvailableHeight(catalogToggle,dp(5));
  if(available>0)popup.setHeight(Math.min(panel.getMeasuredHeight(),available));
  popup.showAsDropDown(catalogToggle,0,dp(5),android.view.Gravity.START);
 }
 private void paintCatalog(){
  catalogToggle.setText(CATALOGS[catalogPage]+"  ▾");
  catalogToggle.setContentDescription("Каталог приложений: "+CATALOGS[catalogPage]);
  coreAppsContent.setVisibility(catalogPage==0?View.VISIBLE:View.GONE);
  otherProjectsContent.setVisibility(catalogPage==1?View.VISIBLE:View.GONE);
  customContent.setVisibility(catalogPage==2?View.VISIBLE:View.GONE);
 }
 private boolean visibleApp(AppCatalog.App item){
  if(customItems.containsValue(item))return catalogPage==2;
  return catalogPage==(AppCatalog.GROUPS.get(0).apps().contains(item)?0:1);
 }
 private void paintCustomList(){
  for(var item:customItems.values())appRows.remove(item);
  customItems.clear();
  customContent.removeAllViews();
  var entries=customStore.all();
  for(var link:publicLinkCards.entrySet()){
   boolean duplicate=entries.stream().anyMatch(saved->saved.repo().equalsIgnoreCase(link.getKey()));
   link.getValue().setVisibility(duplicate?View.GONE:View.VISIBLE);
  }
  if(entries.isEmpty())customContent.addView(label("Здесь появятся приложения из добавленных репозиториев.",14,muted,Typeface.NORMAL));
  for(var entry:entries){
   String repo=entry.repo();
   var promoted=AppCatalog.builtIn(repo);
   if(promoted!=null){
    var box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(dp(14),dp(12),dp(14),dp(5));box.setBackground(background(card,14));
    var lp=new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT);
    lp.bottomMargin=dp(8);customContent.addView(box,lp);
    box.addView(label(promoted.name(),16,text,Typeface.BOLD));
    boolean same=!entry.verified()||(promoted.packageName().equals(entry.packageName())&&
       promoted.signerSha()!=null&&promoted.signerSha().equalsIgnoreCase(entry.signerSha()));
    box.addView(label(same?"Теперь есть проверенная карточка в общем каталоге. Ваша запись сохранена.":
       "Ваша прежняя запись отличается по пакету или подписи. Она сохранена; для безопасной загрузки используйте проверенную карточку.",13,muted,Typeface.NORMAL));
    var open=customButton("Открыть карточку",()->{
     catalogPage=AppCatalog.GROUPS.get(0).apps().contains(promoted)?0:1;paintCatalog();refreshApps();
     var row=appRows.get(promoted);if(row!=null)row.action().requestFocus();
    });
    box.addView(open,new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT,dp(48)));
    box.addView(customButton("Убрать свою запись",()->removeCustom(entry)),new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT,dp(48)));
   }else if(entry.verified()){
    var item=AppCatalog.custom(repo,entry.packageName(),entry.signerSha());
    customItems.put(repo,item);
    addApps(customContent,null,java.util.List.of(item));
    var box=(LinearLayout)customContent.getChildAt(customContent.getChildCount()-1);
    box.addView(customButton("Убрать из каталога",()->removeCustom(entry)),new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT,dp(46)));
   }else{
    var box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(dp(14),dp(12),dp(14),dp(5));box.setBackground(background(card,14));
    var lp=new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT);lp.bottomMargin=dp(8);
    customContent.addView(box,lp);
    box.addView(label(repo,16,text,Typeface.BOLD));
    boolean busy=checkingCustom.contains(repo);
    box.addView(label(busy?"Проверяем стабильный APK и его подпись…":
      customMessages.getOrDefault(repo,"APK ещё не проверен. Приложение нельзя установить из этой карточки."),13,muted,Typeface.NORMAL));
    var retry=customButton("Проверить APK",()->confirmBag("Скачать APK для проверки?",
     "Мешочек загрузит APK, чтобы проверить пакет и подпись, и удалит временную копию. Установка не начнётся. Размер файла может быть до 512 МБ. Для проверки лучше использовать Wi-Fi.",
     "Скачать и проверить",()->verifyCustom(repo)));retry.setEnabled(!busy);
    box.addView(retry,new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT,dp(46)));
    var remove=customButton("Убрать из каталога",()->removeCustom(entry));remove.setEnabled(!busy);
    box.addView(remove,new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT,dp(46)));
   }
  }
  var add=customButton("Добавить своё",this::askCustomRepo);
  add.setEnabled(entries.size()<CustomAppStore.LIMIT);
  customContent.addView(add,new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,dp(54)));
  if(entries.size()>=CustomAppStore.LIMIT)customContent.addView(label("Лимит каталога: "+CustomAppStore.LIMIT+" репозитория.",13,muted,Typeface.NORMAL));
 }
 private void addTranslatorCard(LinearLayout col,boolean night){
  var box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(16),dp(14),dp(16),dp(14));box.setBackground(popupSurface());
  var position=new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT);position.topMargin=dp(8);position.bottomMargin=dp(14);col.addView(box,position);
  box.addView(label("Переводчик Google ML Kit · RU ↔ EN",18,text,Typeface.BOLD));
  translatorStatus=label("Русский пакет: статус неизвестен",14,muted,Typeface.NORMAL);translatorStatus.setPadding(0,dp(5),0,dp(10));box.addView(translatorStatus);
  var open=new Button(this);open.setAllCaps(false);open.setText("Открыть переводчик");open.setTextSize(16);open.setTypeface(Typeface.DEFAULT,Typeface.BOLD);open.setTextColor(night?0xff241438:0xffffffff);open.setPadding(dp(14),dp(10),dp(14),dp(10));open.setMinHeight(dp(52));open.setFocusable(true);open.setBackgroundTintList(null);
  int fill=night?0xffd2b2ff:0xff63419a;int focus=night?0xfff4e9ff:0xff392260;var normal=background(fill,14);var focused=background(fill,14);focused.setStroke(dp(3),focus);var states=new android.graphics.drawable.StateListDrawable();states.addState(new int[]{android.R.attr.state_focused},focused);states.addState(new int[]{},normal);
  open.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(night?0x33241438:0x44ffffff),states,background(0xffffffff,14)));
  open.setOnClickListener(v->startActivity(new android.content.Intent(this,ru.nanospora.evabag.translation.TranslationActivity.class)));box.addView(open,new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT));
  refreshTranslatorCard();
 }
 private void refreshTranslatorCard(){
  if(translatorStatus==null)return;String value=ru.nanospora.evabag.translation.TranslationActivity.knownModelStatus();if(!value.equals(translatorStatusLast)){translatorStatusLast=value;translatorStatus.setText(value);}
 }
 private Button customButton(String title,Runnable action){
  var button=accordionButton();button.setText(title);button.setMinHeight(dp(46));
  button.setOnClickListener(v->action.run()); return button;
 }
 private android.graphics.drawable.GradientDrawable popupSurface(){
  boolean dark=(getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES;
  var box=new android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
      dark?new int[]{0xff3c2c50,0xff292039}:new int[]{0xfffff7fc,0xfff3e7fa});
  box.setCornerRadius(dp(20));box.setStroke(dp(1),accentOverlay(84));return box;
 }
 private int accentOverlay(int alpha){return (accent&0x00ffffff)|(alpha<<24);}
 private android.graphics.drawable.Drawable controlBackground(boolean selected){
  var body=background(accentOverlay(selected?40:11),12);
  if(selected)body.setStroke(dp(1),accentOverlay(82));
  return new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(accentOverlay(44)),body,background(0xffffffff,12));
 }
 private record BagModal(android.app.Dialog dialog,LinearLayout panel,Button confirm){}
 private BagModal modal(String title,String message,String confirmLabel){
  var dialog=new android.app.Dialog(this);dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
  dialog.setCanceledOnTouchOutside(true);
  var surface=new LinearLayout(this);surface.setOrientation(LinearLayout.VERTICAL);surface.setBackground(popupSurface());
  surface.setPadding(dp(16),dp(16),dp(16),dp(14));
  var scroll=new ScrollView(this);scroll.setFillViewport(false);scroll.setClipToPadding(false);
  scroll.setAccessibilityPaneTitle(title);
  var content=new LinearLayout(this);content.setOrientation(LinearLayout.VERTICAL);
  scroll.addView(content,new ScrollView.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT));
  surface.addView(scroll,new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT,1));
  var titleView=label(title,21,text,Typeface.BOLD);titleView.setAccessibilityHeading(true);content.addView(titleView);
  var body=label(message,15,muted,Typeface.NORMAL);body.setPadding(0,dp(7),0,dp(10));content.addView(body);
  var actions=new LinearLayout(this);actions.setBaselineAligned(false);actions.setGravity(android.view.Gravity.BOTTOM);
  var actionParams=new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT);actionParams.topMargin=dp(12);surface.addView(actions,actionParams);
  var cancel=modalButton("Отмена",false);var confirm=modalButton(confirmLabel,true);
  cancel.setOnClickListener(v->dialog.dismiss());
  var left=new LinearLayout.LayoutParams(0,LayoutParams.MATCH_PARENT,1);
  var right=new LinearLayout.LayoutParams(0,LayoutParams.MATCH_PARENT,1);right.leftMargin=dp(8);
  actions.addView(cancel,left);actions.addView(confirm,right);
  dialog.setContentView(surface);
  return new BagModal(dialog,content,confirm);
 }
 private Button modalButton(String text,boolean selected){
  var button=accordionButton();button.setText(text);
  button.setGravity(android.view.Gravity.CENTER);button.setMinimumWidth(0);button.setMinWidth(0);
  button.setMinHeight(dp(48));button.setPadding(dp(7),dp(6),dp(7),dp(6));button.setBackground(controlBackground(selected));
  button.setTextColor(selected?accent:this.text);return button;
 }
 private void showModal(BagModal modal,boolean keyboard){
  var dialog=modal.dialog();dialog.show();
  var window=dialog.getWindow();
  if(window==null)return;
  window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
  window.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);window.setDimAmount(.48f);
  var frame=new android.graphics.Rect();getWindow().getDecorView().getWindowVisibleDisplayFrame(frame);
  int usable=frame.width()>0?frame.width():getResources().getDisplayMetrics().widthPixels;
  window.setLayout(Math.min(Math.max(1,usable-dp(28)),dp(444)),LayoutParams.WRAP_CONTENT);
  window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|
      (keyboard?android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE:
                android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN));
 }
 private void confirmBag(String title,String message,String action,Runnable confirmed){
  var modal=modal(title,message,action);
  modal.confirm().setOnClickListener(v->{modal.dialog().dismiss();confirmed.run();});
  showModal(modal,false);
 }
 private void askCustomRepo(){
  var modal=modal("Добавить своё","Вставь ссылку на публичный репозиторий GitHub. Для установки потребуется стабильный APK с проверяемой подписью.","Добавить");
  var input=new EditText(this);input.setSingleLine(true);input.setTextSize(16);
  input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);
  input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_DONE|android.view.inputmethod.EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING);
  input.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(512)});
  input.setTextColor(text);input.setHintTextColor(muted);
  input.setHint("github.com/jeronimo701/…");
  input.setContentDescription("Ссылка на репозиторий GitHub");input.setMinHeight(dp(50));input.setPadding(dp(11),dp(7),dp(11),dp(7));
  var field=background(accentOverlay(14),13);field.setStroke(dp(1),accentOverlay(105));input.setBackground(field);
  input.setBackgroundTintList(null);modal.panel().addView(input,new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT));
  var error=label("",13,accent,Typeface.BOLD);error.setPadding(0,dp(5),0,0);error.setVisibility(View.GONE);
  error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);modal.panel().addView(error);
  Runnable submit=()->{
   String repo;
   try{repo=AppCatalog.customRepo(input.getText().toString());}
   catch(IllegalArgumentException e){error.setText("Нужна ссылка на публичный проект jeronimo701, которого нет в стандартном каталоге.");error.setVisibility(View.VISIBLE);return;}
   if(customStore.all().stream().anyMatch(entry->entry.repo().equalsIgnoreCase(repo))){error.setText("Этот репозиторий уже добавлен.");error.setVisibility(View.VISIBLE);return;}
   if(!customStore.add(repo)){error.setText("Не удалось сохранить репозиторий.");error.setVisibility(View.VISIBLE);return;}
   modal.dialog().dismiss();paintCustomList();
  };
  modal.confirm().setOnClickListener(v->submit.run());
  input.setOnEditorActionListener((v,action,event)->{
   if(action!=android.view.inputmethod.EditorInfo.IME_ACTION_DONE)return false;
   submit.run();return true;
  });
  input.requestFocus();showModal(modal,true);
 }
 private void verifyCustom(String repo){
  if(!checkingCustom.add(repo))return;
  paintCustomList();
  final var appContext=getApplicationContext();
  java.util.concurrent.CompletableFuture.runAsync(()->{
   boolean saved=false;
   try{
    var candidate=AppCatalog.custom(repo,null,null);
    var asset=AppRelease.latest(candidate);
    if(asset!=null){
     var identity=AppDownloads.discover(appContext,candidate,asset);
     saved=customStore.verify(repo,identity.packageName(),identity.signerSha());
    }
   }catch(Exception ignored){}
   final boolean verified=saved;
   handler.post(()->{
    checkingCustom.remove(repo);
    if(verified)customMessages.remove(repo);
    else customMessages.put(repo,"Не удалось проверить APK. Проверь сеть и наличие совместимого стабильного APK в релизах, затем повтори.");
    if(!isFinishing()&&!isDestroyed()){paintCustomList();if(showingApps&&screenActive)refreshApps();}
   });
  },CUSTOM_WORK);
 }
 private void removeCustom(CustomAppStore.Entry entry){
  var item=customItems.get(entry.repo());
  if(item!=null&&(downloads.isWorking(item)||downloads.downloading(item)||pendingInstallRepo!=null||installerOpen)){
   Toast.makeText(this,"Сначала дождись окончания загрузки или установки.",Toast.LENGTH_SHORT).show();return;
  }
  confirmBag("Убрать из каталога?",
   "Приложение останется на устройстве. Позже репозиторий можно добавить снова.",
   "Убрать",()->{
    if(customStore.remove(entry.repo())){customMessages.remove(entry.repo());paintCustomList();if(screenActive&&showingApps)paintApps();}
    else Toast.makeText(this,"Не удалось убрать репозиторий.",Toast.LENGTH_SHORT).show();
   });
 }
 private void addApps(LinearLayout col,String heading,java.util.List<AppCatalog.App> apps){
  if(heading!=null){var title=label(heading,19,accent,Typeface.BOLD);
   title.setPadding(0,dp(11),0,dp(8));col.addView(title);}
  for(var app:apps){
   LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
   box.setPadding(dp(14),dp(12),dp(14),dp(5));box.setBackground(background(card,14));
   var lp=new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT);
   lp.bottomMargin=dp(8);col.addView(box,lp);
   box.addView(label(app.name(),16,text,Typeface.BOLD));
   var about=label(app.description(),13,muted,Typeface.NORMAL);
   about.setPadding(0,dp(3),0,0);box.addView(about);
   Button b=new Button(this,null,android.R.attr.borderlessButtonStyle);b.setAllCaps(false);
   b.setTextColor(accent);
   if(app.downloadable()){
    var installed=appBadge(box,readyText,readyBadge);
    var update=appBadge(box,neutralText,neutralBadge);
    var note=label("",13,muted,Typeface.NORMAL);
    note.setPadding(0,dp(3),0,dp(5));note.setVisibility(View.GONE);box.addView(note);
    var releasePage=new Button(this,null,android.R.attr.borderlessButtonStyle);
    releasePage.setAllCaps(false);releasePage.setTextColor(accent);
    releasePage.setText("Открыть релизы на GitHub ↗");
    releasePage.setContentDescription(app.name()+": открыть список релизов GitHub в браузере");
    releasePage.setVisibility(View.GONE);
    releasePage.setOnClickListener(v->openExternalPage(app.releasesPage()));
    var check=new Button(this,null,android.R.attr.borderlessButtonStyle);
    check.setAllCaps(false);check.setTextColor(accent);check.setText("Проверить версию");
    check.setMinHeight(dp(48));check.setFocusable(true);
    check.setContentDescription(app.name()+": проверить версию без скачивания");
    check.setOnClickListener(v->{downloads.refresh(app,true);paintApps();});
    appRows.put(app,new AppRow(installed,update,note,b,check,releasePage));
    b.setText("Скачать APK");
    box.setOnClickListener(v->{if(b.isEnabled())activateApp(app);});
    box.setFocusable(false);b.setFocusable(true);
    b.setOnClickListener(v->activateApp(app));
   }else if(app.link()==null){
    if(app.packageName()!=null){
     var installed=downloads.installed(app);
     var badge=appBadge(box,statusInk(StatusTone.installed(installed!=null)),statusFill(StatusTone.installed(installed!=null)));
     badge.setText(installed==null?"Не установлено":"✓ Установлено"+(installed.versionName==null?"":" · "+installed.versionName));
     badge.setVisibility(View.VISIBLE);
    }
    var unavailable=label(app.source(),13,muted,Typeface.NORMAL);
    unavailable.setPadding(0,dp(6),0,dp(8));box.addView(unavailable);
    continue;
   }else{
    b.setText(app.source()+" ↗");
    b.setContentDescription(app.name()+": открыть сайт");
    b.setOnClickListener(v->openAppPage(app));
    String ownLink=AppCatalog.linkRepo(app);
    if(ownLink!=null)publicLinkCards.put(ownLink,box);
   }
   box.addView(b,new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT,dp(48)));
   if(app.downloadable()){
    box.addView(appRows.get(app).check(),new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT,dp(48)));
    box.addView(appRows.get(app).releasePage(),new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT,dp(48)));
   }
   if(app.canTrack()){
    var track=trackingButton(app);
    var trackLp=new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT,dp(48));
     trackLp.bottomMargin=dp(5);
    box.addView(track,trackLp);
   }
  }
 }
 private Button trackingButton(AppCatalog.App app){
  var track=new Button(this,null,android.R.attr.borderlessButtonStyle);
  track.setAllCaps(false);track.setFocusable(true);
  track.setText("Добавить в Obtainium  ↗");
  track.setContentDescription(app.name()+": добавить в Obtainium");
  track.setTextColor(accent);track.setTextSize(13);
  track.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
  track.setMinimumWidth(0);track.setMinWidth(0);
  track.setMinHeight(dp(48));
  track.setGravity(android.view.Gravity.CENTER_VERTICAL|android.view.Gravity.START);
  track.setBackgroundTintList(null);
  var body=background((accent&0x00ffffff)|0x16000000,12);
  body.setStroke(dp(1),(accent&0x00ffffff)|0x42000000);
  var ripple=new android.graphics.drawable.RippleDrawable(
      android.content.res.ColorStateList.valueOf((accent&0x00ffffff)|0x35000000),
      body,background(0xffffffff,12));
  track.setBackground(new android.graphics.drawable.InsetDrawable(ripple,0,dp(5),0,dp(5)));
  track.setPadding(dp(13),0,dp(13),0);
  track.setOnClickListener(v->trackInObtainium(app));
  return track;
 }
 private int statusInk(StatusTone tone){return switch(tone){
  case GOOD -> readyText;case UPDATE -> updateText;case ERROR -> errorText;case NEUTRAL -> neutralText;
 };}
 private int statusFill(StatusTone tone){return switch(tone){
  case GOOD -> readyBadge;case UPDATE -> updateBadge;case ERROR -> errorBadge;case NEUTRAL -> neutralBadge;
 };}
 private void paintStatusBadge(TextView view,StatusTone tone){
  view.setTextColor(statusInk(tone));view.setBackground(background(statusFill(tone),8));
 }
 private TextView appBadge(LinearLayout box,int ink,int fill){
  var badge=label("",14,ink,Typeface.BOLD);
  badge.setBackground(background(fill,8));badge.setPadding(dp(8),dp(3),dp(8),dp(3));
  badge.setVisibility(View.GONE);
  var lp=new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT,LayoutParams.WRAP_CONTENT);
  lp.topMargin=dp(4);box.addView(badge,lp);
  return badge;
 }
 private void paintApps(){
  if(!screenActive||!showingApps)return;
  for(var pair:appRows.entrySet()){
   var item=pair.getKey();
   if(!visibleApp(item))continue;
   var row=pair.getValue();var state=downloads.state(item);
   var installed=downloads.installed(item);
   var release=state.release();
   var relation=installed==null||release==null?StableAppVersion.Relation.UNKNOWN:
     AppRelease.relation(item,installed.versionName,release.tag());
   boolean update=relation==StableAppVersion.Relation.UPDATE;
   boolean localNewer=relation==StableAppVersion.Relation.LOCAL_NEWER;
   row.installed().setVisibility(View.VISIBLE);
   String installLabel=installed==null?"Не установлено":"✓ Установлено"+(installed.versionName==null?"":" · "+installed.versionName);
   if(!installLabel.contentEquals(row.installed().getText())){
    row.installed().setText(installLabel);
    paintStatusBadge(row.installed(),StatusTone.installed(installed!=null));
   }
   String releaseLabel=release==null?null:switch(relation){
    case UPDATE -> "↑ Обновление · "+release.tag();
    case CURRENT -> "Версии совпадают · "+release.tag();
    case LOCAL_NEWER -> "GitHub вернул "+release.tag()+" · актуальность не подтверждена";
    case UNKNOWN -> installed==null?"Релиз GitHub · "+release.tag():
      "Релиз GitHub · "+release.tag()+" · не удалось сравнить";
   };
   if(releaseLabel!=null&&state.checked()>0){
    long checkedAt=System.currentTimeMillis()-Math.max(0,android.os.SystemClock.elapsedRealtime()-state.checked());
    releaseLabel+=" · проверено "+new java.text.SimpleDateFormat("dd.MM HH:mm",java.util.Locale.getDefault()).format(new java.util.Date(checkedAt));
   }
   row.update().setVisibility(releaseLabel==null?View.GONE:View.VISIBLE);
   if(releaseLabel!=null){
    var tone=StatusTone.appRelease(relation,state.checked()>0&&!state.busy()&&state.problem()!=AppDownloads.Problem.RELEASE);
    // Repaint when state changes even if text did not.
    if(!releaseLabel.contentEquals(row.update().getText()))row.update().setText(releaseLabel);
    row.update().setTextColor(statusInk(tone));
    if(!tone.equals(row.update().getTag())){
     row.update().setTag(tone);row.update().setBackground(background(statusFill(tone),8));
    }
   }
   String notice=state.notice();
   row.note().setVisibility(notice==null?View.GONE:View.VISIBLE);
   if(notice!=null){
    row.note().setText(notice);
    row.note().setTextColor(state.problem()==AppDownloads.Problem.NONE?muted:statusInk(StatusTone.ERROR));
   }
   boolean checking=downloads.isChecking(item);
   boolean busy=state.busy()||downloads.downloading(item)||downloads.isWorking(item)||checking;
   row.check().setEnabled(!busy);row.check().setText(checking?"Проверяем версию…":"Проверить версию");
   String title=checking?"Проверка версии…":busy?"Загрузка…":downloads.hasReady(item)?"Установить проверенный APK":
     update?"Скачать обновление":localNewer?"Проверить ещё раз":"Скачать APK";
   row.action().setEnabled(!busy);row.action().setText(title);
   row.releasePage().setVisibility(!busy&&(state.offerReleasePage()||localNewer)?View.VISIBLE:View.GONE);
   row.action().setContentDescription(item.name()+": "+title);
  }
  offerInstaller();
 }
 private void activateApp(AppCatalog.App item){
  var state=downloads.state(item);
  if(state.busy()||downloads.downloading(item)||downloads.isWorking(item)||downloads.isChecking(item))return;
  var ready=downloads.readyApk(item);
  if(ready!=null){downloads.takeOffer(item);installApp(item,ready);return;}
  var installed=downloads.installed(item);
  if(installed!=null&&state.release()!=null&&AppRelease.installedIsNewer(item,installed.versionName,state.release().tag())){
   downloads.refresh(item,true);paintApps();return;
  }
  downloads.start(item);paintApps();
 }
 private void trackInObtainium(AppCatalog.App item){
  if(!item.canTrack())return;
  Uri deep;
  try{
   // The official app-import URI supports a per-app APK filter; ordinary legacy cards keep add URL behavior.
   String config=ObtainiumConfig.filtered(item);
   deep=new Uri.Builder().scheme("obtainium").authority(config==null?"add":"app")
      .appendQueryParameter("url",config==null?item.repositoryPage():config).build();
  }catch(Exception invalid){
   Toast.makeText(this,"Не удалось сформировать безопасную подписку.",Toast.LENGTH_SHORT).show();return;
  }
  var intent=new Intent(Intent.ACTION_VIEW,deep).setPackage(AppCatalog.OBTAINIUM_PACKAGE);
  try{startActivity(intent);}
  catch(ActivityNotFoundException|SecurityException ex){
   confirmBag("Obtainium не установлен",
    "Скачай официальный клиент. После установки снова нажми «Добавить в Obtainium».",
    "Скачать Obtainium",()->activateApp(AppCatalog.OBTAINIUM));
  }
 }
 private void offerInstaller(){
  if(!resumed||!hasWindowFocus()||pendingInstallRepo!=null||installerOpen||isFinishing())return;
  for(var item:appRows.keySet())if(downloads.takeOffer(item)){
   var uri=downloads.readyApk(item);
   if(uri!=null){installApp(item,uri);return;}
  }
 }
 private void installApp(AppCatalog.App item,Uri uri){
  if(pendingInstallRepo!=null||installerOpen)return;
  try{
   var pm=getPackageManager();
   if(!pm.canRequestPackageInstalls()){
    pendingInstallRepo=item.repo();
    var settings=new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+getPackageName()));
    startActivityForResult(settings,ENABLE_INSTALLS);
    return;
   }
   var intent=new Intent(Intent.ACTION_VIEW).setDataAndType(uri,VerifiedApkProvider.APK)
    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
   var resolved=pm.resolveActivity(intent,android.content.pm.PackageManager.MATCH_DEFAULT_ONLY|android.content.pm.PackageManager.MATCH_SYSTEM_ONLY);
   if(resolved==null||resolved.activityInfo==null)throw new ActivityNotFoundException();
   intent.setClassName(resolved.activityInfo.packageName,resolved.activityInfo.name);
   intent.setClipData(android.content.ClipData.newRawUri("APK",uri));
   installerOpen=true;
   startActivityForResult(intent,INSTALL_APK);
  }catch(ActivityNotFoundException|SecurityException ex){
   pendingInstallRepo=null;installerOpen=false;
   Toast.makeText(this,"Не удалось открыть системный установщик. APK сохранён, можно повторить.",Toast.LENGTH_LONG).show();
  }
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request==ENABLE_INSTALLS){
   String repo=pendingInstallRepo;pendingInstallRepo=null;
   if(repo!=null&&getPackageManager().canRequestPackageInstalls()){
    for(var item:appRows.keySet())if(repo.equals(item.repo())){
     var uri=downloads.readyApk(item);
     if(uri!=null){installApp(item,uri);return;}
    }
   }else if(repo!=null){
    Toast.makeText(this,"Установка не разрешена. Проверенный APK сохранён.",Toast.LENGTH_LONG).show();
   }
   paintApps();
  }else if(request==INSTALL_APK){
   installerOpen=false;downloads.cleanupReadyInstalled(customItems.values());refreshApps();
  }
 }
 private void openAppPage(AppCatalog.App app){openExternalPage(app.link());}
 private void openExternalPage(String link){
  if(link==null)return;
  Intent intent=new Intent(Intent.ACTION_VIEW,Uri.parse(link)).addCategory(Intent.CATEGORY_BROWSABLE);
  try{startActivity(intent);}
  catch(ActivityNotFoundException|SecurityException e){
   Toast.makeText(this,"Не найдено приложение для открытия ссылки",Toast.LENGTH_LONG).show();
  }
 }
 @Override public void onBackPressed(){
  if(deck.isFlipping())return;
  if(showingApps){deck.flip(false,()->showApps(false));return;}
  super.onBackPressed();
 }
 private static String pretty(long bytes){
  return bytes>=1_000_000_000L?String.format(new Locale("ru"),"%.2f ГБ",bytes/1e9):String.format(new Locale("ru"),"%.0f МБ",bytes/1e6);
 }
 private void addPackCard(LinearLayout section,ModelCatalog.Pack p){
    LinearLayout box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
    box.setPadding(dp(14),dp(12),dp(14),dp(9));box.setBackground(background(card,14));
    var lp=new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT);lp.bottomMargin=dp(8);section.addView(box,lp);
    box.addView(label(p.label(),16,text,Typeface.BOLD));
    var installed=label("\u2713 \u0421\u043a\u0430\u0447\u0430\u043d\u0430",14,readyText,Typeface.BOLD);
    installed.setBackground(background(readyBadge,8));installed.setPadding(dp(8),dp(3),dp(8),dp(3));
    installed.setVisibility(android.view.View.GONE);
    var badgeLp=new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT,LayoutParams.WRAP_CONTENT);
    badgeLp.topMargin=dp(4);badgeLp.bottomMargin=dp(4);box.addView(installed,badgeLp);
    box.addView(label(p.summary()+(p.speech()?" · "+(p.itAddon()?"6,4 МБ":pretty(p.bytes()))+" загрузка":""),13,muted,Typeface.NORMAL));
    var status=label("",13,muted,Typeface.NORMAL);box.addView(status);
    ProgressBar bar=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);bar.setMax(100);
    box.addView(bar,new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,dp(9)));
    Button b=new Button(this,null,android.R.attr.borderlessButtonStyle);b.setAllCaps(false);b.setTextColor(accent);
    b.setOnClickListener(v->activate(p));box.addView(b,new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT,dp(42)));
    rows.put(p,new Row(box,installed,status,bar,b));
    if(p.rnntBase()){
     var addon=ModelCatalog.find(ModelCatalog.IT_ID);
     var sub=new LinearLayout(this);sub.setOrientation(LinearLayout.VERTICAL);
     var toggle=accordionButton();
     toggle.setOnClickListener(v->{rnntAddonExpanded=!rnntAddonExpanded;
      paintAccordion(toggle,sub,"IT-декодер · 6,4 МБ",rnntAddonExpanded);});
     box.addView(toggle,new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,dp(48)));
     box.addView(sub,new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT,LayoutParams.WRAP_CONTENT));
     addPackCard(sub,addon);
     paintAccordion(toggle,sub,"IT-декодер · 6,4 МБ",rnntAddonExpanded);
    }
 }
 private void activate(ModelCatalog.Pack p){
  var prev=ModelDownloadService.task;
  if(prev!=null&&!prev.finished){if(prev.pack==p)prev.cancelled.set(true);paint();return;}
  if(store.ready(p)&&!p.itSpeech())return;
  if(p.itAddon()&&!store.ready(ModelCatalog.find(ModelCatalog.RNNT_ID))){
   new android.app.AlertDialog.Builder(this).setTitle("Нужна модель RNNT")
    .setMessage("Сначала будет скачана база RNNT (около 249,4 МБ), затем IT-декодер (6,4 МБ). Обычная CTC-модель не изменится. Продолжить?")
    .setNegativeButton("Отмена",null).setPositiveButton("Скачать обе",(d,w)->requestDownload(p,true)).show();
   return;
  }
  requestDownload(p,false);
 }
 private void requestDownload(ModelCatalog.Pack p,boolean includeBase){
  var prev=ModelDownloadService.task;
  if(prev!=null&&!prev.finished)return;
  if(android.os.Build.VERSION.SDK_INT>=33
       &&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED
       &&!getPreferences(MODE_PRIVATE).getBoolean("notification_asked",false)){
   getPreferences(MODE_PRIVATE).edit().putBoolean("notification_asked",true).apply();
   queued=p;queuedIncludeBase=includeBase;requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},84);return;
  }
  begin(p,includeBase);
 }
 private void begin(ModelCatalog.Pack p,boolean includeBase){
  try{startForegroundService(new android.content.Intent(this,ModelDownloadService.class)
      .setAction(ModelDownloadService.START).putExtra(ModelDownloadService.MODEL,p.id())
      .putExtra(ModelDownloadService.INCLUDE_BASE,includeBase));}
  catch(IllegalStateException|SecurityException e){Toast.makeText(this,"Открой Мешочек и попробуй снова",Toast.LENGTH_LONG).show();}
 }
 @Override protected void onSaveInstanceState(Bundle b){
  if(queued!=null)b.putString("queued",queued.id());
  b.putBoolean("queued_include_base",queuedIncludeBase);
  b.putBoolean("rnnt_addon_expanded",rnntAddonExpanded);
  b.putBoolean("showing_apps",showingApps);
  b.putInt("catalog_page",catalogPage);
  b.putBoolean("other_models_expanded",otherModelsExpanded);
  b.putInt("models_scroll",modelScreen.getScrollY());
  b.putInt("apps_scroll",appScreen.getScrollY());
  b.putString("pending_install_repo",pendingInstallRepo);
  b.putBoolean("installer_open",installerOpen);
  super.onSaveInstanceState(b);
 }
 @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] grants){
  super.onRequestPermissionsResult(request,permissions,grants);
  if(request==84&&queued!=null){var p=queued;var includeBase=queuedIncludeBase;queued=null;queuedIncludeBase=false;begin(p,includeBase);}
 }
 private void paint(){
  refreshTranslatorCard();
  var t=ModelDownloadService.task;boolean busy=t!=null&&!t.finished;
  for(var e:rows.entrySet()){
   var p=e.getKey();var r=e.getValue();boolean thisTask=t!=null&&t.pack==p, ready=store.ready(p);
   int badgeState=ready?android.view.View.VISIBLE:android.view.View.GONE;
   if(r.installed().getVisibility()!=badgeState){
    r.installed().setVisibility(badgeState);
    r.box().setBackground(background(ready?readyCard:card,14));
   }
   r.progress().setVisibility(busy&&thisTask?android.view.View.VISIBLE:android.view.View.GONE);
   if(thisTask)r.progress().setProgress(t.percent);
   String status=ready&&(!thisTask||!busy&&t.error==null)?(p.itAddon()?"6,4 МБ":pretty(p.installedBytes()))+" на устройстве":thisTask?
       (busy?(t.cancelled.get()?"Отмена…":t.percent>=91&&p.speechArchive()?"Проверяю и распаковываю…":"Загружаю · "+t.percent+"%"):t.error):null;
   r.status().setVisibility(status==null?android.view.View.GONE:android.view.View.VISIBLE);
   if(status!=null){
      r.status().setText(status);
      r.status().setTextColor(thisTask&&!busy&&t.error!=null?statusInk(StatusTone.ERROR):muted);
     }
   r.button().setVisibility(ready&&!p.itSpeech()?android.view.View.GONE:android.view.View.VISIBLE);
   r.button().setEnabled(!busy||(thisTask&&!t.cancelled.get()));
   r.button().setText(busy&&thisTask?"Отменить":p.directParts()&&store.hasPartial(p)?"Продолжить":thisTask&&t.error!=null?"Скачать ещё раз":ready&&p.itSpeech()?"Проверить и восстановить":"Скачать");
  }
 }
 @Override protected void onStart(){super.onStart();screenActive=true;handler.post(ticker);}
 @Override protected void onResume(){super.onResume();resumed=true;downloads.cleanupReadyInstalled(customItems.values());if(showingApps)refreshApps();}
 @Override protected void onPause(){resumed=false;super.onPause();}
 @Override protected void onStop(){
  screenActive=false;handler.removeCallbacks(appTicker);handler.removeCallbacks(ticker);super.onStop();
 }
}
