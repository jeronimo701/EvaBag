package ru.nanospora.evabag;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.CancellationException;
import java.util.function.*;
import javax.net.ssl.HttpsURLConnection;
import org.apache.commons.compress.archivers.tar.*;
import org.apache.commons.compress.compressors.bzip2.*;

final class PackStore {
 private final File root;
 PackStore(File storage){root=new File(storage,"shared-models-v1");}
 File dir(ModelCatalog.Pack p){return new File(root,p.id()+"-"+p.sha().substring(0,12));}
 File file(ModelCatalog.Pack p,ModelCatalog.Part part){return new File(dir(p),part.name());}
 boolean ready(ModelCatalog.Pack p){
  for(var part:p.parts()){var f=file(p,part); if(!f.isFile()||f.length()!=part.length())return false;}
  return true;
 }
 private static void cancel(BooleanSupplier stop){if(stop.getAsBoolean())throw new CancellationException();}
 static boolean allowed(URL u){
  String h=u.getHost().toLowerCase(Locale.ROOT);
  return u.getProtocol().equals("https")&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)
      &&(h.equals("github.com")||h.equals("release-assets.githubusercontent.com")||h.equals("objects.githubusercontent.com")
       ||h.equals("huggingface.co")||h.endsWith(".huggingface.co")||h.endsWith(".hf.co"));
 }
 private static HttpsURLConnection connect(URI uri,BooleanSupplier stop)throws IOException{
  URL url=uri.toURL();
  for(int i=0;i<7;i++){
   cancel(stop);if(!allowed(url))throw new IOException("Недопустимый адрес загрузки");
   var c=(HttpsURLConnection)url.openConnection();
   c.setConnectTimeout(15000);c.setReadTimeout(15000);c.setInstanceFollowRedirects(false);c.setRequestProperty("Accept-Encoding","identity");
   try {
    int status=c.getResponseCode();if(status==200)return c;
    String target=c.getHeaderField("Location");
    if((status!=301&&status!=302&&status!=303&&status!=307&&status!=308)||target==null||target.length()>8192)
     throw new IOException("Сервер загрузки: HTTP "+status);
    url=new URL(url,target);
   } catch(IOException|RuntimeException e){c.disconnect();throw e;}
   c.disconnect();
  }
  throw new IOException("Слишком много перенаправлений");
 }
 synchronized void download(ModelCatalog.Pack p,BooleanSupplier stop,IntConsumer percent)throws IOException{
  if(ready(p))return;
  if(!root.isDirectory()&&!root.mkdirs())throw new IOException("Не удалось открыть хранилище");
  long need=p.bytes()+(p.speech()?p.installedBytes():0)+32L*1024*1024;
  if(root.getUsableSpace()<need)throw new IOException("Не хватает свободного места");
  Path stage=Files.createTempDirectory(root.toPath(),".part-"); File archive=new File(stage.toFile(),"verified.tar.bz2");
  try {
   var c=connect(p.url(),stop);
   try(var in=c.getInputStream()){
    File dest=p.speech()?archive:new File(stage.toFile(),p.parts().get(0).name());
    copyVerified(in,dest,p.bytes(),p.sha(),stop,v->percent.accept(p.speech()?v*9/10:v),true);
   } finally {c.disconnect();}
   cancel(stop);
   if(p.speech()){percent.accept(91);unpack(archive,stage,p,stop);Files.delete(archive.toPath());}
   cancel(stop);
   if(!ready(p))Files.move(stage,dir(p).toPath(),StandardCopyOption.ATOMIC_MOVE);
   percent.accept(100);
  } finally {
   Files.deleteIfExists(archive.toPath());
   for(var part:p.parts())Files.deleteIfExists(stage.resolve(part.name()));
   Files.deleteIfExists(stage);
  }
 }
 static void unpack(File archive,Path stage,ModelCatalog.Pack p,BooleanSupplier stop)throws IOException{
  var parts=new HashMap<String,ModelCatalog.Part>(); for(var n:p.parts())parts.put(n.name(),n);
  try(var stream=new TarArchiveInputStream(new BZip2CompressorInputStream(new BufferedInputStream(new FileInputStream(archive))))){
   for(TarArchiveEntry entry;(entry=stream.getNextEntry())!=null;){
    cancel(stop);
    String name=entry.getName();
    int slash=name.lastIndexOf('/'); String base=name.substring(slash+1);
    var part=parts.get(base);if(part==null)continue;
    if(!entry.isFile()||entry.isSymbolicLink()||entry.isLink()||entry.getSize()!=part.length())
     throw new IOException("Повреждён компонент модели");
    copyVerified(stream,stage.resolve(part.name()).toFile(),part.length(),part.sha(),stop,v->{},false);
    parts.remove(base);
    if(parts.isEmpty())break;
   }
  }
  if(!parts.isEmpty())throw new IOException("В архиве нет всех компонентов");
 }
 static void copyVerified(InputStream in,File out,long expected,String sha,BooleanSupplier stop,IntConsumer percent,boolean strictEnd)throws IOException{
  MessageDigest md;
  try{md=MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
  long total=0; int last=-1;
  try(var sink=new FileOutputStream(out)){
   byte[] block=new byte[128*1024];
   while(total<expected){
    cancel(stop); int n=in.read(block,0,(int)Math.min(block.length,expected-total)); if(n<0)break;if(n==0)continue;
    total+=n;md.update(block,0,n);sink.write(block,0,n);
    int q=(int)(total*100/expected);if(q!=last){last=q;percent.accept(q);}
   }
   if(total!=expected||(strictEnd&&in.read()!=-1)||!sha.equals(hex(md.digest())))
    throw new IOException("Не совпал размер или SHA-256");
   sink.getFD().sync();
  }
 }
 private static String hex(byte[] data){
  char[] hex="0123456789abcdef".toCharArray();StringBuilder s=new StringBuilder(data.length*2);
  for(byte b:data){s.append(hex[(b&255)>>4]).append(hex[b&15]);}return s.toString();
 }
}
