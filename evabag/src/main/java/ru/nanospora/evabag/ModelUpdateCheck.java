package ru.nanospora.evabag;

import org.json.*;
import java.io.*;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;

/** Fetches metadata only. Observed upstream revisions can never become installable here. */
final class ModelUpdateCheck {
 static final int LIMIT=2*1024*1024;
 enum State { SAME, PINNED_ARCHIVE, PINNED_COMPONENTS, NEW_BYTES, UNCONFIRMED }
 record Source(String repo,String revision){}
 record Result(State state,String revision){}
 record Asset(String owner,String repo,String tag,String file){}
 static Asset asset(URI uri){
  if(!"https".equals(uri.getScheme())||!"github.com".equals(uri.getHost())||uri.getPort()!=-1||uri.getUserInfo()!=null||uri.getQuery()!=null||uri.getFragment()!=null)return null;
  String[] p=uri.getRawPath().split("/");
  if(p.length!=7||!p[3].equals("releases")||!p[4].equals("download"))return null;
  for(int i:new int[]{1,2,5,6})if(!p[i].matches("[A-Za-z0-9][A-Za-z0-9_.-]{0,180}")||p[i].equals(".."))return null;
  return new Asset(p[1],p[2],p[5],p[6]);
 }
 static Result verifyArchive(ModelCatalog.Pack p,Asset a,JSONObject json){
  if(!a.tag().equals(json.optString("tag_name"))||json.optBoolean("draft",true))return new Result(State.UNCONFIRMED,"");
  JSONArray files=json.optJSONArray("assets");
  if(files==null)return new Result(State.UNCONFIRMED,"");
  JSONObject match=null;
  for(int i=0;i<files.length();i++){
   JSONObject f=files.optJSONObject(i);
   if(f!=null&&a.file().equals(f.optString("name"))){
    if(match!=null)return new Result(State.UNCONFIRMED,"");
    match=f;
   }
  }
  boolean verified=match!=null&&p.url().toString().equals(match.optString("browser_download_url"))&&p.bytes()==match.optLong("size",-1)
    &&("sha256:"+p.sha()).equals(match.optString("digest"));
  return new Result(verified?State.PINNED_ARCHIVE:State.UNCONFIRMED,"");
 }

 static Result verifyRnntSource(JSONObject json){
  var p=ModelCatalog.find(ModelCatalog.RNNT_ID);
  var a=asset(p.url());
  var manifest=new ModelCatalog.Pack(p.id(),p.label(),p.summary(),p.url(),ModelCatalog.IT_APK_BYTES,ModelCatalog.IT_APK_SHA,p.parts(),true);
  return new Result(verifyArchive(manifest,a,json).state()==State.PINNED_ARCHIVE?State.PINNED_COMPONENTS:State.UNCONFIRMED,"");
 }
 static Result verifyDevSource(JSONObject json){
  var p=ModelCatalog.find(ModelCatalog.IT_ID);
  boolean ok=ModelCatalog.IT_DECODER_BLOB.equals(json.optString("sha"))&&p.bytes()==json.optLong("size",-1)&&ModelCatalog.IT_DECODER_URL.equals(json.optString("download_url"))&&"file".equals(json.optString("type"));
  return new Result(ok?State.PINNED_COMPONENTS:State.UNCONFIRMED,"");
 }
 static Source source(URI uri){
  if(!"https".equals(uri.getScheme())||!"huggingface.co".equals(uri.getHost())||uri.getPort()!=-1||uri.getUserInfo()!=null)return null;
  String[] p=uri.getRawPath().split("/");
  if(p.length<5||!p[1].matches("[A-Za-z0-9_.-]+")||!p[2].matches("[A-Za-z0-9_.-]+")||p[1].equals(".")||p[1].equals("..")||p[2].equals(".")||p[2].equals("..")||!p[3].equals("resolve")||!p[4].matches("[a-f0-9]{40}"))return null;
  return new Source(p[1]+"/"+p[2],p[4]);
 }
 static Result evaluate(ModelCatalog.Pack pack,Source source,JSONObject doc)throws JSONException{
  String revision=doc.optString("sha");
  if(!source.repo().equalsIgnoreCase(doc.optString("id"))||!revision.matches("[a-f0-9]{40}"))return new Result(State.UNCONFIRMED,"");
  JSONArray files=doc.optJSONArray("siblings");
  if(files==null)return new Result(State.UNCONFIRMED,revision);
  var found=new HashMap<String,JSONObject>();
  for(int i=0;i<files.length();i++){
   JSONObject row=files.optJSONObject(i);
   if(row!=null&&found.put(row.optString("rfilename"),row)!=null)return new Result(State.UNCONFIRMED,revision);
  }
  boolean changed=false;
  for(var part:pack.parts()){
   JSONObject file=found.get(part.name());
   JSONObject lfs=file==null?null:file.optJSONObject("lfs");
   if(lfs==null)return new Result(State.UNCONFIRMED,revision);
   String sha=lfs.optString("sha256");
   long size=lfs.optLong("size",-1);
   if(!sha.matches("[a-f0-9]{64}")||size<=0)return new Result(State.UNCONFIRMED,revision);
   if(!sha.equals(part.sha())||size!=part.length())changed=true;
  }
  return new Result(changed?(revision.equals(source.revision())?State.UNCONFIRMED:State.NEW_BYTES):State.SAME,revision);
 }
 static Result check(ModelCatalog.Pack pack)throws IOException,JSONException{
  if(pack.rnntBase())return verifyRnntSource(fetch("https://api.github.com/repos/amidexe/govorun-lite/releases/tags/v2.2.112"));
  if(pack.itAddon())return verifyDevSource(fetch("https://api.github.com/repos/Realmagnum/govorun-lite/contents/android/scripts/gigaam-dev/decoder.onnx?ref=169064c82fdb296b634eeef78913e2e2145711a5"));
  Source source=source(pack.url());
  if(source!=null)return evaluate(pack,source,fetch("https://huggingface.co/api/models/"+source.repo()+"?blobs=true"));
  Asset a=asset(pack.url());
  if(a!=null)return verifyArchive(pack,a,fetch("https://api.github.com/repos/"+a.owner()+"/"+a.repo()+"/releases/tags/"+a.tag()));
  return new Result(State.UNCONFIRMED,"");
 }
 private static JSONObject fetch(String address)throws IOException,JSONException{
  var url=URI.create(address).toURL();
  var c=(HttpsURLConnection)url.openConnection();
  c.setConnectTimeout(5000);c.setReadTimeout(5000);c.setInstanceFollowRedirects(false);
  c.setRequestProperty("Accept","application/json");
  c.setRequestProperty("User-Agent","EvaBag-Model-Metadata/1.0");
  c.setRequestProperty("Accept-Encoding","identity");
  try {
   if(c.getResponseCode()!=200)throw new IOException("Сервер моделей недоступен");
   int length=c.getContentLength();
   if(length>LIMIT)throw new IOException("Слишком большой ответ");
   byte[] data;
   try(var in=c.getInputStream(); var out=new ByteArrayOutputStream()){
    long deadline=System.nanoTime()+8_000_000_000L;
    byte[] buf=new byte[8192];
    for(int n;(n=in.read(buf))!=-1;){
     if(System.nanoTime()>deadline||out.size()+n>LIMIT)throw new IOException("Слишком долгий или большой ответ");
     out.write(buf,0,n);
    }
    data=out.toByteArray();
   }
   return new JSONObject(new String(data,StandardCharsets.UTF_8));
  } finally {c.disconnect();}
 }
}
