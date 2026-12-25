package ru.nanospora.evabag;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.SystemClock;
import java.security.MessageDigest;
import java.util.*;

final class ExternalModelBroker {
 static final String AUTHORITY="ru.nanospora.evabag.external-models";
 static final String REQUEST="ru.nanospora.evabag.REQUEST_OPEN_MODEL_V1";
 static final ExternalGrantPolicy POLICY=new ExternalGrantPolicy(SystemClock::elapsedRealtime);
 static ExternalGrantPolicy.Identity identity(Context c,String pkg){
  if(pkg==null)return null;
  try{
   var pi=c.getPackageManager().getPackageInfo(pkg,PackageManager.GET_SIGNING_CERTIFICATES);
   if(pi.applicationInfo==null||pi.signingInfo==null)return null;
   String[] sameUid=c.getPackageManager().getPackagesForUid(pi.applicationInfo.uid);
   if(sameUid==null||sameUid.length!=1||!pkg.equals(sameUid[0]))return null;
   var signatures=pi.signingInfo.getApkContentsSigners();if(signatures==null||signatures.length==0)return null;
   var digests=new TreeSet<String>();
   for(var sig:signatures)digests.add(hex(MessageDigest.getInstance("SHA-256").digest(sig.toByteArray())));
   return new ExternalGrantPolicy.Identity(pkg,pi.applicationInfo.uid,String.join(",",digests),pi.firstInstallTime);
  }catch(Exception e){return null;}
 }
 private static String hex(byte[] b){var s=new StringBuilder();for(byte x:b)s.append(String.format(Locale.ROOT,"%02x",x&255));return s.toString();}
 static Uri uri(ExternalGrantPolicy.Grant g,String part){return new Uri.Builder().scheme("content").authority(AUTHORITY).appendPath("v1").appendPath(g.token()).appendPath(part).build();}
 static PersistentConsent consent(Context c,ExternalGrantPolicy.Identity id,String model,String generation){
  synchronized(POLICY){
   for(var row:consents(c))if(row.matches(id,model,generation))return row;
   return null;
  }
 }
 private static android.content.SharedPreferences prefs(Context c){return c.getSharedPreferences("external_model_consents_v1",Context.MODE_PRIVATE);}
 static List<PersistentConsent> consents(Context c){
  synchronized(POLICY){
   var list=new ArrayList<PersistentConsent>();
   for(var e:prefs(c).getAll().entrySet())if(e.getValue() instanceof String){
    var row=PersistentConsent.decode((String)e.getValue());
    if(row!=null&&row.key().equals(e.getKey()))list.add(row);
   }
   return list;
  }
 }
 static boolean remember(Context c,ExternalGrantPolicy.Identity id,String model,String generation){
  synchronized(POLICY){
   var row=PersistentConsent.create(id,model,generation);
   if(row==null)return false;
   if(consents(c).size()>=128&&consent(c,id,model,generation)==null)return false;
   return prefs(c).edit().putString(row.key(),row.encode()).commit();
  }
 }
 static boolean revokeConsent(Context c,PersistentConsent row){
  synchronized(POLICY){
   boolean saved=prefs(c).edit().remove(row.key()).commit();
   for(var grant:POLICY.list())if(row.matches(grant.identity(),grant.model(),grant.generation()))revoke(c,grant.token());
   return saved;
  }
 }
 static void revoke(Context c,String token){
  var g=POLICY.revoke(token);
  if(g!=null)for(String part:g.parts())try{c.revokeUriPermission(g.identity().packageName(),uri(g,part),Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(RuntimeException ignored){}
 }
}
