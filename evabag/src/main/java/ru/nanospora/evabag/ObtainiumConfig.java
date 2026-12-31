package ru.nanospora.evabag;
import org.json.JSONObject;

/** A confirmed import in Obtainium, never a background installation or update. */
final class ObtainiumConfig {
 private ObtainiumConfig(){}
 static String filtered(AppCatalog.App app)throws Exception{
  String filter=AppCatalog.obtainiumApkRegex(app);
  if(filter==null||!app.canTrack())return null;
  JSONObject options=new JSONObject()
    .put("includePrereleases",false).put("includeDrafts",false)
    .put("fallbackToOlderReleases",true).put("apkFilterRegEx",filter)
    .put("invertAPKFilter",false).put("autoApkFilterByArch",true)
    .put("versionExtractionRegEx","[0-9]+\\.[0-9]+\\.[0-9]+");
  return new JSONObject().put("id",app.packageName()).put("url",app.repositoryPage())
    .put("author",app.owner()).put("name",app.name()).put("preferredApkIndex",-1)
    .put("allowIdChange",false).put("additionalSettings",options.toString()).toString();
 }
}
