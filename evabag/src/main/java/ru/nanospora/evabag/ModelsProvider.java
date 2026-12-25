package ru.nanospora.evabag;

import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import java.io.*;
import java.util.ArrayList;
import java.util.Set;

public final class ModelsProvider extends ContentProvider {
 private static final String SHADOW_DESK="ru.nanospora.evainbox";
 private static final Set<String> CLIENTS=Set.of(SHADOW_DESK,"ru.nanospora.fairykeyboard","ru.nanospora.evashadow2","ru.nanospora.evashadow.notebook");
 private record Lease(int uid,String client,ModelCatalog.Pack pack,boolean validation,long expires){}
 private final java.util.Map<String,Lease> leases=new java.util.HashMap<>();
 private String client(){return String.valueOf(getCallingPackage());}
 private synchronized String lease(ModelCatalog.Pack p,boolean validation){
  long now=android.os.SystemClock.elapsedRealtime();
  leases.entrySet().removeIf(row->row.getValue().expires()<=now);
  if(leases.size()>=64)return null;
  String token=java.util.UUID.randomUUID().toString();
  leases.put(token,new Lease(Binder.getCallingUid(),client(),p,validation,now+120_000));
  return token;
 }
 private synchronized Lease getLease(String token,boolean consume){
  Lease l=token==null?null:leases.get(token);
  if(l==null||l.uid()!=Binder.getCallingUid()||!l.client().equals(client())||l.expires()<=android.os.SystemClock.elapsedRealtime())return null;
  if(consume)leases.remove(token);
  return l;
 }
 private boolean clientMayRead(ModelCatalog.Pack p){
  return p.itSpeech()?"ru.nanospora.fairykeyboard".equals(client()):SHADOW_DESK.equals(client())==p.embeddings();
 }
 private boolean verifiedForLease(ModelCatalog.Pack p,PackStore store){
  if(!store.ready(p))return false;
  if(!p.itSpeech())return true;
  try{return store.verified(p,()->false);}catch(IOException e){return false;}
 }
 private Bundle generationCall(Context ctx,String method,String arg,Bundle extras){
  var generations=new ModelGenerations(ctx.getNoBackupFilesDir());
  var result=new Bundle();
  if("confirm_runtime_validation_v2".equals(method)){
   if(extras!=null&&!extras.isEmpty())return result;
   Lease l=getLease(arg,true);
   if(l==null||!l.validation())return result;
   try{result.putBoolean("activated",generations.approveValidated(l.pack().id(),ModelGenerations.key(l.pack()),client()));}
   catch(IOException ignored){result.putBoolean("activated",false);}
   return result;
  }
  boolean validation="begin_staged_validation_v2".equals(method);
  if(!validation&&!"acquire_model_v2".equals(method))return result;
  var p=ModelCatalog.find(arg);
  if(p==null||!clientMayRead(p))return result;
  String key=generations.active(p);
  if(validation){
   if(extras==null||extras.size()!=1)return result;
   key=extras.getString("generation","");
   var c=generations.approved(arg,key);
   if(c==null||!c.validatorPackage().equals(client()))return result;
  }else if(extras!=null&&!extras.isEmpty())return result;
  var exact=generations.exact(arg,key);
  if(exact==null||!verifiedForLease(exact,generations.files(exact)))return result;
  String token=lease(exact,validation);
  if(token==null)return result;
  result.putString("token",token);
  result.putString("generation",key);
  var names=new ArrayList<String>();var hashes=new ArrayList<String>();long[] sizes=new long[exact.parts().size()];
  int i=0;for(var part:exact.parts()){names.add(part.name());hashes.add(part.sha());sizes[i++]=part.length();}
  result.putStringArrayList("names",names);result.putStringArrayList("sha256",hashes);result.putLongArray("sizes",sizes);
  return result;
 }
 @Override public boolean onCreate(){return true;}
 private Context requireVerifiedClient(){
  Context ctx=requireContext();
  int uid=Binder.getCallingUid();
  if(uid!=android.os.Process.myUid()
       && (!CLIENTS.contains(String.valueOf(getCallingPackage()))
           ||ctx.getPackageManager().checkSignatures(uid,android.os.Process.myUid())!=PackageManager.SIGNATURE_MATCH))
   throw new SecurityException("Only verified Eva apps may read model files");
  return ctx;
 }
 @Override public Bundle call(String method,String arg,Bundle extras){
  Context ctx=requireVerifiedClient();
  if(method!=null&&method.endsWith("_v2"))return generationCall(ctx,method,arg,extras);
  if(SHADOW_DESK.equals(getCallingPackage())&&!"list_ready_embeddings_v1".equals(method))return Bundle.EMPTY;
  if(arg!=null||(extras!=null&&!extras.isEmpty()))return Bundle.EMPTY;
  var store=new PackStore(ctx.getNoBackupFilesDir());
  var ready=new ArrayList<String>();
  for(var p:ModelCatalog.all){
   boolean matches=switch(method){
    case "list_ready_speech_v1" -> p.speech()&&!p.itSpeech();
    case "list_ready_it_speech_v1" -> p.itSpeech()&&clientMayRead(p);
    case "list_ready_llm_v1" -> !p.speech()&&!p.embeddings();
    case "list_ready_embeddings_v1" -> p.embeddings();
    default -> false;
   };
   if(matches&&store.ready(p))ready.add(p.id());
  }
  var result=new Bundle();
  result.putStringArrayList("ready_ids",ready);
  return result;
 }
 @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
  Context ctx=requireVerifiedClient();
  var path=uri.getPathSegments();
  if("r".equals(mode)&&path.size()==3&&path.get(0).equals("v2")&&uri.getQuery()==null&&uri.getFragment()==null){
   Lease l=getLease(path.get(1),false);
   if(l==null||!clientMayRead(l.pack()))throw new FileNotFoundException("Model generation unavailable");
   var files=new ModelGenerations(ctx.getNoBackupFilesDir()).files(l.pack());
   if(files.ready(l.pack()))for(var part:l.pack().parts())if(part.name().equals(path.get(2)))return ParcelFileDescriptor.open(files.file(l.pack(),part),ParcelFileDescriptor.MODE_READ_ONLY);
   throw new FileNotFoundException("Model component not found");
  }
  if(!"r".equals(mode)||path.size()!=3||!path.get(0).equals("v1")||uri.getQuery()!=null||uri.getFragment()!=null)
   throw new FileNotFoundException("Model not found");
  var p=ModelCatalog.find(path.get(1));
  var store=new PackStore(ctx.getNoBackupFilesDir());
  if(p==null||(p.itSpeech()&&!clientMayRead(p))||(SHADOW_DESK.equals(getCallingPackage())&&!p.embeddings())||!verifiedForLease(p,store))throw new FileNotFoundException("Model not installed");
  for(var part:p.parts())if(part.name().equals(path.get(2)))return ParcelFileDescriptor.open(store.file(p,part),ParcelFileDescriptor.MODE_READ_ONLY);
  throw new FileNotFoundException("Model component not found");
 }
 @Override public String getType(Uri uri){return "application/octet-stream";}
 @Override public Cursor query(Uri u,String[] p,String s,String[] a,String sort){throw new UnsupportedOperationException();}
 @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
 @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
 @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
}
