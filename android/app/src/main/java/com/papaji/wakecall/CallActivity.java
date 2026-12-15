package com.papaji.wakecall;

import android.app.Activity;
import android.app.NotificationManager;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.media.AudioManager;
import android.media.ToneGenerator;
import java.util.Locale;

public class CallActivity extends Activity {
    ToneGenerator tone; TextToSpeech tts; Handler handler=new Handler(Looper.getMainLooper()); boolean finished=false; int dark=Color.rgb(23,25,31), white=Color.WHITE, green=Color.rgb(41,199,104), red=Color.rgb(246,55,44);
    Runnable ring=new Runnable(){public void run(){if(finished)return;try{tone.startTone(ToneGenerator.TONE_SUP_RINGTONE,1300);}catch(Exception ignored){} if(tts!=null)tts.speak("AI voice call by Papaji",TextToSpeech.QUEUE_FLUSH,null,"papaji-call");handler.postDelayed(this,5500);}};
    @Override public void onCreate(Bundle b){super.onCreate(b);getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON|android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED|android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);buildUi();tone=new ToneGenerator(AudioManager.STREAM_ALARM,100);tts=new TextToSpeech(this,status->{if(status==TextToSpeech.SUCCESS){tts.setLanguage(Locale.getDefault());if(!finished)handler.post(ring);}});}
    TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setGravity(Gravity.CENTER);t.setPadding(8,8,8,8);return t;}
    Button btn(String s,int color){Button b=new Button(this);b.setText(s);b.setTextColor(white);b.setTextSize(15);b.setAllCaps(false);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color));return b;}
    void buildUi(){LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setGravity(Gravity.CENTER);root.setPadding(24,35,24,25);root.setBackgroundColor(dark);
        root.addView(text("Incoming Call…",15,Color.LTGRAY)); View avatar=new View(this){final Paint p=new Paint(3); protected void onDraw(Canvas c){float x=getWidth()/2f,y=getHeight()/2f,r=Math.min(x,y);p.setColor(Color.rgb(78,80,87));c.drawCircle(x,y,r,p);p.setColor(Color.rgb(235,236,239));c.drawCircle(x,y-r*.30f,r*.23f,p);c.drawOval(x-r*.48f,y+r*.14f,x+r*.48f,y+r*.75f,p);}}; LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(150,150);ap.setMargins(0,55,0,24);root.addView(avatar,ap);
        TextView name=text("Papaji",34,white);name.setTypeface(null,1);root.addView(name);root.addView(text("AI voice call by Papaji",15,Color.LTGRAY));
        TextView spacer=text("",10,white);root.addView(spacer,new LinearLayout.LayoutParams(1,0,1));
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);Button decline=btn("☎\nDecline",red);Button accept=btn("☎\nAccept",green);LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(0,90,1);bp.setMargins(8,8,8,8);row.addView(decline,bp);row.addView(accept,bp);root.addView(row);
        decline.setOnClickListener(v->{if(getIntent().getBooleanExtra("test",false))finish();else {TextView msg=text("Call is still active. Verify to stop it.",13,Color.LTGRAY);android.widget.Toast.makeText(this,"Papaji is still calling",android.widget.Toast.LENGTH_SHORT).show();}});
        accept.setOnClickListener(v->verify());setContentView(root);
    }
    @Override public void onBackPressed(){if(getIntent().getBooleanExtra("test",false))finish();else android.widget.Toast.makeText(this,"Accept and verify to end Papaji’s call",android.widget.Toast.LENGTH_SHORT).show();}
    void verify(){if(Build.VERSION.SDK_INT<28){android.widget.Toast.makeText(this,"Device biometric verification requires Android 9 or later",0).show();return;}
        BiometricPrompt prompt=new BiometricPrompt.Builder(this).setTitle("Verify to end Papaji’s call").setSubtitle("Use Face Unlock if available").setDescription("The call keeps ringing until Android verifies you. Your phone may also offer another enrolled biometric.").setNegativeButton("Cancel",getMainExecutor(),(dialog,which)->{}).build();
        prompt.authenticate(new CancellationSignal(),getMainExecutor(),new BiometricPrompt.AuthenticationCallback(){@Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult result){super.onAuthenticationSucceeded(result);finished=true;handler.removeCallbacks(ring);if(tts!=null)tts.stop();if(tone!=null)tone.stopTone();((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).cancel(AlarmReceiver.NOTIFICATION_ID);finish();}@Override public void onAuthenticationFailed(){super.onAuthenticationFailed();android.widget.Toast.makeText(CallActivity.this,"Not verified. The call keeps ringing.",0).show();}});
    }
    @Override protected void onDestroy(){if(isFinishing()){finished=true;handler.removeCallbacks(ring);if(tone!=null)tone.release();if(tts!=null){tts.stop();tts.shutdown();}}super.onDestroy();}
}
