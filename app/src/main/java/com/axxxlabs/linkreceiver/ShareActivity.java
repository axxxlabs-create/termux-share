package com.axxxlabs.linkreceiver;
import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.content.ComponentName;
import android.content.pm.PackageManager;
import android.widget.Toast;
import java.util.regex.*;
import java.util.LinkedHashSet;
public class ShareActivity extends Activity {
 private static final String PERM="com.termux.permission.RUN_COMMAND";
 private static final String PREFIX="/data/data/com.termux/files/usr";
 @Override public void onCreate(Bundle b){super.onCreate(b); if(checkSelfPermission(PERM)!=PackageManager.PERMISSION_GRANTED){requestPermissions(new String[]{PERM},1);}else forward();}
 @Override public void onRequestPermissionsResult(int r,String[] p,int[] g){super.onRequestPermissionsResult(r,p,g);if(r==1 && g.length>0 && g[0]==PackageManager.PERMISSION_GRANTED)forward();else {Toast.makeText(this,"Termux permission required",Toast.LENGTH_LONG).show();finish();}}
 private void forward(){try{
 CharSequence shared=getIntent().getCharSequenceExtra(Intent.EXTRA_TEXT);
 if(shared==null){Toast.makeText(this,"Share a URL to this app",Toast.LENGTH_SHORT).show();return;}
 Matcher m=Pattern.compile("https?://[^\\s<>\\\"]+",Pattern.CASE_INSENSITIVE).matcher(shared);
 LinkedHashSet<String> urls=new LinkedHashSet<>();while(m.find())urls.add(m.group());
 if(urls.isEmpty()){Toast.makeText(this,"No HTTP URL found",Toast.LENGTH_SHORT).show();return;}
 Intent i=new Intent("com.termux.RUN_COMMAND");
 i.setComponent(new ComponentName("com.termux","com.termux.app.RunCommandService"));
 i.putExtra("com.termux.RUN_COMMAND_PATH",PREFIX+"/bin/axai-share-handler");
 i.putExtra("com.termux.RUN_COMMAND_ARGUMENTS",urls.toArray(new String[0]));
 i.putExtra("com.termux.RUN_COMMAND_WORKDIR",PREFIX+"/var");
 i.putExtra("com.termux.RUN_COMMAND_BACKGROUND",true);
 startService(i);Toast.makeText(this,"Submitted to Termux",Toast.LENGTH_SHORT).show();
 }catch(Exception e){Toast.makeText(this,"Forwarding failed: "+e.getMessage(),Toast.LENGTH_LONG).show();}finally{finish();}}
}
