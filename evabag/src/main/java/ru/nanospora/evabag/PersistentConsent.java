package ru.nanospora.evabag;

/** Durable authorization facts, never a persisted URI or capability. */
record PersistentConsent(ExternalGrantPolicy.Identity identity,String model,String generation) {
 static PersistentConsent create(ExternalGrantPolicy.Identity id,String model,String generation){
  if(id==null||model==null||generation==null||!id.packageName().matches("[A-Za-z0-9_.]+")||
     id.uid()<0||id.installedAt()<=0||!id.signingSha256().matches("[a-f0-9]{64}(,[a-f0-9]{64})*")||
     !model.matches("[a-z0-9-]+")||!generation.matches("[a-f0-9]{64}"))return null;
  return new PersistentConsent(id,model,generation);
 }
 String key(){return identity.packageName()+":"+model;}
 boolean matches(ExternalGrantPolicy.Identity id,String candidate,String gen){
  return identity.equals(id)&&model.equals(candidate)&&generation.equals(gen);
 }
 String encode(){
  return identity.packageName()+"|"+identity.uid()+"|"+identity.signingSha256()+"|"+identity.installedAt()+"|"+model+"|"+generation;
 }
 static PersistentConsent decode(String text){
  try{
   var f=text.split("\\|",-1);
   if(f.length!=6)return null;
   return create(new ExternalGrantPolicy.Identity(f[0],Integer.parseInt(f[1]),f[2],Long.parseLong(f[3])),f[4],f[5]);
  }catch(RuntimeException error){return null;}
 }
}
