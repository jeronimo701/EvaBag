package ru.nanospora.evabag;
/** Semantic presentation only; never uses localized labels to infer state. */
enum StatusTone {
 NEUTRAL, GOOD, UPDATE, ERROR;
 static StatusTone installed(boolean present){return present?GOOD:NEUTRAL;}
 static StatusTone appRelease(StableAppVersion.Relation relation,boolean checked){
  if(!checked)return NEUTRAL;
  return switch(relation){
   case CURRENT -> GOOD;
   case UPDATE -> UPDATE;
   case UNKNOWN,LOCAL_NEWER -> NEUTRAL;
  };
 }
 static StatusTone modelRelease(ModelUpdateCheck.State state){
  return switch(state){
   case SAME,PINNED_ARCHIVE,PINNED_COMPONENTS -> GOOD;
   // Changed upstream bytes are not yet a compatible/approved update.
   case NEW_BYTES,UNCONFIRMED -> NEUTRAL;
  };
 }
 static StatusTone failure(boolean failed){return failed?ERROR:NEUTRAL;}
}
