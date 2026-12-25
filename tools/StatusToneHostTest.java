package ru.nanospora.evabag;
public final class StatusToneHostTest {
 static int count;
 static void check(Object got,Object expected){count++;if(!got.equals(expected))throw new AssertionError(got+" != "+expected);}
 public static void main(String[] args){
  check(StatusTone.installed(true),StatusTone.GOOD);
  check(StatusTone.installed(false),StatusTone.NEUTRAL);
  for(var r:StableAppVersion.Relation.values())check(StatusTone.appRelease(r,false),StatusTone.NEUTRAL);
  check(StatusTone.appRelease(StableAppVersion.Relation.CURRENT,true),StatusTone.GOOD);
  check(StatusTone.appRelease(StableAppVersion.Relation.UPDATE,true),StatusTone.UPDATE);
  check(StatusTone.appRelease(StableAppVersion.Relation.LOCAL_NEWER,true),StatusTone.NEUTRAL);
  check(StatusTone.appRelease(StableAppVersion.Relation.UNKNOWN,true),StatusTone.NEUTRAL);
  check(StatusTone.modelRelease(ModelUpdateCheck.State.SAME),StatusTone.GOOD);
  check(StatusTone.modelRelease(ModelUpdateCheck.State.PINNED_ARCHIVE),StatusTone.GOOD);
  check(StatusTone.modelRelease(ModelUpdateCheck.State.PINNED_COMPONENTS),StatusTone.GOOD);
  check(StatusTone.modelRelease(ModelUpdateCheck.State.NEW_BYTES),StatusTone.NEUTRAL);
  check(StatusTone.modelRelease(ModelUpdateCheck.State.UNCONFIRMED),StatusTone.NEUTRAL);
  check(StatusTone.failure(true),StatusTone.ERROR);
  check(StatusTone.failure(false),StatusTone.NEUTRAL);
  System.out.println("PASS "+count+" semantic status tests");
 }
}
