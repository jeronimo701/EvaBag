package ru.nanospora.evabag;
import java.util.*;
import java.util.function.LongSupplier;

/** Process-local ephemeral capability registry. No grant survives process death. */
final class ExternalGrantPolicy {
 static final long TTL_MS=10*60_000L;
 static final int MAX=32;
 record Identity(String packageName,int uid,String signingSha256,long installedAt){
  Identity(String packageName,int uid,String signingSha256){this(packageName,uid,signingSha256,1L);}
 }
 record Grant(String token,Identity identity,String model,String generation,List<String> parts,long expires){}
 private final Map<String,Grant> grants=new LinkedHashMap<>();
 private final LongSupplier mono;
 ExternalGrantPolicy(LongSupplier mono){this.mono=mono;}
 private void prune(){long now=mono.getAsLong();grants.entrySet().removeIf(e->e.getValue().expires()<=now);}
 synchronized Grant issue(Identity identity,String model,String generation,String part){
  return part==null?null:issue(identity,model,generation,List.of(part));
 }
 synchronized Grant issue(Identity identity,String model,String generation,List<String> parts){
  prune();
  if(identity==null||model==null||generation==null||parts==null||parts.isEmpty()||parts.size()>4||grants.size()>=MAX)return null;
  if(parts.stream().anyMatch(part->part==null||!part.matches("[A-Za-z0-9_.-]+")||part.equals(".")||part.equals(".."))||new HashSet<>(parts).size()!=parts.size())return null;
  if(!identity.packageName().matches("[A-Za-z0-9_.]+")||identity.uid()<0||!identity.signingSha256().matches("[a-f0-9]{64}(,[a-f0-9]{64})*")
     ||identity.installedAt()<=0||!generation.matches("[a-f0-9]{64}"))return null;
  String token=UUID.randomUUID().toString();
  var g=new Grant(token,identity,model,generation,List.copyOf(parts),mono.getAsLong()+TTL_MS);
  grants.put(token,g);return g;
 }
 synchronized Grant authorize(String token,Identity identity,String part){
  prune();var g=grants.get(token);
  return g!=null&&g.identity().equals(identity)&&g.parts().contains(part)?g:null;
 }
 synchronized Grant revoke(String token){prune();return grants.remove(token);}
 synchronized List<Grant> list(){prune();return List.copyOf(grants.values());}
}
