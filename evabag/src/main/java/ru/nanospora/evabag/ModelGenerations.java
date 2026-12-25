package ru.nanospora.evabag;

import java.io.*;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.function.*;

/** Private generation store; observations from ModelUpdateCheck are never inputs. */
final class ModelGenerations {
 record Candidate(ModelCatalog.Pack pack,String officialRevision,String validatorPackage){}
 // Add only independently pinned and license-reviewed official releases with known
 // reader/runtime contract. The published baseline is not a new candidate.
 private static final List<Candidate> APPROVED=List.of();
 private static final Object COMMIT=new Object();
 private final File storage;
 private final List<Candidate> candidates;
 ModelGenerations(File storage){this(storage,APPROVED);}
 ModelGenerations(File storage,List<Candidate> exact){this.storage=storage;this.candidates=List.copyOf(exact);}

 static String key(ModelCatalog.Pack p){
  try{
   var d=MessageDigest.getInstance("SHA-256");
   Consumer<String> write=s->{d.update(s.getBytes(StandardCharsets.UTF_8));d.update((byte)0);};
   write.accept(p.id());write.accept(p.url().toString());write.accept(p.sha());
   for(var part:p.parts()){
    write.accept(part.name());write.accept(Long.toString(part.length()));write.accept(part.sha());
    if(part.source()!=null){
     var s=part.source();write.accept(s.url().toString());write.accept(Long.toString(s.start()));
     write.accept(Long.toString(s.transferBytes()));write.accept(Long.toString(s.containerBytes()));write.accept(Boolean.toString(s.deflated()));
    }
   }
   var out=new StringBuilder();
   for(byte b:d.digest())out.append(String.format(Locale.ROOT,"%02x",b&255));
   return out.toString();
  } catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
 }
 private File generation(String id){return new File(new File(storage,"model-generations-v2"),id);}
 private PackStore stageStore(ModelCatalog.Pack p){return new PackStore(generation(key(p)));}
 Candidate approved(String id,String generation){
  for(var c:candidates)if(c.pack().id().equals(id)&&key(c.pack()).equals(generation))return c;
  return null;
 }
 static boolean baseline(String id,String generation){
  var p=ModelCatalog.find(id);
  return p!=null&&key(p).equals(generation);
 }
 synchronized void stage(Candidate c,BooleanSupplier cancel,IntConsumer progress)throws IOException{
  var p=c.pack();
  if(!c.equals(approved(p.id(),key(p)))||baseline(p.id(),key(p)))throw new IOException("Ревизия не одобрена");
  if(!generation(key(p)).isDirectory()&&!generation(key(p)).mkdirs())throw new IOException("Нет хранилища обновлений");
  var store=stageStore(p);
  store.download(p,cancel,progress);
  if(!store.verified(p,cancel))throw new IOException("Не совпали файлы обновления");
 }
 ModelCatalog.Pack exact(String id,String generation){
  if(baseline(id,generation))return ModelCatalog.find(id);
  var c=approved(id,generation);return c==null?null:c.pack();
 }
 PackStore files(ModelCatalog.Pack p){return baseline(p.id(),key(p))?new PackStore(storage):stageStore(p);}
 private Path pointer(String id){return new File(new File(storage,"model-v2-selection"),id).toPath();}
 String active(ModelCatalog.Pack baseline){
  Path p=pointer(baseline.id());
  try{
   if(Files.size(p)>132)return key(baseline);
   var rows=Files.readAllLines(p,StandardCharsets.US_ASCII);
   if(rows.size()==2){
    var pack=exact(baseline.id(),rows.get(0));
    if(pack!=null&&files(pack).ready(pack))return rows.get(0);
   }
  }catch(IOException ignored){}
  return key(baseline);
 }
 private void publish(String id,String next,String prior)throws IOException{
  Path target=pointer(id);
  Files.createDirectories(target.getParent());
  Path tmp=Files.createTempFile(target.getParent(),".switch-",".tmp");
  try{
   Files.writeString(tmp,next+"\n"+prior+"\n",StandardCharsets.US_ASCII);
   try(var channel=FileChannel.open(tmp,StandardOpenOption.WRITE)){channel.force(true);}
   Files.move(tmp,target,StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
  }finally{Files.deleteIfExists(tmp);}
 }
 synchronized boolean approveValidated(String id,String generation,String caller)throws IOException{
  var c=approved(id,generation);
  var old=ModelCatalog.find(id);
  if(c==null||old==null||!c.validatorPackage().equals(caller)||!stageStore(c.pack()).verified(c.pack(),()->false))return false;
  synchronized(COMMIT){
   String prior=active(old);
   if(!prior.equals(generation))publish(id,generation,prior);
   return true;
  }
 }
 synchronized boolean rollback(String id)throws IOException{
  var old=ModelCatalog.find(id);if(old==null)return false;
  synchronized(COMMIT){
  Path p=pointer(id);
  if(!Files.exists(p)||Files.size(p)>132)return false;
  var rows=Files.readAllLines(p,StandardCharsets.US_ASCII);
  if(rows.size()!=2||!rows.get(0).equals(active(old)))return false;
  var previous=exact(id,rows.get(1));
  if(previous==null||!files(previous).verified(previous,()->false))return false;
  publish(id,rows.get(1),rows.get(0));return true;
  }
 }
}
