package example.evabag.client;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
public final class DemoActivity extends Activity {
 TextView status;
 @Override public void onCreate(Bundle state){
  super.onCreate(state);var box=new LinearLayout(this);box.setOrientation(LinearLayout.VERTICAL);
  status=new TextView(this);status.setText("No grant");box.addView(status);
  var button=new Button(this);button.setText("Request Qwen 2B");
  button.setOnClickListener(v->request("qwen-2b"));
  box.addView(button);
  var giga=new Button(this);giga.setText("Request GigaAM v4 (2 parts)");giga.setOnClickListener(v->request("gigaam-v4-ru-en"));box.addView(giga);
  setContentView(box);
 }
 private void request(String id){
   var i=new Intent("ru.nanospora.evabag.REQUEST_OPEN_MODEL_V1");
   i.setPackage("ru.nanospora.evabag");i.putExtra("model_id",id);
   try{startActivityForResult(i,10);}catch(Exception e){status.setText("EvaBag not available");}
 }
 @Override protected void onActivityResult(int request,int result,Intent data){
  super.onActivityResult(request,result,data);
  if(request!=10||result!=RESULT_OK||data==null||data.getData()==null){status.setText("Denied");return;}
  try{
   var clip=data.getClipData();
   var names=data.getStringArrayListExtra("part_names");
   long total=0;
   if(clip==null||names==null||clip.getItemCount()!=names.size())throw new IllegalStateException();
   for(int i=0;i<clip.getItemCount();i++){
    try(var fd=getContentResolver().openFileDescriptor(clip.getItemAt(i).getUri(),"r")){total+=fd.getStatSize();}
   }
   status.setText("Opened "+names.size()+" read-only FD(s): "+total+" bytes; generation "+data.getStringExtra("generation"));
   // Demo intentionally does not copy or read model contents.
  }catch(Exception denied){status.setText("Access rejected");}
 }
}
