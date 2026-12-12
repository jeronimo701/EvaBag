package ru.nanospora.evabag;

import java.util.List;

final class AppCatalog {
 private static final String GITHUB="https://github.com/jeronimo701/";
 private static final String HUB="https://jeronimo701.github.io/";
 private AppCatalog(){}

 record App(String name,String description,String source,String link,String repo,String packageName){
  boolean downloadable(){return repo!=null;}
  String owner(){return obtainium()?"ImranR98":"jeronimo701";}
  String repositoryPage(){return downloadable()?"https://github.com/"+owner()+"/"+repo:null;}
  String releasesPage(){return downloadable()?repositoryPage()+"/releases":null;}
  boolean obtainium(){return "dev.imranr.obtainium".equals(packageName);}
  boolean canTrack(){return downloadable()&&!obtainium();}
  boolean hasSeparateDesktopReleases(){return "KomandDok".equals(repo);}
 }

 record Group(String title,List<App> apps){}

 private static App release(String name,String description,String repo,String packageName){
  return new App(name,description,"GitHub · стабильный релиз",GITHUB+repo+"/releases/latest",repo,packageName);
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
  new Group("Каталоги",List.of(
   OBTAINIUM,
   release("APK Catalog","Просмотр JSON-каталогов и загрузка APK.","APK-Catalog","ru.apkcatalog"),
   new App("Хаб J701","Все приложения и проекты.","Открыть сайт",HUB,null,null)
  ))
 );
}
