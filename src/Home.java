package dev.wakecode.alarm;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.text.SimpleDateFormat;
import java.util.*;

public class Home extends Activity implements SharedPreferences.OnSharedPreferenceChangeListener {
    static final int BG=0xff101311, PANEL=0xff212622, LIME=0xffd4ff52, WHITE=0xfff6f8ef, SOFT=0xffbec7bc, HOT=0xffff895e;
    LinearLayout body;
    SharedPreferences p;
    MediaPlayer preview;
    TextView volume;
    void refreshVolume(){
        if(volume==null)return;
        AudioManager audio=getSystemService(AudioManager.class);
        int vol=audio.getStreamVolume(AudioManager.STREAM_ALARM);
        volume.setText("Alarm volume   "+vol+" / "+audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)+"   ·   Use volume keys");
        volume.setTextColor(vol==0?HOT:SOFT);
    }
    public boolean dispatchKeyEvent(KeyEvent event){
        boolean handled=super.dispatchKeyEvent(event);
        if(volume!=null) volume.postDelayed(this::refreshVolume,150);
        return handled;
    }
    int minutes;
    int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    void add(View v,int gap){
        LinearLayout.LayoutParams l=new LinearLayout.LayoutParams(-1,-2);
        l.topMargin=dp(gap);
        body.addView(v,l);
    }
    TextView label(String text,int size,int color,int gap){
        TextView t=new TextView(this);
        t.setText(text);
        t.setTextColor(color);
        t.setTextSize(size);
        t.setTypeface(Typeface.create(size>=22?"sans-serif-medium":"sans-serif",0));
        t.setLineSpacing(0,1.08f);
        add(t,gap);
        return t;
    }
    void action(String text,int color,Runnable fn){
        Button b=new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setTextColor(color==PANEL?WHITE:BG);
        b.setPadding(dp(12),dp(14),dp(12),dp(14));
        GradientDrawable shape=new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(16));
        b.setBackground(new RippleDrawable(android.content.res.ColorStateList.valueOf(0x33777777),shape,null));
        b.setOnClickListener(v->fn.run());
        add(b,12);
    }
    public void onCreate(Bundle saved){
        super.onCreate(saved);
        p=Clock.state(this);
        Ring.channel(this);
        setVolumeControlStream(AudioManager.STREAM_ALARM);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
    }
    public void onResume(){
        super.onResume();
        p.registerOnSharedPreferenceChangeListener(this);
        if(p.contains("start")) startForegroundService(new Intent(this,Ring.class));
        else if(p.getBoolean("daily",false) && p.getLong("next",0)<System.currentTimeMillis()-60000) Clock.schedule(this);
        draw();
    }
    public void onPause(){
        p.unregisterOnSharedPreferenceChangeListener(this);
        releasePreview();
        super.onPause();
    }
    void releasePreview(){
        if(preview!=null){preview.release();preview=null;}
    }
    public void onSharedPreferenceChanged(SharedPreferences prefs,String key){
        if("start".equals(key)||"status".equals(key)||"title".equals(key))draw();
    }
    void open(Intent i){
        try{startActivity(i);}catch(ActivityNotFoundException e){Toast.makeText(this,"No app available to open this link",Toast.LENGTH_LONG).show();}
    }
    void setting(String name){open(new Intent(name,Uri.parse("package:"+getPackageName())));}
    String format(long ms,String pattern){return new SimpleDateFormat(pattern,Locale.ENGLISH).format(new Date(ms));}
    void draw(){
        boolean live=p.contains("start");
        if(live) releasePreview();
        if(Build.VERSION.SDK_INT>=27){setShowWhenLocked(live);setTurnScreenOn(live);}
        else if(live)getWindow().addFlags(0x00280000);
        else getWindow().clearFlags(0x00280000);
        ScrollView root=new ScrollView(this);
        root.setBackgroundColor(BG);
        root.setOnApplyWindowInsetsListener((v,in)->{
            if(Build.VERSION.SDK_INT>=35){
                Insets bar=in.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(bar.left,bar.top,bar.right,bar.bottom);
            }
            return in;
        });
        body=new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(24),dp(28),dp(24),dp(32));
        root.addView(body);
        setContentView(root);
        label("</>   WAKECODE",15,LIME,0).setLetterSpacing(.13f);
        label("LeetCode   /   "+Check.USER,15,SOFT,6);
        if(live){
            label("RINGING   •   SINCE "+format(p.getLong("start",0)*1000,"HH:mm"),14,HOT,42);
            label(p.getString("title","Daily challenge"),30,WHITE,12);
            label("Submit a new solution with an Accepted verdict to silence the alarm. You can use any device.",17,SOFT,14);
            String slug=p.getString("slug","");
            action("Open LeetCode   ↗",LIME,()->open(new Intent(Intent.ACTION_VIEW,Uri.parse("https://leetcode.com/"+(slug.isEmpty()?"problemset/":"problems/"+slug+"/")))));
            action("Check submission now",PANEL,()->{
                if(p.contains("start"))startForegroundService(new Intent(this,Ring.class));
            });
            label(p.getString("status","Connecting to LeetCode…"),15,HOT,18);
            return;
        }
        boolean armed=p.getBoolean("daily",false);
        minutes=p.getInt("minutes",420);
        label(armed?"DAILY   /   ON":"DAILY   /   OFF",14,armed?LIME:SOFT,36).setLetterSpacing(.12f);
        TextView t=label(String.format(Locale.US,"%02d:%02d",minutes/60,minutes%60),72,WHITE,0);
        t.setLetterSpacing(-.04f);
        Runnable pick=()->new TimePickerDialog(this,(view,h,m)->{
            if(p.contains("start"))return;
            p.edit().putInt("minutes",60*h+m).apply();
            Clock.schedule(this);
            draw();
        },minutes/60,minutes%60,true).show();
        t.setOnClickListener(v->pick.run());
        NotificationManager nm=getSystemService(NotificationManager.class);
        boolean exact=Clock.allowed(this);
        boolean notify=nm.areNotificationsEnabled() && nm.getNotificationChannel(Ring.CHANNEL).getImportance()>0;
        label(armed && exact?"Next alarm   •   "+format(p.getLong("next",0),"EEE, d MMM  ·  HH:mm"):"Every day   •   Local time",16,SOFT,0);
        action("Change time",PANEL,pick);
        if(!notify)action("Allow alarm notifications",HOT,()->{
            if(Build.VERSION.SDK_INT>=33 && shouldRequest())requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"},1);
            else setting(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
        });
        if(!exact)action("Allow alarms & reminders",HOT,()->setting(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM));
        if(armed || (notify && exact))action(armed?"Turn off daily alarm":"Turn on daily alarm",LIME,()->{
            if(p.contains("start"))return;
            p.edit().putBoolean("daily",!armed).apply();
            if(!Clock.schedule(this))p.edit().putBoolean("daily",false).apply();
            draw();
        });
        if(Build.VERSION.SDK_INT>=34 && !nm.canUseFullScreenIntent())
            action("Allow lock screen pop-up",PANEL,()->setting(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT));
        label("The rule",22,WHITE,28);
        label("Once it rings, solve the LeetCode daily and submit it as "+Check.USER+". Only a new Accepted result counts. Internet required.",16,SOFT,6);
        volume=label("",14,SOFT,18);
        refreshVolume();
        action("Preview harsh buzzer   •   1.4 s",PANEL,()->{
            releasePreview();
            preview=Ring.sound(this,false);
            if(preview!=null)preview.setOnCompletionListener(mp->releasePreview());
        });
        if(p.contains("accepted"))label("Accepted   •   "+format(p.getLong("accepted",0),"d MMM, HH:mm")+"\n"+p.getString("title",""),16,LIME,22);
    }
    boolean shouldRequest(){
        String permission="android.permission.POST_NOTIFICATIONS";
        if(checkSelfPermission(permission)==0)return false;
        boolean first=!p.getBoolean("asked",false);
        p.edit().putBoolean("asked",true).apply();
        return first||shouldShowRequestPermissionRationale(permission);
    }
    public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
        super.onRequestPermissionsResult(request,permissions,results);
        draw();
    }
}
