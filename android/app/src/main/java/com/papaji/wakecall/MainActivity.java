package com.papaji.wakecall;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.net.Uri;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.graphics.Color;

public class MainActivity extends Activity {
    static final int REQUEST_FACE_ENROLL = 42;
    static final String EXTRA_ENABLE_AFTER_ENROLL = "enable_alarm_after_enroll";
    SharedPreferences prefs;
    int hour, minute;
    boolean enabled;
    boolean waitingForExactAlarmAccess;
    boolean waitingForFullScreenAccess;
    boolean waitingForNotificationPermission;
    TextView timeView, stateView;
    int bg = Color.rgb(24,25,31), white = Color.WHITE, muted = Color.rgb(175,177,187), green = Color.rgb(42,199,105), red = Color.rgb(245,55,45);

    @Override public void onCreate(Bundle b) { super.onCreate(b); prefs = getSharedPreferences("alarm", MODE_PRIVATE); hour=prefs.getInt("hour",7); minute=prefs.getInt("minute",0); enabled=prefs.getBoolean("enabled",false); requestPermissionsIfNeeded(); render(); }
    void requestPermissionsIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 5);
    }
    boolean hasExactAlarmAccess() { return Build.VERSION.SDK_INT < 31 || ((AlarmManager)getSystemService(ALARM_SERVICE)).canScheduleExactAlarms(); }
    boolean hasFullScreenAccess() { return Build.VERSION.SDK_INT < 34 || ((android.app.NotificationManager)getSystemService(NOTIFICATION_SERVICE)).canUseFullScreenIntent(); }
    void requestExactAlarmAccess() {
        waitingForExactAlarmAccess = true;
        try {
            Intent settings = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName()));
            startActivity(settings);
        } catch (Exception e) {
            try { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); }
            catch (Exception ignored) { waitingForExactAlarmAccess = false; android.widget.Toast.makeText(this,"Allow Alarms & reminders for Papaji Wake Call in Android settings.",android.widget.Toast.LENGTH_LONG).show(); }
        }
    }
    void enableAlarm() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            waitingForNotificationPermission = true;
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 5);
            return;
        }
        if (!hasExactAlarmAccess()) { requestExactAlarmAccess(); return; }
        if (!hasFullScreenAccess()) {
            waitingForFullScreenAccess = true;
            try { startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + getPackageName()))); }
            catch (Exception e) { waitingForFullScreenAccess = false; android.widget.Toast.makeText(this,"Allow full-screen notifications for Papaji Wake Call in Android settings.",android.widget.Toast.LENGTH_LONG).show(); }
            return;
        }
        enabled = true;
        prefs.edit().putBoolean("enabled",true).putInt("hour",hour).putInt("minute",minute).apply();
        if (!AlarmReceiver.AlarmScheduler.scheduleNext(this)) {
            enabled = false; prefs.edit().putBoolean("enabled",false).apply();
            AlarmReceiver.AlarmScheduler.cancel(this);
            android.widget.Toast.makeText(this,"Android did not allow the alarm to be scheduled. Allow Alarms & reminders, then try again.",android.widget.Toast.LENGTH_LONG).show();
        } else android.widget.Toast.makeText(this,"Alarm scheduled for " + String.format(java.util.Locale.getDefault(),"%02d:%02d",hour,minute),android.widget.Toast.LENGTH_SHORT).show();
        render();
    }
    TextView text(String s, int size, int color) { TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color); t.setGravity(Gravity.CENTER); t.setPadding(8,8,8,8); return t; }
    Button button(String s, int color) { Button b=new Button(this); b.setText(s); b.setTextColor(Color.WHITE); b.setTextSize(15); b.setAllCaps(false); b.setBackgroundTintList(android.content.res.ColorStateList.valueOf(color)); return b; }
    void render() {
        LinearLayout root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL); root.setGravity(Gravity.CENTER); root.setPadding(28,30,28,30); root.setBackgroundColor(bg);
        TextView title=text("Papaji Wake Call",22,white); title.setTypeface(null,1); root.addView(title);
        TextView caption=text("Your wake-up call alarm",14,muted); root.addView(caption);
        timeView=text(String.format(java.util.Locale.getDefault(),"%02d:%02d",hour,minute),70,white); timeView.setTypeface(null,1); timeView.setPadding(8,38,8,8); root.addView(timeView);
        stateView=text(enabled?"Alarm is on · repeats daily":"Alarm is off",14,muted); root.addView(stateView);
        Button set=button("Set alarm time",Color.rgb(55,56,65)); root.addView(set); set.setOnClickListener(v->new TimePickerDialog(this,(view,h,m)->{hour=h;minute=m;prefs.edit().putInt("hour",hour).putInt("minute",minute).apply();if(enabled&&!AlarmReceiver.AlarmScheduler.scheduleNext(this)){enabled=false;prefs.edit().putBoolean("enabled",false).apply();AlarmReceiver.AlarmScheduler.cancel(this);android.widget.Toast.makeText(this,"Alarm access was removed. Turn the alarm on again to restore it.",android.widget.Toast.LENGTH_LONG).show();}render();},hour,minute,false).show());
        Button on=button(enabled?"Turn alarm off":"Turn alarm on",green); root.addView(on); on.setOnClickListener(v->{if(enabled){enabled=false;prefs.edit().putBoolean("enabled",false).apply();AlarmReceiver.AlarmScheduler.cancel(this);render();return;}if(!FaceStore.hasEnrollment(this)){android.widget.Toast.makeText(this,"Enroll your face before turning on the alarm.",android.widget.Toast.LENGTH_LONG).show();startFaceEnrollment(true);return;}enableAlarm();});
        Button face=button(FaceStore.hasEnrollment(this)?"Update my face enrollment":"Enroll my face",Color.rgb(55,56,65)); root.addView(face); face.setOnClickListener(v->startFaceEnrollment(false));
        Button test=button("Preview incoming call",Color.rgb(64,66,77)); root.addView(test); test.setOnClickListener(v->startActivity(new Intent(this,CallActivity.class).putExtra("test",true)));
        TextView note=text("Set any alarm time you want. Enroll your face here; matching runs on this phone. Your face photo is processed locally and discarded.",13,muted); note.setPadding(18,24,18,6); root.addView(note);
        setContentView(root);
    }
    void startFaceEnrollment(boolean enableAfter){Intent i=new Intent(this,FaceAuthActivity.class).putExtra(FaceAuthActivity.EXTRA_MODE,FaceAuthActivity.MODE_ENROLL).putExtra(EXTRA_ENABLE_AFTER_ENROLL,enableAfter);startActivityForResult(i,REQUEST_FACE_ENROLL);}
    @Override protected void onActivityResult(int requestCode,int resultCode,Intent data){super.onActivityResult(requestCode,resultCode,data);if(requestCode==REQUEST_FACE_ENROLL&&resultCode==RESULT_OK){if(data!=null&&data.getBooleanExtra(EXTRA_ENABLE_AFTER_ENROLL,false))enableAlarm();else {android.widget.Toast.makeText(this,"Face enrolled on this phone.",android.widget.Toast.LENGTH_LONG).show();render();}}}
    @Override protected void onResume(){
        super.onResume();
        if(waitingForExactAlarmAccess){waitingForExactAlarmAccess=false;if(hasExactAlarmAccess())enableAlarm();else android.widget.Toast.makeText(this,"Alarm access was not enabled. The alarm is still off.",android.widget.Toast.LENGTH_LONG).show();}
        else if(waitingForFullScreenAccess){waitingForFullScreenAccess=false;if(hasFullScreenAccess())enableAlarm();else android.widget.Toast.makeText(this,"Full-screen access was not enabled. The alarm is still off.",android.widget.Toast.LENGTH_LONG).show();}
        else if(enabled&&!hasExactAlarmAccess()){enabled=false;prefs.edit().putBoolean("enabled",false).apply();AlarmReceiver.AlarmScheduler.cancel(this);android.widget.Toast.makeText(this,"Android removed exact-alarm access. Turn the alarm on again to restore it.",android.widget.Toast.LENGTH_LONG).show();render();}
        else if(enabled&&!AlarmReceiver.AlarmScheduler.scheduleNext(this)){enabled=false;prefs.edit().putBoolean("enabled",false).apply();AlarmReceiver.AlarmScheduler.cancel(this);android.widget.Toast.makeText(this,"Alarm could not be restored. Check Android alarm access and try again.",android.widget.Toast.LENGTH_LONG).show();render();}
    }
    @Override public void onRequestPermissionsResult(int requestCode,String[] permissions,int[] grantResults){super.onRequestPermissionsResult(requestCode,permissions,grantResults);if(requestCode==5&&waitingForNotificationPermission){waitingForNotificationPermission=false;if(grantResults.length>0&&grantResults[0]==PackageManager.PERMISSION_GRANTED)enableAlarm();else android.widget.Toast.makeText(this,"Notifications are required for the incoming call screen. Allow them and tap Turn alarm on again.",android.widget.Toast.LENGTH_LONG).show();}}
}
