package ru.nanospora.evabag;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
public final class RnntPackHostTest {
 static int n;
 static void check(boolean b){n++;if(!b)throw new AssertionError("test "+n);}
 static void fail(Throwing f)throws Exception{try{f.run();throw new AssertionError("accepted invalid input");}catch(IOException e){n++;}}
 interface Throwing{void run()throws Exception;}
 public static void main(String[] a)throws Exception{
  var b=ModelCatalog.find(ModelCatalog.RNNT_ID);var d=ModelCatalog.find(ModelCatalog.IT_ID);
  check(b.parts().size()==3&&d.parts().size()==1);
  check(b.installedBytes()==249416020&&b.bytes()==249412912&&d.bytes()==6417310);
  check(b.parts().stream().filter(x->x.name().equals("encoder.int8.onnx")).count()==1);
  check(d.parts().stream().noneMatch(x->x.name().contains("encoder")));
  check(ModelCatalog.find("gigaam-v4-ru-en").parts().get(0).name().equals("model.int8.onnx"));
  var q=b.parts().get(0).source();
  check(PackStore.validPinnedRange(206,"bytes "+q.start()+"-"+q.end()+"/"+q.containerBytes(),q.start(),q.end(),q.containerBytes()));
  check(!PackStore.validPinnedRange(200,"bytes "+q.start()+"-"+q.end()+"/"+q.containerBytes(),q.start(),q.end(),q.containerBytes()));
  check(!PackStore.validPinnedRange(206,"bytes 0-1/2",q.start(),q.end(),q.containerBytes()));
  check(!PackStore.validPinnedRange(206,"bytes "+q.start()+"-"+q.end()+"/*",q.start(),q.end(),q.containerBytes()));
  byte[] data={1,2,3,4,5}; var z=new Deflater(9,true);z.setInput(data);z.finish();byte[] tmp=new byte[100];int len=z.deflate(tmp);z.end();byte[] packed=Arrays.copyOf(tmp,len);
  check(Arrays.equals(data,PackStore.inflatePinnedTokenizer(packed,data.length)));
  fail(()->PackStore.inflatePinnedTokenizer(packed,4));
  fail(()->PackStore.inflatePinnedTokenizer(packed,6));
  fail(()->PackStore.inflatePinnedTokenizer(Arrays.copyOf(packed,packed.length+1),5));
  fail(()->PackStore.inflatePinnedTokenizer(packed,65537));
  if(a.length==2){
   var dest=Path.of(a[0]);var origin=Path.of(a[1]);var ps=new PackStore(dest.toFile());
   var dir=ps.dir(b).getParentFile().toPath().resolve(".resume-"+ps.dir(b).getName());Files.createDirectories(dir);
   var enc=b.parts().get(0);
   if(!ps.ready(b)&&!Files.exists(dir.resolve(enc.name()))){
    try(var in=new RandomAccessFile(origin.toFile(),"r");var out=Files.newOutputStream(dir.resolve(enc.name()))){
     in.seek(enc.source().start()); long left=enc.length()-1024*1024;
     byte[] buf=new byte[131072];while(left>0){int take=(int)Math.min(left,buf.length);in.readFully(buf,0,take);out.write(buf,0,take);left-=take;}
    }
   }
   ps.download(b,()->false,p->{});check(ps.verified(b,()->false));check(ps.ready(b));
   ps.download(d,()->false,p->{});check(ps.verified(d,()->false));check(ps.ready(d));
   ps.download(b,()->false,p->{});check(ps.verified(b,()->false));
   var dec=ps.file(d,d.parts().get(0));try(var f=new RandomAccessFile(dec,"rw")){long at=100;f.seek(at);int x=f.read();f.seek(at);f.write(x^1);}
   check(ps.ready(d));check(!ps.verified(d,()->false));
   ps.download(d,()->false,p->{});check(ps.verified(d,()->false));
   System.out.println("LIVE RESUME, BASE, ADDON, SAME-LENGTH CORRUPTION REPAIR PASS");
  }
  System.out.println("RNNT tests passed "+n);
 }
}
