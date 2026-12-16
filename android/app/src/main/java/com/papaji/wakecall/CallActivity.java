package com.papaji.wakecall;

import android.app.Activity;
import android.app.NotificationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.tts.TextToSpeech;
import android.media.AudioAttributes;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.media.ToneGenerator;
import android.net.Uri;
import java.util.Locale;

public class CallActivity extends Activity {
    static final int REQUEST_FACE_VERIFY=65;
    ToneGenerator tone; Ringtone ringtone; TextToSpeech tts; AudioManager audio; Handler handler=new Handler(Looper.getMainLooper()); boolean finished=false; int oldRingVolume=-1; int dark=Color.rgb(23,25,31), white=Color.WHITE, green=Color.rgb(41,199,104), red=Color.rgb(246,55,45);
    Runnable speakAgain=new Runnable(){public void run(){if(finished)return;sayCall();handler.postDelayed(this,8000);}};
    @Override public void onCreate(Bundle b){super.onCreate(b);if(android.os.Build.VERSION.SDK_INT>=27){setShowWhenLocked(true);setTurnScreenOn(true);}getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON|android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED|android.view.WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);buildUi();startLoudCall();tts=new TextToSpeech(this,result->{if(result==TextToSpeech.SUCCESS){tts.setLanguage(Locale.getDefault());tts.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());if(!finished)handler.post(speakAgain);}});}
    void startLoudCall(){audio=(AudioManager)getSystemService(AUDIO_SERVICE);oldRingVolume=audio.getStreamVolume(AudioManager.STREAM_RING);int max=audio.getStreamMaxVolume(AudioManager.STREAM_RING);try{audio.setStreamVolume(AudioManager.STREAM_RING,max,0);}catch(Exception ignored){}try{Uri uri=RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);ringtone=RingtoneManager.getRingtone(getApplicationContext(),uri);if(ringtone!=null){ringtone.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());ringtone.setLooping(true);ringtone.play();}}catch(Exception ignored){}if(ringtone==null||!ringtone.isPlaying()){try{tone=new ToneGenerator(AudioManager.STREAM_RING,100);tone.startTone(ToneGenerator.TONE_SUP_RINGTONE,5000);}catch(Exception ignored){}}}
    void sayCall(){if(tts!=null)tts.speak("Call by Papa Ji by AI",TextToSpeech.QUEUE_FLUSH,null,"papaji-call");}
    TextView text(String s,int size,int color){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);t.setGravity(Gravity.CENTER);t.setPadding(8,8,8,8);return t;}
    Button btn(String s,int color){Button b=new Button(this);b.setText(s);b.setTextColor(white);b.setTextSize(15);b.setAllCaps(false);b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color));return b;}
    void buildUi(){LinearLayout root=new LinearLayout(this);root.setOrientation(LinearLayout.VERTICAL);root.setGravity(Gravity.CENTER);root.setPadding(24,35,24,25);root.setBackgroundColor(dark);
        root.addView(text("Incoming Call…",15,Color.LTGRAY)); View avatar=new View(this){final Paint p=new Paint(3); protected void onDraw(Canvas c){float x=getWidth()/2f,y=getHeight()/2f,r=Math.min(x,y);p.setColor(Color.rgb(78,80,87));c.drawCircle(x,y,r,p);p.setColor(Color.rgb(235,236,239));c.drawCircle(x,y-r*.30f,r*.23f,p);c.drawOval(x-r*.48f,y+r*.14f,x+r*.48f,y+r*.75f,p);}}; LinearLayout.LayoutParams ap=new LinearLayout.LayoutParams(150,150);ap.setMargins(0,55,0,24);root.addView(avatar,ap);
        TextView name=text("Papa Ji",34,white);name.setTypeface(null,1);root.addView(name);root.addView(text("Call by Papa Ji by AI",15,Color.LTGRAY));
        TextView spacer=text("",10,white);root.addView(spacer,new LinearLayout.LayoutParams(1,0,1));
        LinearLayout row=new LinearLayout(this);row.setGravity(Gravity.CENTER);Button decline=btn("☎\nDecline",red);Button accept=btn("☎\nAccept",green);LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(0,90,1);bp.setMargins(8,8,8,8);row.addView(decline,bp);row.addView(accept,bp);root.addView(row);
        decline.setOnClickListener(v->{if(getIntent().getBooleanExtra("test",false))finish();else {TextView msg=text("Call is still active. Verify to stop it.",13,Color.LTGRAY);android.widget.Toast.makeText(this,"Papaji is still calling",android.widget.Toast.LENGTH_SHORT).show();}});
        accept.setOnClickListener(v->verify());setContentView(root);
    }
    @Override public void onBackPressed(){if(getIntent().getBooleanExtra("test",false))finish();else android.widget.Toast.makeText(this,"Accept and verify to end Papaji’s call",android.widget.Toast.LENGTH_SHORT).show();}
    void verify(){if(!FaceStore.hasEnrollment(this)){android.widget.Toast.makeText(this,"No face is enrolled. Enroll your face from the alarm screen first.",android.widget.Toast.LENGTH_LONG).show();return;}startActivityForResult(new android.content.Intent(this,FaceAuthActivity.class).putExtra(FaceAuthActivity.EXTRA_MODE,FaceAuthActivity.MODE_VERIFY),REQUEST_FACE_VERIFY);}
    void stopCall(){finished=true;handler.removeCallbacksAndMessages(null);if(tts!=null)tts.stop();if(ringtone!=null&&ringtone.isPlaying())ringtone.stop();if(tone!=null){tone.stopTone();tone.release();}if(oldRingVolume>=0&&audio!=null)try{audio.setStreamVolume(AudioManager.STREAM_RING,oldRingVolume,0);}catch(Exception ignored){}((NotificationManager)getSystemService(NOTIFICATION_SERVICE)).cancel(AlarmReceiver.NOTIFICATION_ID);finish();}
    @Override protected void onActivityResult(int requestCode,int resultCode,android.content.Intent data){super.onActivityResult(requestCode,resultCode,data);if(requestCode==REQUEST_FACE_VERIFY&&resultCode==RESULT_OK)stopCall();}
    @Override protected void onDestroy(){if(isFinishing()&&!finished){handler.removeCallbacksAndMessages(null);if(tts!=null){tts.stop();tts.shutdown();}if(ringtone!=null&&ringtone.isPlaying())ringtone.stop();if(tone!=null){tone.stopTone();tone.release();}if(oldRingVolume>=0&&audio!=null)try{audio.setStreamVolume(AudioManager.STREAM_RING,oldRingVolume,0);}catch(Exception ignored){}}super.onDestroy();}
}
