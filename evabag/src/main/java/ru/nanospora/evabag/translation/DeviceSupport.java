package ru.nanospora.evabag.translation;
import android.content.Context;
import android.content.pm.PackageManager;
import android.content.res.Configuration;
/** Conservative phone/tablet-only translation gate. Other Bag functions remain available. */
final class DeviceSupport {
 static boolean permitted(int mode,boolean touchscreen,boolean tv,boolean car,boolean watch,boolean embedded){return touchscreen&&!tv&&!car&&!watch&&!embedded&&(mode==Configuration.UI_MODE_TYPE_NORMAL||mode==Configuration.UI_MODE_TYPE_DESK);}
 static boolean supported(Context c){if(c==null)return false;try{PackageManager pm=c.getPackageManager();int mode=c.getResources().getConfiguration().uiMode&Configuration.UI_MODE_TYPE_MASK;
  return permitted(mode,pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN),pm.hasSystemFeature(PackageManager.FEATURE_TELEVISION)||pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK),pm.hasSystemFeature(PackageManager.FEATURE_AUTOMOTIVE),pm.hasSystemFeature(PackageManager.FEATURE_WATCH),pm.hasSystemFeature(PackageManager.FEATURE_EMBEDDED));}catch(RuntimeException e){return false;}}
}
