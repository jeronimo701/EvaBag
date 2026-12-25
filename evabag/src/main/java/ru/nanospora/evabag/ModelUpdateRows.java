package ru.nanospora.evabag;
import java.util.*;
/** Every catalogue pack has a visual row before any network request. */
final class ModelUpdateRows {
 record Row(ModelCatalog.Pack pack,String name,String group){}
 static List<Row> all(){
  var out=new ArrayList<Row>();
  for(int g=0;g<3;g++){
   for(var p:ModelCatalog.all){
    int group=p.embeddings()?0:p.speech()?1:2;
    if(g!=group)continue;
    out.add(new Row(p,p.embeddings()?"EmbeddingGemma 2 Q8_0 · текст и медиа":p.label(),
       group==0?"Модели поиска":group==1?"Модели речи":"Модели текста"));
   }
  }
  return List.copyOf(out);
 }
 static List<Row> installed(java.util.function.Predicate<ModelCatalog.Pack> localReady){
  return all().stream().filter(r->localReady.test(r.pack())).collect(java.util.stream.Collectors.toList());
 }
 static String localState(ModelCatalog.Pack pack,PackStore store){
  if(store.ready(pack))return "Не проверено";
  if(store.hasPartial(pack)||pack.parts().stream().anyMatch(part->store.file(pack,part).exists()))
   return "Не полностью загружена";
  return "Не установлена";
 }
 static String failed(){return "Не удалось проверить источник. Повтори позже.";}
 static String status(ModelUpdateCheck.Result result){
  return switch(result.state()){
   case SAME -> "Файлы у источника совпадают";
   case PINNED_ARCHIVE -> "Закреплённый архив совпадает; более новая версия не подтверждена";
   case PINNED_COMPONENTS -> "Закреплённые компоненты совпали; совместимое обновление не подтверждено";
   case NEW_BYTES -> "У источника изменились файлы ("+result.revision().substring(0,8)+"); совместимость не подтверждена";
   case UNCONFIRMED -> "Нужна проверка: источник не подтвердил точные файлы";
  };
 }
}
