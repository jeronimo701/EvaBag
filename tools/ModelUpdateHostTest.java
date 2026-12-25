package ru.nanospora.evabag;
import java.io.*;
import java.net.URI;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import org.json.*;
public final class ModelUpdateHostTest {
 static int n;
 static void check(boolean b){n++; if(!b)throw new AssertionError("test "+n);}
 static String sha(byte[] b)throws Exception{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(b));}
 static JSONObject model(ModelCatalog.Pack p,String revision)throws Exception{
  JSONArray files=new JSONArray();
  for(var part:p.parts())files.put(new JSONObject().put("rfilename",part.name()).put("lfs",new JSONObject().put("sha256",part.sha()).put("size",part.length())));
  return new JSONObject().put("id",ModelUpdateCheck.source(p.url()).repo()).put("sha",revision).put("siblings",files);
 }
 public static void main(String[] args)throws Exception{
  check(ModelCatalog.all.size()==13);
  var rows=ModelUpdateRows.all();
  check(rows.size()==13);
  check(ModelUpdateRows.installed(p->false).isEmpty());
  check(ModelUpdateRows.installed(p->p.id().equals("embeddinggemma-2-q8")).size()==1);
  check(ModelUpdateRows.installed(p->p.id().equals("embeddinggemma-2-q8")||p.id().equals("qwen-2b")).size()==2);
  check(ModelUpdateRows.installed(p->true).size()==13);
  var partial=Files.createTempDirectory("partial-fixture").toFile();
  var ps=new PackStore(partial);var bp=rows.get(0).pack();
  check(ModelUpdateRows.localState(bp,ps).equals("Не установлена"));
  check(ps.dir(bp).mkdirs());
  Files.write(ps.file(bp,bp.parts().get(0)).toPath(),new byte[]{1,2,3});
  check(ModelUpdateRows.localState(bp,ps).equals("Не полностью загружена"));
  check(ModelUpdateRows.installed(ps::ready).isEmpty());
  Files.delete(ps.file(bp,bp.parts().get(0)).toPath());
  check(ModelUpdateRows.localState(bp,ps).equals("Не установлена"));

  check(rows.stream().map(r->r.pack().id()).distinct().count()==13);
  check(rows.get(0).pack().id().equals("embeddinggemma-2-q8"));
  check(rows.get(0).name().startsWith("EmbeddingGemma 2 Q8_0"));
  check(rows.stream().filter(r->r.group().equals("Модели речи")).count()==6);
  check(rows.stream().filter(r->r.group().equals("Модели текста")).count()==6);
  check(ModelUpdateRows.failed().startsWith("Не удалось"));

  check(ModelCatalog.all.stream().filter(p->ModelUpdateCheck.asset(p.url())!=null).count()==5);
  check(ModelCatalog.all.stream().filter(p->ModelUpdateCheck.source(p.url())!=null).count()==7);
  var archive=ModelCatalog.find("gigaam-v4-ru-en");var asset=ModelUpdateCheck.asset(archive.url());
  var entry=new JSONObject().put("name",asset.file()).put("browser_download_url",archive.url().toString()).put("size",archive.bytes()).put("digest","sha256:"+archive.sha());
  var auction=new JSONObject().put("tag_name",asset.tag()).put("draft",false).put("assets",new JSONArray().put(entry));
  check(ModelUpdateCheck.verifyArchive(archive,asset,auction).state()==ModelUpdateCheck.State.PINNED_ARCHIVE);
  entry.remove("digest");check(ModelUpdateCheck.verifyArchive(archive,asset,auction).state()==ModelUpdateCheck.State.UNCONFIRMED);
  entry.put("digest","sha256:"+archive.sha());entry.put("browser_download_url","https://evil.invalid/foo");
  check(ModelUpdateCheck.verifyArchive(archive,asset,auction).state()==ModelUpdateCheck.State.UNCONFIRMED);

  var rnnt=ModelCatalog.find(ModelCatalog.RNNT_ID);var dev=ModelCatalog.find(ModelCatalog.IT_ID);
  var rentry=new JSONObject().put("name",ModelUpdateCheck.asset(rnnt.url()).file()).put("browser_download_url",rnnt.url().toString()).put("size",ModelCatalog.IT_APK_BYTES).put("digest","sha256:"+ModelCatalog.IT_APK_SHA);
  var rdoc=new JSONObject().put("tag_name","v2.2.112").put("draft",false).put("assets",new JSONArray().put(rentry));
  check(ModelUpdateCheck.verifyRnntSource(rdoc).state()==ModelUpdateCheck.State.PINNED_COMPONENTS);
  rentry.put("size",rnnt.bytes());check(ModelUpdateCheck.verifyRnntSource(rdoc).state()==ModelUpdateCheck.State.UNCONFIRMED);
  var ddoc=new JSONObject().put("type","file").put("sha",ModelCatalog.IT_DECODER_BLOB).put("size",dev.bytes()).put("download_url",ModelCatalog.IT_DECODER_URL);
  check(ModelUpdateCheck.verifyDevSource(ddoc).state()==ModelUpdateCheck.State.PINNED_COMPONENTS);
  ddoc.put("sha","bad");check(ModelUpdateCheck.verifyDevSource(ddoc).state()==ModelUpdateCheck.State.UNCONFIRMED);
  var b=ModelCatalog.find("embeddinggemma-2-q8");var s=ModelUpdateCheck.source(b.url());check(s!=null);
  check(ModelUpdateCheck.source(URI.create("https://evil.test"+b.url().getPath()))==null);
  check(ModelUpdateCheck.source(URI.create("https://huggingface.co/../good/resolve/"+s.revision()))==null);
  var m=model(b,s.revision());
  check(ModelUpdateCheck.evaluate(b,s,m).state()==ModelUpdateCheck.State.SAME);
  String next="a".repeat(40);
  m.put("sha",next);check(ModelUpdateCheck.evaluate(b,s,m).state()==ModelUpdateCheck.State.SAME);
  m.getJSONArray("siblings").getJSONObject(1).getJSONObject("lfs").put("sha256","a".repeat(64));
  check(ModelUpdateCheck.evaluate(b,s,m).state()==ModelUpdateCheck.State.NEW_BYTES);
  m.put("sha",s.revision());check(ModelUpdateCheck.evaluate(b,s,m).state()==ModelUpdateCheck.State.UNCONFIRMED);
  m.put("sha",next);m.getJSONArray("siblings").remove(1);check(ModelUpdateCheck.evaluate(b,s,m).state()==ModelUpdateCheck.State.UNCONFIRMED);
  byte[] content={1,2,3};
  var changed=new ModelCatalog.Part(b.parts().get(1).name(),3,sha(content));
  var first=new ModelCatalog.Part(b.parts().get(0).name(),3,sha(content));
  var p=new ModelCatalog.Pack(b.id(),b.label(),b.summary(),URI.create(b.url().toString().replace(s.revision(),next)),6,first.sha(),List.of(first,changed),false);
  String key=ModelGenerations.key(p),base=ModelGenerations.key(b);
  check(!key.equals(base));
  var dir=Files.createTempDirectory("evabag-fixture").toFile();
  var candidate=new ModelGenerations.Candidate(p,next,"ru.nanospora.evainbox");
  var g=new ModelGenerations(dir,List.of(candidate));
  check(new ModelGenerations(dir).approved(b.id(),key)==null);
  check(g.active(b).equals(base));
  check(!g.approveValidated(b.id(),key,"not.allowed"));
  check(!g.approveValidated(b.id(),key,candidate.validatorPackage()));
  var staged=g.files(p);check(staged.dir(p).mkdirs());
  for(var part:p.parts())Files.write(staged.file(p,part).toPath(),content);
  check(g.active(b).equals(base));
  check(g.approveValidated(b.id(),key,candidate.validatorPackage()));
  check(g.active(b).equals(key));
  check(!g.rollback(b.id())); // old payload intentionally absent; don't point at nonexistent files
  String newer="b".repeat(40);
  var p2=new ModelCatalog.Pack(p.id(),p.label(),p.summary(),URI.create(p.url().toString().replace(next,newer)),6,first.sha(),p.parts(),false);
  var c2=new ModelGenerations.Candidate(p2,newer,candidate.validatorPackage());
  var upgraded=new ModelGenerations(dir,List.of(candidate,c2));
  var second=upgraded.files(p2);check(second.dir(p2).mkdirs());
  for(var part:p2.parts())Files.write(second.file(p2,part).toPath(),content);
  check(upgraded.approveValidated(p2.id(),ModelGenerations.key(p2),candidate.validatorPackage()));
  check(upgraded.active(b).equals(ModelGenerations.key(p2)));
  check(upgraded.rollback(b.id()));
  check(upgraded.active(b).equals(key)); 
  // Orphan .tmp from interrupted pointer write must not alter the active selection.
  Files.writeString(dir.toPath().resolve("model-v2-selection").resolve(".switch-orphan.tmp"),ModelGenerations.key(p2));
  check(upgraded.active(b).equals(key));
  check(staged.ready(p)&&second.ready(p2));
  Files.write(staged.file(p,first).toPath(),new byte[]{5,6,7});
  check(!g.approveValidated(b.id(),key,candidate.validatorPackage())); // same length, wrong SHA
  System.out.println("PASS "+n+" model metadata/generation checks");
 }
}
