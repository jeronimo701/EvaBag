package ru.nanospora.evabag;
import java.util.*;
public class LinkCatalogChecks{
 public static void main(String[] a){
  Set<String> found=new HashSet<>();
  for(var g:AppCatalog.GROUPS)for(var p:g.apps()){
   var repo=AppCatalog.linkRepo(p);
   if(repo==null)continue;
   if(p.downloadable()||p.canTrack()||p.packageName()!=null||p.signerSha()!=null||!p.link().startsWith("https://github.com/jeronimo701/")||!found.add(repo))throw new AssertionError();
   // Link entries must not make a manually added repo invalid or infer a trusted package.
   if(!AppCatalog.customRepo("https://github.com/jeronimo701/"+repo).equals(repo))throw new AssertionError();
  }
  if(!found.equals(Set.of("Navi","Televa","Adaptive-TV-Launcher","EvaDay","SpeechBlocker","Boris","OkdeskAndroid","OkdeskAssistant","UPScanner","FireLamp-Portable")))throw new AssertionError(found);
  System.out.println("PASS 10 link-only entries: all distinct, only public GitHub links, no APK path or signer");
 }
}
