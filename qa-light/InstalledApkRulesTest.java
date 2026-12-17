package ru.nanospora.evabag;
final class InstalledApkRulesTest {
 static void check(boolean ok){if(!ok)throw new AssertionError();}
 public static void main(String[] args){
  check(InstalledApkRules.covered("x","x",27,"x",27,true));
  check(InstalledApkRules.covered("x","x",27,"x",28,true));
  check(!InstalledApkRules.covered("x","x",27,"x",26,true));
  check(!InstalledApkRules.covered("x","x",27,null,-1,false));
  check(!InstalledApkRules.covered("x","y",27,"x",27,true));
  check(!InstalledApkRules.covered("x","x",27,"y",27,true));
  check(!InstalledApkRules.covered("x","x",27,"x",27,false));
  check(!InstalledApkRules.covered("x","x",0,"x",27,true));
  System.out.println("PASS 8 verified-APK cleanup cases");
 }
}
