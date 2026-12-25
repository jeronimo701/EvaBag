package ru.nanospora.evabag;

import org.json.*;
public class AppReleaseFreshnessHostTest {
 static int n;
 static void yes(boolean ok){if(!ok)throw new AssertionError("check "+(++n));n++;}
 static JSONObject release(AppCatalog.App app,String tag,String name){
  return new JSONObject().put("tag_name",tag).put("draft",false).put("prerelease",false).put("assets",
   new JSONArray().put(new JSONObject().put("name",name).put("state","uploaded")
    .put("size",1000).put("digest","sha256:"+"a".repeat(64))
    .put("browser_download_url","https://github.com/"+app.owner()+"/"+app.repo()+"/releases/download/"+tag+"/"+name)));
 }
 public static void main(String[] args)throws Exception{
  var app=AppCatalog.GROUPS.get(0).apps().get(0);
  yes(app.repo().equals("LapkiEva"));
  String[] arm={"arm64-v8a","armeabi-v7a"},x86={"x86_64"};
  JSONObject v15=release(app,"v1.1.15","LapkiEva-1.1.15-arm64.apk"),
             v12=release(app,"v1.1.12","LapkiEva-1.1.12-arm64-v8a.apk");
  var old=AppRelease.select(v12,app,arm);var latest=AppRelease.select(v15,app,arm);
  yes(AppRelease.selectAndroidFromHistory(new JSONArray().put(v12).put(v15),app,arm).tag().equals("v1.1.15"));
  yes(AppRelease.relation(app,"1.1.15",latest.tag())==StableAppVersion.Relation.CURRENT);
  yes(AppRelease.relation(app,"1.1.15",old.tag())==StableAppVersion.Relation.LOCAL_NEWER);
  yes(AppRelease.chooseNewest(app,old,latest)==latest);
  yes(AppRelease.chooseNewest(app,latest,old)==latest);
  yes(AppRelease.chooseNewest(app,null,latest)==latest);
  yes(AppRelease.abiScore("LapkiEva-1.1.15-arm64.apk",arm)==100);
  yes(AppRelease.abiScore("LapkiEva-1.1.15-arm64.apk",x86)==-1);
  yes(AppRelease.abiScore("LapkiEva-1.1.15-aarch64.apk",arm)<0);
  yes(AppRelease.abiScore("app-arm64-v8a.apk",arm)==100);
  yes(AppRelease.abiScore("app-arm64-v8a.apk",x86)==-1);
  yes(AppRelease.abiScore("app-universal.apk",x86)==20);
  var invalid=release(app,"v1.1.16","LapkiEva-1.1.16-arm64.apk");
  invalid.getJSONArray("assets").getJSONObject(0).put("digest","");
  yes(AppRelease.selectAndroidFromHistory(new JSONArray().put(invalid).put(v15),app,arm).tag().equals("v1.1.15"));
  yes(AppRelease.relation(app,"1.1.9","v1.1.15")==StableAppVersion.Relation.UPDATE);
  yes(AppRelease.relation(app,"1.1.15+custom","v1.1.15")==StableAppVersion.Relation.CURRENT);
  System.out.println("PASS "+n+" GitHub history/latest/ARM64/version checks");
 }
}
