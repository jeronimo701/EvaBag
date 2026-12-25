package ru.nanospora.evabag;
import java.util.concurrent.atomic.AtomicLong;
public final class ExternalGrantHostTest {
 static int n;
 static void yes(boolean x){n++;if(!x)throw new AssertionError("check "+n);}
 public static void main(String[] args){
  var time=new AtomicLong(10);var policy=new ExternalGrantPolicy(time::get);
  var id=new ExternalGrantPolicy.Identity("app.fixture",12345,"a".repeat(64));
  var otherUid=new ExternalGrantPolicy.Identity("app.fixture",12346,"a".repeat(64));
  var otherPkg=new ExternalGrantPolicy.Identity("app.other",12345,"a".repeat(64));
  var otherCert=new ExternalGrantPolicy.Identity("app.fixture",12345,"b".repeat(64));
  String gen="d".repeat(64),name="test.gguf";
  yes(policy.list().isEmpty());
  yes(policy.authorize("fake",id,name)==null);yes(policy.issue(id,"fixture",gen,"../escape")==null);
  yes(policy.issue(id,"fixture",gen,"..")==null);yes(policy.issue(id,"fixture",gen,"test%2fgguf")==null);
  yes(policy.issue(new ExternalGrantPolicy.Identity("app.fake",12,""),"fixture",gen,name)==null);
  var g=policy.issue(id,"fixture",gen,name);yes(g!=null);yes(policy.authorize(g.token(),id,name)!=null);
  yes(policy.authorize(g.token(),otherUid,name)==null);yes(policy.authorize(g.token(),otherPkg,name)==null);
  yes(policy.authorize(g.token(),otherCert,name)==null);yes(policy.authorize(g.token(),id,"other.gguf")==null);
  yes(policy.authorize(g.token(),id,"../"+name)==null);yes(policy.authorize(g.token(),null,name)==null);
  yes(policy.revoke(g.token())!=null);yes(policy.authorize(g.token(),id,name)==null);
  var g2=policy.issue(id,"fixture",gen,name);time.addAndGet(ExternalGrantPolicy.TTL_MS);
  yes(policy.authorize(g2.token(),id,name)==null);yes(policy.list().isEmpty());
  yes(new ExternalGrantPolicy(time::get).authorize(g2.token(),id,name)==null);
  yes(OpenModelPolicy.all().size()==5);
  var multi=policy.issue(id,"giga-fixture",gen,java.util.List.of("encoder.onnx","tokens.txt"));
  yes(multi!=null);
  yes(policy.authorize(multi.token(),id,"encoder.onnx")!=null);
  yes(policy.authorize(multi.token(),id,"tokens.txt")!=null);
  yes(policy.authorize(multi.token(),id,"decoder.onnx")==null);
  yes(policy.authorize(multi.token(),otherUid,"tokens.txt")==null);
  yes(policy.issue(id,"giga-fixture",gen,java.util.List.of("x","x"))==null);
  yes(policy.issue(id,"giga-fixture",gen,java.util.List.of("x","../secret"))==null);
  policy.revoke(multi.token());
  yes(policy.authorize(multi.token(),id,"encoder.onnx")==null&&policy.authorize(multi.token(),id,"tokens.txt")==null);
  for(var p:ModelCatalog.all)yes((OpenModelPolicy.lookup(p)!=null)==(p.id().equals("qwen-2b")||p.id().equals("qwen-4b")||p.id().equals("gigaam-v3")||p.id().equals("gigaam-v3-punct")||p.id().equals("gigaam-v4-ru-en")));
  for(int i=0;i<ExternalGrantPolicy.MAX;i++)yes(policy.issue(id,"fixture",gen,name)!=null);
  yes(policy.issue(id,"fixture",gen,name)==null);
  System.out.println("PASS "+n+" external grant security checks");
 }
}
