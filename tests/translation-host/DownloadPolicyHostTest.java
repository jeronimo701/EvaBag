package ru.nanospora.evabag.translation;
public final class DownloadPolicyHostTest {
 static int n;static void ok(boolean v){n++;if(!v)throw new AssertionError("case "+n);}
 public static void main(String[] args){
  ok(DownloadPolicy.ongoing(1));ok(DownloadPolicy.ongoing(2));ok(DownloadPolicy.ongoing(4));ok(!DownloadPolicy.ongoing(8));ok(!DownloadPolicy.ongoing(16));
  ok(!DownloadPolicy.installing(8,false,false));ok(!DownloadPolicy.installing(8,true,true));ok(DownloadPolicy.installing(8,true,false));ok(!DownloadPolicy.installing(2,true,false));
  // model absent after settled deletion + historical success: zero active rows, allowed.
  ok(DownloadPolicy.canStart(true,false,false,false,0));ok(!DownloadPolicy.canStart(false,false,false,false,0));ok(!DownloadPolicy.canStart(true,true,false,false,0));ok(!DownloadPolicy.canStart(true,false,true,false,0));ok(!DownloadPolicy.canStart(true,false,false,true,0));ok(!DownloadPolicy.canStart(true,false,false,false,1));
  // current accepted install/deletion/reset remains busy until genuine settlement.
  ok(!DownloadPolicy.canStart(true,false,true,false,0));ok(!DownloadPolicy.canCancel(true,false,true,false,1,4,0));ok(DownloadPolicy.canStart(true,false,false,false,0));
  ok(DownloadPolicy.canCancel(true,false,false,false,1,1,0));ok(DownloadPolicy.canCancel(true,false,false,false,1,4,0));ok(!DownloadPolicy.canCancel(true,false,false,false,2,4,0));ok(!DownloadPolicy.canCancel(true,false,false,false,1,2,0));ok(!DownloadPolicy.canCancel(true,false,false,false,1,8,0));ok(!DownloadPolicy.canCancel(true,true,false,false,1,4,0));ok(!DownloadPolicy.canCancel(false,false,false,false,1,4,0));ok(!DownloadPolicy.canCancel(true,false,false,false,1,4,-1));ok(!DownloadPolicy.canCancel(true,false,false,false,1,4,20));ok(!DownloadPolicy.canCancel(true,false,false,true,1,4,0));
  ok(DownloadPolicy.bytes(-1)==-1);ok(DownloadPolicy.bytes(0)==0);ok(DownloadPolicy.bytes(1024)==1024);ok(DownloadPolicy.total(-1)==-1);ok(DownloadPolicy.total(0)==-1);ok(DownloadPolicy.total(1024)==1024);ok(!DownloadPolicy.stalled(19999));ok(DownloadPolicy.stalled(20000));
  System.out.println("PASS "+n+" pure download policy cases (not Android SDK runtime)");
 }
}
