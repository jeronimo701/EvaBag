package ru.nanospora.evabag;
import java.nio.file.*;
import java.nio.channels.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
/** Host-level descriptor gate mock: production contains no synthetic model. */
final class ExternalSyntheticFileTest {
 static int n;
 static void ok(boolean b){n++;if(!b)throw new AssertionError();}
 public static void main(String[] args)throws Exception{
  var root=Files.createTempDirectory("synthetic-share");
  try {
   var file=root.resolve("fixture.gguf");byte[] bytes={5,7,9,11};Files.write(file,bytes);
   var time=new AtomicLong(0);var grants=new ExternalGrantPolicy(time::get);
   var good=new ExternalGrantPolicy.Identity("example.evabag.client",100,"a".repeat(64));
   var bad=new ExternalGrantPolicy.Identity("example.fake",101,"b".repeat(64));
   String gen="c".repeat(64);var ticket=grants.issue(good,"fixture",gen,"fixture.gguf");
   ok(grants.authorize(ticket.token(),bad,"fixture.gguf")==null);
   ok(grants.authorize(ticket.token(),good,"../fixture.gguf")==null);
   ok(grants.authorize(ticket.token(),good,"fixture.gguf")!=null);
   try(var fd=FileChannel.open(file,StandardOpenOption.READ)){
    var dst=java.nio.ByteBuffer.allocate(4);ok(fd.read(dst)==4);
    try{fd.write(java.nio.ByteBuffer.wrap(bytes));throw new AssertionError("Writable FD");}catch(NonWritableChannelException expected){ok(true);}
    grants.revoke(ticket.token());ok(grants.authorize(ticket.token(),good,"fixture.gguf")==null);
    // OS semantics: descriptor that existed before revocation cannot be revoked by registry.
    fd.position(0);ok(fd.read(java.nio.ByteBuffer.allocate(4))==4);
   }
  }finally{
   Files.deleteIfExists(root.resolve("fixture.gguf"));Files.delete(root);
  }
  System.out.println("PASS "+n+" synthetic read-only/revocation file checks");
 }
}
