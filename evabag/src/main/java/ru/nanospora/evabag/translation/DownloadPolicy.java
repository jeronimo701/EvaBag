package ru.nanospora.evabag.translation;
/** Pure policy used by the Android controller; DownloadManager constants are public values. */
final class DownloadPolicy {
 static final int PENDING=1,RUNNING=2,PAUSED=4,SUCCESSFUL=8,FAILED=16;
 static boolean ongoing(int status){return status==PENDING||status==RUNNING||status==PAUSED;}
 static boolean pending(int status){return status==PENDING||status==PAUSED;}
 static boolean installing(int status,boolean currentTask,boolean existedBefore){return currentTask&&status==SUCCESSFUL&&!existedBefore;}
 static long bytes(long value){return value>=0?value:-1;}
 static long total(long value){return value>0?value:-1;}
 static boolean canStart(boolean readyKnown,boolean ready,boolean busy,boolean translating,int ongoing){return readyKnown&&!ready&&!busy&&!translating&&ongoing==0;}
 static boolean canCancel(boolean readyKnown,boolean ready,boolean busyOther,boolean translating,int ongoing,int status,long bytes){return readyKnown&&!ready&&!busyOther&&!translating&&ongoing==1&&pending(status)&&bytes==0;}
 static boolean stalled(long elapsed){return elapsed>=20000;}
}
