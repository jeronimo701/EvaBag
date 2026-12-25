package ru.nanospora.evabag;
public final class PersistentConsentHostTest {
 static int n;
 static void yes(boolean ok){n++;if(!ok)throw new AssertionError("check "+n);}
 public static void main(String[] args){
  var id=new ExternalGrantPolicy.Identity("example.client",12345,"a".repeat(64),123456789L);
  String gen="b".repeat(64),model="qwen-2b";
  var p=PersistentConsent.create(id,model,gen);
  yes(p!=null);
  var reloaded=PersistentConsent.decode(p.encode());
  yes(p.equals(reloaded));yes(reloaded.matches(id,model,gen));
  yes(!reloaded.matches(new ExternalGrantPolicy.Identity("example.client",12345,"a".repeat(64),123456790L),model,gen));
  yes(!reloaded.matches(new ExternalGrantPolicy.Identity("example.client",12345,"c".repeat(64),123456789L),model,gen));
  yes(!reloaded.matches(new ExternalGrantPolicy.Identity("example.client",12346,"a".repeat(64),123456789L),model,gen));
  yes(!reloaded.matches(new ExternalGrantPolicy.Identity("example.other",12345,"a".repeat(64),123456789L),model,gen));
  yes(!reloaded.matches(id,"qwen-4b",gen));yes(!reloaded.matches(id,model,"d".repeat(64)));
  yes(PersistentConsent.decode("broken")==null);yes(PersistentConsent.decode(p.encode()+"|x")==null);
  yes(PersistentConsent.create(new ExternalGrantPolicy.Identity("example.client",12345,"a".repeat(64),0),model,gen)==null);
  yes(PersistentConsent.create(id,"../model",gen)==null);
  var policy=new ExternalGrantPolicy(()->1L);
  var grant=policy.issue(id,model,gen,"model.gguf");yes(grant!=null);yes(p.matches(grant.identity(),grant.model(),grant.generation()));
  yes(!new ExternalGrantPolicy(()->1L).list().contains(grant));
  yes(!p.encode().contains(grant.token()));
  System.out.println("PASS "+n+" persistent consent checks");
 }
}
