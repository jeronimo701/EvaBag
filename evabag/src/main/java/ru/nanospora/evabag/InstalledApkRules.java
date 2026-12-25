package ru.nanospora.evabag;

final class InstalledApkRules {
 private InstalledApkRules(){}
 static boolean covered(String expected,String verified,long ready,String actual,long installed,boolean trusted){
  return expected!=null&&expected.equals(verified)&&expected.equals(actual)&&ready>0&&installed>=ready&&trusted;
 }
}
