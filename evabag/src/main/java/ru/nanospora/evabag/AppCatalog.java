package ru.nanospora.evabag;

import java.util.List;

final class AppCatalog {
 private static final String GITHUB="https://github.com/jeronimo701/";
 private static final String HUB="https://jeronimo701.github.io/";
 private AppCatalog(){}

 record App(String name,String description,String source,String link,String repo,String packageName,String signerSha,boolean custom){
  App(String name,String description,String source,String link,String repo,String packageName){
   this(name,description,source,link,repo,packageName,null,false);
  }
  boolean downloadable(){return repo!=null;}
  String owner(){return obtainium()?"ImranR98":"jeronimo701";}
  String repositoryPage(){return downloadable()?"https://github.com/"+owner()+"/"+repo:null;}
  String releasesPage(){return downloadable()?repositoryPage()+"/releases":null;}
  boolean obtainium(){return "dev.imranr.obtainium".equals(packageName);}
  boolean canTrack(){return downloadable()&&!obtainium()&&!custom;}
  boolean hasSeparateDesktopReleases(){return "KomandDok".equals(repo);}
 }

 static final String POLKA_PACKAGE="ru.jeronimo701.evabooks", DESK_PACKAGE="ru.nanospora.evainbox";
 static boolean polka(App a){return "EvaBooksTransfer".equals(a.repo())&&POLKA_PACKAGE.equals(a.packageName())&&!a.custom();}
 static String customRepo(String input){
  final java.net.URI u;
  try{u=java.net.URI.create(input==null?"":input.trim());}catch(RuntimeException e){throw new IllegalArgumentException("Вставь ссылку на свой публичный репозиторий GitHub.");}
  String path=u.getRawPath();
  if(!"https".equals(u.getScheme())||!"github.com".equals(u.getHost())||u.getPort()!=-1
      ||u.getRawUserInfo()!=null||u.getRawQuery()!=null||u.getRawFragment()!=null||path==null
      ||!path.matches("/jeronimo701/[A-Za-z0-9][A-Za-z0-9._-]{0,99}(?:/releases(?:/latest|/tag/[A-Za-z0-9._-]+|/download/[A-Za-z0-9._-]+/[A-Za-z0-9._-]+)?)?/?"))
   throw new IllegalArgumentException("Нужна публичная ссылка https://github.com/jeronimo701/репозиторий без дополнительных параметров.");
  String repo=path.split("/")[2];
  validateCustomRepo(repo);
  return repo;
 }
 private static void validateCustomRepo(String repo){
  if(repo==null||!repo.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,99}")||repo.endsWith(".git"))
   throw new IllegalArgumentException("Некорректное имя репозитория.");
  if(GROUPS.stream().flatMap(g->g.apps().stream()).anyMatch(a->repo.equalsIgnoreCase(a.repo())))
   throw new IllegalArgumentException("Этот репозиторий уже есть в каталоге.");
 }
 static App custom(String repo,String packageName,String signerSha){
  validateCustomRepo(repo);
  if((packageName==null)!=(signerSha==null) || packageName!=null&&(
     !packageName.matches("[A-Za-z][A-Za-z0-9_]*(?:\\.[A-Za-z][A-Za-z0-9_]*)+")||packageName.length()>255||
     !signerSha.matches("[a-f0-9]{64}")))throw new IllegalArgumentException("Неверные данные проверенного приложения.");
  return new App(repo,"Добавлено из своего репозитория.","GitHub · свой проект",GITHUB+repo+"/releases",repo,packageName,signerSha,true);
 }

 record Group(String title,List<App> apps){}

 private static App release(String name,String description,String repo,String packageName){
  return new App(name,description,"GitHub · стабильный релиз",GITHUB+repo+"/releases/latest",repo,packageName);
 }

