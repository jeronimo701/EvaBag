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
 boolean verified(ModelCatalog.Pack pack,BooleanSupplier stop)throws IOException{
  if(!ready(pack))return false;
  for(var part:pack.parts())if(!matches(file(pack,part),part,stop))return false;
  return true;
 }
 private static void cancel(BooleanSupplier stop){if(stop.getAsBoolean())throw new CancellationException();}
 static boolean allowed(URL u){
  String h=u.getHost().toLowerCase(Locale.ROOT);
  return u.getProtocol().equals("https")&&u.getUserInfo()==null&&(u.getPort()==-1||u.getPort()==443)
      &&(h.equals("github.com")||h.equals("release-assets.githubusercontent.com")||h.equals("objects.githubusercontent.com")
       ||(h.equals("raw.githubusercontent.com")&&u.toExternalForm().equals(ModelCatalog.IT_DECODER_URL))
       ||h.equals("huggingface.co")||h.endsWith(".huggingface.co")||h.endsWith(".hf.co"));
 }
 private static HttpsURLConnection connect(URI uri,BooleanSupplier stop)throws IOException{
  return connect(uri,stop,0,0);
 }
 private static HttpsURLConnection connect(URI uri,BooleanSupplier stop,long offset,long length)throws IOException{
  URL url=uri.toURL();
  for(int i=0;i<7;i++){
   cancel(stop);if(!allowed(url))throw new IOException("Недопустимый адрес загрузки");
   var c=(HttpsURLConnection)url.openConnection();
   c.setConnectTimeout(15000);c.setReadTimeout(15000);c.setInstanceFollowRedirects(false);c.setRequestProperty("Accept-Encoding","identity");
   if(offset>0)c.setRequestProperty("Range","bytes="+offset+"-");
   try {
    int status=c.getResponseCode();if(status==200)return c;
    if(status==206&&offset>0){
     if(!validContentRange(c.getHeaderField("Content-Range"),offset,length))
      throw new IOException("Сервер вернул неверный диапазон загрузки");
     return c;
    }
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
  if(ready(p)&&(!p.itSpeech()||verified(p,stop))){percent.accept(100);return;}
  if(!root.isDirectory()&&!root.mkdirs())throw new IOException("Не удалось открыть хранилище");
  if(p.directParts()){downloadParts(p,stop,percent);return;}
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
 static boolean validContentRange(String value,long offset,long length){
  return ("bytes "+offset+"-"+(length-1)+"/"+length).equals(value);
 }
 static boolean validPinnedRange(int code,String value,long start,long end,long total){
  return code==206&&start>=0&&end>=start&&end<total&&("bytes "+start+"-"+end+"/"+total).equals(value);
 }
 private static HttpsURLConnection connectPinnedRange(ModelCatalog.Source source,long start,BooleanSupplier stop)throws IOException{
  if(!source.ranged()||start<source.start()||start>source.end())throw new IOException("Недопустимый диапазон модели");
  URL url=source.url().toURL();
  for(int i=0;i<7;i++){
   cancel(stop);if(!allowed(url))throw new IOException("Недопустимый адрес загрузки");
   var c=(HttpsURLConnection)url.openConnection();
   c.setConnectTimeout(15000);c.setReadTimeout(15000);c.setInstanceFollowRedirects(false);
   c.setRequestProperty("Accept-Encoding","identity");c.setRequestProperty("Range","bytes="+start+"-"+source.end());
   try{
    int status=c.getResponseCode();
    if(validPinnedRange(status,c.getHeaderField("Content-Range"),start,source.end(),source.containerBytes()))return c;
    String target=c.getHeaderField("Location");
    if((status!=301&&status!=302&&status!=303&&status!=307&&status!=308)||target==null||target.length()>8192)
     throw new IOException("Источник не вернул точный диапазон модели (HTTP "+status+"); APK целиком не загружается");
    url=new URL(url,target);
   }catch(IOException|RuntimeException e){c.disconnect();throw e;}
   c.disconnect();
  }
  throw new IOException("Слишком много перенаправлений");
 }
 static byte[] inflatePinnedTokenizer(byte[] packed,int expected)throws IOException{
  // Only a small pinned tokenizer is deflated. Never inflate an arbitrary APK/large stream.
  if(expected<=0||expected>65536||packed.length==0||packed.length>65536)throw new IOException("Недопустимый размер токенизатора");
  var inflater=new java.util.zip.Inflater(true);
  byte[] out=new byte[expected+1];int n=0;
  try{
   inflater.setInput(packed);
   while(!inflater.finished()&&n<out.length){
    int count=inflater.inflate(out,n,out.length-n);n+=count;
    if(count==0&&!inflater.finished())throw new IOException("Повреждённый токенизатор");
   }
   if(!inflater.finished()||n!=expected||inflater.getRemaining()!=0)throw new IOException("Не совпал размер токенизатора");
   return Arrays.copyOf(out,n);
  }catch(java.util.zip.DataFormatException e){throw new IOException("Повреждённый токенизатор",e);}
  finally{inflater.end();}
 }
 private static void fetchPinnedPart(ModelCatalog.Part part,File dest,long offset,BooleanSupplier stop,IntConsumer progress)throws IOException{
  var source=part.source();
  if(source==null||!source.ranged())throw new IOException("Не закреплён диапазон файла");
  if(source.deflated()){
   var c=connectPinnedRange(source,source.start(),stop);
   try(var in=c.getInputStream()){
    if(source.transferBytes()<=0||source.transferBytes()>65536)throw new IOException("Недопустимый размер диапазона");
    int size=(int)source.transferBytes();
    // Bound compressed bytes and ensure no trailing bytes.
    var packed=in.readNBytes(size);
    if(packed.length!=size||in.read()!=-1)throw new EOFException("Не совпал размер диапазона");
    cancel(stop);
    byte[] bytes=inflatePinnedTokenizer(packed,Math.toIntExact(part.length()));
    copyVerified(new ByteArrayInputStream(bytes),dest,part.length(),part.sha(),stop,progress,true);
   }finally{c.disconnect();}
  }else{
   var c=connectPinnedRange(source,source.start()+offset,stop);
   try(var in=c.getInputStream()){
    copyVerified(in,dest,part.length(),part.sha(),stop,progress,true,offset);
   }finally{c.disconnect();}
  }
 }
 private Path partialDir(ModelCatalog.Pack p){return root.toPath().resolve(".resume-"+dir(p).getName());}
 boolean hasPartial(ModelCatalog.Pack p){
  return p.parts().stream().anyMatch(part->partialDir(p).resolve(part.name()).toFile().length()>0);
 }
 private void downloadParts(ModelCatalog.Pack p,BooleanSupplier stop,IntConsumer percent)throws IOException{
  Path stage=partialDir(p);
  Files.createDirectories(stage);
  long need=32L*1024*1024;
  for(var part:p.parts()){
   long present=stage.resolve(part.name()).toFile().length();
   need+=part.length()-(present<=part.length()?present:0);
  }
  if(root.getUsableSpace()<need)throw new IOException("Не хватает свободного места");
  long done=0;
  for(var part:p.parts()){
   cancel(stop);
   File dest=stage.resolve(part.name()).toFile();
   long previous=done;
   IntConsumer progress=b->percent.accept((int)Math.min(99,(previous+b*(double)part.length()/100)*100/p.bytes()));
   long offset=dest.length();
   if(offset>part.length()){Files.delete(dest.toPath());offset=0;}
   if(offset==part.length()&&!matches(dest,part,stop)){Files.delete(dest.toPath());offset=0;}
   if(offset==0&&p.itSpeech()){
    // A repair can reuse correctly hashed existing components, including the large encoder.
    File existing=file(p,part);
    if(existing.isFile()&&existing.length()==part.length()){
     try(var in=new FileInputStream(existing)){
      copyVerified(in,dest,part.length(),part.sha(),stop,progress,true);
      offset=part.length();
     }catch(VerificationException damaged){Files.deleteIfExists(dest.toPath());}
    }
   }
   if(offset<part.length()&&part.source()!=null&&part.source().deflated()&&offset>0){
    Files.deleteIfExists(dest.toPath());offset=0; // raw DEFLATE is not resumable mid-stream
   }
   if(offset<part.length()&&part.source()!=null&&part.source().ranged()){
    try{fetchPinnedPart(part,dest,offset,stop,progress);}
    catch(VerificationException e){Files.deleteIfExists(dest.toPath());throw e;}
   }else if(offset<part.length()){
    var c=connect(p.partUrl(part),stop,offset,part.length());
    try(var in=c.getInputStream()){
     long start=c.getResponseCode()==206?offset:0;
     progress.accept((int)(start*100/part.length()));
     try{copyVerified(in,dest,part.length(),part.sha(),stop,progress,true,start);}
     catch(VerificationException e){Files.deleteIfExists(dest.toPath());throw e;}
    } finally {c.disconnect();}
   }
   done+=part.length();
   progress.accept(100);
  }
  cancel(stop);
  // Only private, application-owned files in this specific pack can be replaced.
  if(dir(p).isDirectory()&&(!ready(p)||(p.itSpeech()&&!verified(p,stop)))){
   for(var part:p.parts())Files.deleteIfExists(file(p,part).toPath());
   Files.delete(dir(p).toPath());
  }
  Files.move(stage,dir(p).toPath(),StandardCopyOption.ATOMIC_MOVE);
  percent.accept(100);
 }
 private static MessageDigest digest(){
  try{return MessageDigest.getInstance("SHA-256");}
  catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
 }
 private static boolean matches(File file,ModelCatalog.Part part,BooleanSupplier stop)throws IOException{
  var md=digest();
  digestPrefix(file,part.length(),md,stop);
  return part.sha().equals(hex(md.digest()));
 }
 private static void digestPrefix(File file,long size,MessageDigest md,BooleanSupplier stop)throws IOException{
  try(var in=new BufferedInputStream(new FileInputStream(file))){
   byte[] buffer=new byte[128*1024];
   while(size>0){
    cancel(stop);int n=in.read(buffer,0,(int)Math.min(size,buffer.length));
    if(n<0)throw new EOFException("Неполный файл модели");
    md.update(buffer,0,n);size-=n;
   }
  }
 }
 private static class VerificationException extends IOException{
  VerificationException(){super("Не совпал размер или SHA-256");}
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
  copyVerified(in,out,expected,sha,stop,percent,strictEnd,0);
 }
 static void copyVerified(InputStream in,File out,long expected,String sha,BooleanSupplier stop,IntConsumer percent,boolean strictEnd,long start)throws IOException{
  var md=digest();
  if(start>0)digestPrefix(out,start,md,stop);
  long total=start; int last=-1;
  try(var sink=new FileOutputStream(out,start>0)){
   byte[] block=new byte[128*1024];
   while(total<expected){
    cancel(stop); int n=in.read(block,0,(int)Math.min(block.length,expected-total)); if(n<0)break;if(n==0)continue;
    total+=n;md.update(block,0,n);sink.write(block,0,n);
    int q=(int)(total*100/expected);if(q!=last){last=q;percent.accept(q);}
   }
   if(total!=expected)throw new EOFException("Загрузка прервалась. Попробуй ещё раз");
   if((strictEnd&&in.read()!=-1)||!sha.equals(hex(md.digest())))throw new VerificationException();
   sink.getFD().sync();
  }
 }
 private static String hex(byte[] data){
  char[] hex="0123456789abcdef".toCharArray();StringBuilder s=new StringBuilder(data.length*2);
  for(byte b:data){s.append(hex[(b&255)>>4]).append(hex[b&15]);}return s.toString();
 }
}
