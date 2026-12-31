package ru.nanospora.evabag.translation;
import android.content.*;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
public final class TranslationProvider extends ContentProvider {
 static final String CLIENT="ru.nanospora.fairykeyboard";
 static final String EXPECTED_CERT="3a37ea3125032361ce32634241611cc217f7b167369487be575abf166db62d24";
 static final String PERMISSION="ru.nanospora.evabag.permission.TRANSLATE";
 @Override public boolean onCreate(){return true;}
 private boolean authorized(){
  Context c=getContext();if(c==null)return false;int uid=Binder.getCallingUid();
  if(uid==android.os.Process.myUid())return true;
  if(!CLIENT.equals(getCallingPackage()))return false;
  if(c.checkCallingPermission(PERMISSION)!=PackageManager.PERMISSION_GRANTED)return false;
  PackageManager pm=c.getPackageManager();
  try{
   if(pm.getApplicationInfo(CLIENT,0).uid!=uid||pm.checkSignatures(c.getPackageName(),CLIENT)!=PackageManager.SIGNATURE_MATCH)return false;
   android.content.pm.PackageInfo info=pm.getPackageInfo(CLIENT,PackageManager.GET_SIGNING_CERTIFICATES);
   if(info.signingInfo==null||info.signingInfo.hasMultipleSigners())return false;
   android.content.pm.Signature[] signatures=info.signingInfo.getApkContentsSigners();if(signatures==null||signatures.length!=1)return false;
   byte[] digest=java.security.MessageDigest.getInstance("SHA-256").digest(signatures[0].toByteArray());StringBuilder hex=new StringBuilder();for(byte b:digest)hex.append(String.format(java.util.Locale.ROOT,"%02x",b&255));return EXPECTED_CERT.equals(hex.toString());
  }catch(Exception e){return false;}
 }
 @Override public Bundle call(String method,String arg,Bundle extras){
  long start=SystemClock.elapsedRealtime();if(!authorized())throw new SecurityException("Caller not permitted");
  if(!DeviceSupport.supported(getContext()))return Engine.error("unsupported_device");
  final long token=Binder.clearCallingIdentity();
  try{
   Engine e;try{e=Engine.get(getContext());}catch(RuntimeException ex){return Engine.error("sdk_initialization_failed");}Bundle b=extras==null?Bundle.EMPTY:extras;
   switch(method){case "capabilities":case "status":return e.status();
    case "download":return e.download(b.getBoolean("wifi_only",false));
    case "cancel":return e.cancel();
    case "delete":return e.delete(b.getBoolean("confirmed",false));
    case "translate":Bundle result=e.translate(b.getString("text"),b.getString("source"),b.getString("target"));if(result.getBoolean("ok"))result.putLong("service_ms",SystemClock.elapsedRealtime()-start);return result;
    default:return Engine.error("unsupported_method");}
  }finally{Binder.restoreCallingIdentity(token);}
 }
 private UnsupportedOperationException denied(){return new UnsupportedOperationException("Use approved calls");}
 @Override public Cursor query(Uri u,String[] p,String s,String[] a,String o){throw denied();}
 @Override public String getType(Uri u){throw denied();}
 @Override public Uri insert(Uri u,ContentValues v){throw denied();}
 @Override public int delete(Uri u,String s,String[] a){throw denied();}
 @Override public int update(Uri u,ContentValues v,String s,String[] a){throw denied();}
}