 static App publicLink(String name,String description,String repo,String tag,boolean debug){
  String path=tag==null?"/releases/latest":"/releases/tag/"+tag;
  return new App(name,description,debug?"GitHub · тестовая сборка":"Открыть GitHub",GITHUB+repo+path,null,null);
 }
 static String linkRepo(App app){
  if(app.downloadable()||app.link()==null||!app.link().startsWith(GITHUB))return null;
  String tail=app.link().substring(GITHUB.length());int slash=tail.indexOf('/');
  String repo=slash<0?tail:tail.substring(0,slash);
  return repo.matches("[A-Za-z0-9][A-Za-z0-9._-]{0,99}")?repo:null;
 }
 static final String BAG_PACKAGE="ru.nanospora.evabag";
 static final App SELF=release("Мешочек Евы","Общие офлайн-модели и каталог приложений.","EvaBag",BAG_PACKAGE);
 static final String OBTAINIUM_PACKAGE="dev.imranr.obtainium";
 static final App OBTAINIUM=new App("Obtainium",
   "Автономное отслеживание обновлений приложений.","GitHub",
   "https://github.com/ImranR98/Obtainium/releases/latest","Obtainium",OBTAINIUM_PACKAGE);
 static final List<Group> GROUPS=List.of(
  new Group("Основное",List.of(
   release("Лапки Евы","Клавиатура с офлайн-диктовкой.","LapkiEva","ru.nanospora.fairykeyboard"),
   release("Феечка · Тень Евы","Голосовой помощник, диктовка и стили текста.","EvaShadow","ru.nanospora.evashadow2"),
   release("Блокнотик · Память Евы","Голосовые и текстовые заметки.","MemoryOfShadow","ru.nanospora.evashadow.notebook"),
    SELF
  )),
  new Group("Файлы и документы",List.of(
   release("Документы Евы","Просмотр PDF, документов и таблиц.","EvaDocs","app.evadocs.android"),
   release("Файлы Евы","Двухпанельный файловый менеджер.","EvaFiles","app.evafiles.android"),
   new App("Полка от Евы","Книги и OPDS-каталоги для XTEINK.","GitHub · проверенный предрелиз",GITHUB+"EvaBooksTransfer/releases","EvaBooksTransfer",POLKA_PACKAGE),
   release("Стол Тени","Входящие и локальный поиск по смыслу.","ShadowDesk",DESK_PACKAGE),
   release("КомандДок","Документы, авансовые отчёты и чеки из командировок.","KomandDok","ru.j701.trips")
  )),
  new Group("Медиа",List.of(
   release("Neon Player","Видеоплеер для Android.","NeonPlayer-Android","app.neon.player"),
   release("NeonTorr","Видеоплеер со встроенным TorrServer.","NeonTorr","app.neon.torr"),
   release("JacRed","Поиск раздач для Android и Android TV.","JacRed-Android","app.jacred.mobile"),
   release("Угол","Коррекция изображения Android-проектора.","Ugol","ru.ugol.projector")
  )),
  new Group("Карты и маршруты",List.of(
   release("ShadeRoutes","Поиск тенистых маршрутов на офлайн-карте.","ShadeRoutes","app.shaderoutes"),
   release("На районе","Поручения на карте для себя, семьи и команды.","na-rayone-rooms","dev.narayone.rooms.preview")
  )),
  new Group("Другие Android-проекты · ссылки",List.of(
   publicLink("Нави","Сайты как приложения и быстрые действия.","Navi",null,false),
   publicLink("Телева","IPTV-плеер для Android и Android TV.","Televa",null,false),
   publicLink("Адаптивный ТВ-лаунчер","Лаунчер Android TV и Google TV.","Adaptive-TV-Launcher",null,false),
   publicLink("День Евы","Календарь, будильники и таймер.","EvaDay",null,false),
   publicLink("Микшер фоновых шумов","Офлайн-фоновый звук для наушников.","SpeechBlocker",null,true),
   publicLink("Борис","Пульт роботов Roborock / Valetudo.","Boris",null,true),
   publicLink("Okdesk · мобильный клиент","Заявки, поиск и файлы с телефона.","OkdeskAndroid",null,true),
   publicLink("Okdesk · помощник","Быстрые ответы и сценарии.","OkdeskAssistant",null,true),
   publicLink("UPScanner · Android","Сверка оборудования и учёт кодов.","UPScanner","android-v1.4",false),
   publicLink("Огненная лампа · Android","Пульт управления FireLamp.","FireLamp-Portable","android-v1.2.5",false)
  )),
  new Group("Каталоги",List.of(
   OBTAINIUM,
   release("APK Catalog","Просмотр JSON-каталогов и загрузка APK.","APK-Catalog","ru.apkcatalog"),
   new App("Хаб J701","Все приложения и проекты.","Открыть сайт",HUB,null,null)
  ))
 );
}
