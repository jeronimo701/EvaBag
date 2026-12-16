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
  if(SHADOW_DESK.equals(getCallingPackage())&&!"list_ready_embeddings_v1".equals(method))return Bundle.EMPTY;
  if(arg!=null||(extras!=null&&!extras.isEmpty()))return Bundle.EMPTY;
  var store=new PackStore(ctx.getNoBackupFilesDir());
  var ready=new ArrayList<String>();
  for(var p:ModelCatalog.all){
   boolean matches=switch(method){
    case "list_ready_speech_v1" -> p.speech();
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
  if(!"r".equals(mode)||path.size()!=3||!path.get(0).equals("v1")||uri.getQuery()!=null||uri.getFragment()!=null)
   throw new FileNotFoundException("Model not found");
  var p=ModelCatalog.find(path.get(1));
  var store=new PackStore(ctx.getNoBackupFilesDir());
  if(p==null||(SHADOW_DESK.equals(getCallingPackage())&&!p.embeddings())||!store.ready(p))throw new FileNotFoundException("Model not installed");
  for(var part:p.parts())if(part.name().equals(path.get(2)))return ParcelFileDescriptor.open(store.file(p,part),ParcelFileDescriptor.MODE_READ_ONLY);
  throw new FileNotFoundException("Model component not found");
 }
 @Override public String getType(Uri uri){return "application/octet-stream";}
 @Override public Cursor query(Uri u,String[] p,String s,String[] a,String sort){throw new UnsupportedOperationException();}
 @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
 @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
 @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
}
