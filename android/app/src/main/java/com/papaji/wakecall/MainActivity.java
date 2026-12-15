package com.papaji.wakecall;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.TimePickerDialog;
import android.hardware.biometrics.BiometricManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.graphics.Color;

public class MainActivity extends Activity {
    SharedPreferences prefs;
    int hour, minute;
    boolean enabled;
    TextView timeView, stateView;
    int bg = Color.rgb(24,25,31), white = Color.WHITE, muted = Color.rgb(175,177,187), green = Color.rgb(42,199,105), red = Color.rgb(245,55,45);

    @Override public void onCreate(Bundle b) { super.onCreate(b); prefs = getSharedPreferences("alarm", MODE_PRIVATE); hour=prefs.getInt("hour",7); minute=prefs.getInt("minute",0); enabled=prefs.getBoolean("enabled",false); requestPermissionsIfNeeded(); render(); }
    void requestPermissionsIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 5);
        if (Build.VERSION.SDK_INT >= 31) { AlarmManager am=(AlarmManager)getSystemService(ALARM_SERVICE); if (!am.canScheduleExactAlarms()) try { startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)); } catch(Exception ignored){} }
    }
    TextView text(String s, int size, int color) { TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); t.setGravity(Gravity.CENTER); t.setPadding(8,8,8,8); return t; }
    Button button(String s, int color) { Button b=new Button(this); b.setText(s); b.setTextColor(Color.WHITE); b.setTextSize(15); b.setAllCaps(false); b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color)); return b; }
    void render() {
        LinearLayout root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setGravity(Gravity.CENTER); root.setPadding(28,30,28,30); root.setBackgroundColor(bg);
        TextView title=text("Papaji Wake Call",22,white); title.setTypeface(null,1); root.addView(title);
        TextView caption=text("Your wake-up call alarm",14,muted); root.addView(caption);
        timeView=text(String.format(java.util.Locale.getDefault(),"%02d:%02d",hour,minute),70,white); timeView.setTypeface(null,1); timeView.setPadding(8,38,8,8); root.addView(timeView);
        stateView=text(enabled?"Alarm is on · repeats daily":"Alarm is off",14,muted); root.addView(stateView);
        Button set=button("Set alarm time",Color.rgb(55,56,65)); root.addView(set); set.setOnClickListener(v->new TimePickerDialog(this,(view,h,m)->{hour=h;minute=m;prefs.edit().putInt("hour",hour).putInt("minute",minute).apply();if(enabled){AlarmReceiver.AlarmScheduler.cancel(this);AlarmReceiver.AlarmScheduler.scheduleNext(this);}render();},hour,minute,false).show());
        Button on=button(enabled?"Turn alarm off":"Turn alarm on",green); root.addView(on); on.setOnClickListener(v->{enabled=!enabled;prefs.edit().putBoolean("enabled",enabled).putInt("hour",hour).putInt("minute",minute).apply();if(enabled)AlarmReceiver.AlarmScheduler.scheduleNext(this);else AlarmReceiver.AlarmScheduler.cancel(this);render();});
        Button face=button("Set up Face Unlock",Color.rgb(55,56,65)); root.addView(face); face.setOnClickListener(v->openFaceEnrollment());
        Button test=button("Preview incoming call",Color.rgb(64,66,77)); root.addView(test); test.setOnClickListener(v->startActivity(new Intent(this,CallActivity.class).putExtra("test",true)));
        TextView note=text("Set any alarm time you want. For face verification, enroll Face Unlock in Android settings first. Accept opens the phone’s biometric check; only a successful check ends the call.",13,muted); note.setPadding(18,24,18,6); root.addView(note);
        setContentView(root);
    }
    void openFaceEnrollment(){
        if(Build.VERSION.SDK_INT>=30){
            try{Intent i=new Intent(Settings.ACTION_BIOMETRIC_ENROLL);i.putExtra(Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,BiometricManager.Authenticators.BIOMETRIC_STRONG|BiometricManager.Authenticators.BIOMETRIC_WEAK);startActivity(i);return;}catch(Exception ignored){}
        }
        try{startActivity(new Intent(Settings.ACTION_SECURITY_SETTINGS));}catch(Exception e){android.widget.Toast.makeText(this,"Open Android Settings and enroll Face Unlock.",android.widget.Toast.LENGTH_LONG).show();}
    }
}
