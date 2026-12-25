package ru.nanospora.evabag;

import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.Binder;
import android.os.ParcelFileDescriptor;
import java.io.*;

/** Private by default; Android's URI mechanism adds a per-recipient grant. */
public final class ExternalModelProvider extends ContentProvider {
 @Override public boolean onCreate(){return true;}
 @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
  if(!"r".equals(mode)||uri.getQuery()!=null||uri.getFragment()!=null||!ExternalModelBroker.AUTHORITY.equals(uri.getAuthority()))throw denied();
  var parts=uri.getPathSegments();
  if(parts.size()!=3||!"v1".equals(parts.get(0)))throw denied();
  Context context=requireContext();
  var identity=ExternalModelBroker.identity(context,getCallingPackage());
  if(identity==null||identity.uid()!=Binder.getCallingUid())throw denied();
  synchronized(ExternalModelBroker.POLICY){
  var g=ExternalModelBroker.POLICY.authorize(parts.get(1),identity,parts.get(2));
  if(g==null||!ExternalModelBroker.uri(g,parts.get(2)).equals(uri))throw denied();
  var pack=ModelCatalog.find(g.model());
  if(OpenModelPolicy.lookup(pack)==null||!ModelGenerations.key(pack).equals(g.generation()))throw denied();
  var store=new PackStore(context.getNoBackupFilesDir());
  if(!store.ready(pack))throw denied();
  ModelCatalog.Part part=null;for(var candidate:pack.parts())if(candidate.name().equals(parts.get(2)))part=candidate;
  if(part==null)throw denied();
  // Never follows a caller-supplied path. Existing already-open descriptors cannot be recalled.
  return ParcelFileDescriptor.open(store.file(pack,part),ParcelFileDescriptor.MODE_READ_ONLY);
  }
 }
 private static FileNotFoundException denied(){return new FileNotFoundException("Model grant unavailable");}
 @Override public String getType(Uri u){return "application/octet-stream";}
 @Override public Cursor query(Uri u,String[] p,String s,String[] a,String sort){throw new UnsupportedOperationException();}
 @Override public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
 @Override public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
 @Override public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
}
