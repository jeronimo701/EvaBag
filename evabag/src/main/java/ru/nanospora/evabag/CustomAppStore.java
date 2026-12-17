package ru.nanospora.evabag;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

final class CustomAppStore {
 static final int LIMIT=24;
 private static final String KEY="entries_v1";
 record Entry(String repo,String packageName,String signerSha){
  boolean verified(){return packageName!=null&&signerSha!=null;}
 }
 private final SharedPreferences prefs;
 CustomAppStore(Context c){prefs=c.getSharedPreferences("evabag_custom_apps",Context.MODE_PRIVATE);}
 synchronized List<Entry> all(){
  var result=new ArrayList<Entry>();
  try{
   var array=new JSONArray(prefs.getString(KEY,"[]"));
   for(int i=0;i<array.length()&&result.size()<LIMIT;i++)try{
    var j=array.getJSONObject(i);
    String repo=AppCatalog.customRepo("https://github.com/jeronimo701/"+j.getString("repo"));
    String pkg=j.optString("package","");
    String sha=j.optString("signer","");
    var entry=valid(pkg,sha)?new Entry(repo,pkg,sha):new Entry(repo,null,null);
    if(result.stream().noneMatch(current->current.repo().equalsIgnoreCase(repo)))result.add(entry);
   }catch(Exception ignored){}
  }catch(Exception ignored){}
  return result;
 }
 synchronized boolean add(String repo){
  var entries=all();
  if(entries.size()>=LIMIT||entries.stream().anyMatch(e->e.repo().equalsIgnoreCase(repo)))return false;
  entries.add(new Entry(repo,null,null));return write(entries);
 }
 synchronized boolean verify(String repo,String pkg,String sha){
  if(!valid(pkg,sha))return false;
  var entries=all();
  for(int i=0;i<entries.size();i++){
   var entry=entries.get(i);
   if(entry.repo().equalsIgnoreCase(repo)){
    if(entry.verified())return entry.packageName().equals(pkg)&&entry.signerSha().equalsIgnoreCase(sha);
    entries.set(i,new Entry(entry.repo(),pkg,sha.toLowerCase(java.util.Locale.ROOT)));return write(entries);
   }
  }
  return false;
 }
 synchronized boolean remove(String repo){
  var entries=all();
  return entries.removeIf(e->e.repo().equalsIgnoreCase(repo))&&write(entries);
 }
 private static boolean valid(String pkg,String sha){
  return pkg!=null&&pkg.matches("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")
      &&pkg.length()<=255&&sha!=null&&sha.matches("[0-9a-fA-F]{64}");
 }
 private boolean write(List<Entry> entries){
  try{
   var array=new JSONArray();
   for(var entry:entries){
    var j=new JSONObject().put("repo",entry.repo());
    if(entry.verified())j.put("package",entry.packageName()).put("signer",entry.signerSha());
    array.put(j);
   }
   return prefs.edit().putString(KEY,array.toString()).commit();
  }catch(Exception ignored){return false;}
 }
}
