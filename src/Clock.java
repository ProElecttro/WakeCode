package dev.wakecode.alarm;

import android.app.*;
import android.content.*;
import android.os.Build;
import java.time.*;

public class Clock extends BroadcastReceiver {
    static SharedPreferences state(Context c) {
        return c.createDeviceProtectedStorageContext().getSharedPreferences("wake", Context.MODE_PRIVATE);
    }
    static PendingIntent home(Context c) {
        return PendingIntent.getActivity(c,0,new Intent(c,Home.class),PendingIntent.FLAG_IMMUTABLE);
    }
    static boolean allowed(Context c) {
        return Build.VERSION.SDK_INT<31 || c.getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }
    static boolean schedule(Context c) {
        SharedPreferences p=state(c);
        AlarmManager mgr=c.getSystemService(AlarmManager.class);
        PendingIntent fire=PendingIntent.getBroadcast(c,0,new Intent(c,Clock.class).setAction("ring"),PendingIntent.FLAG_IMMUTABLE);
        if(!p.getBoolean("daily",false) && !p.getBoolean("resume",false)){
            mgr.cancel(fire);
            return true;
        }
        if(!allowed(c)) return false;
        ZonedDateTime now=ZonedDateTime.now();
        int minutes=p.getInt("minutes",420);
        ZonedDateTime next=now.withHour(minutes/60).withMinute(minutes%60).withSecond(0).withNano(0);
        if(!next.isAfter(now)) next=next.plusDays(1);
        long when=p.getBoolean("resume",false)?System.currentTimeMillis()+3000:next.toInstant().toEpochMilli();
        try {
            mgr.setAlarmClock(new AlarmManager.AlarmClockInfo(when,home(c)),fire);
            p.edit().putLong("next",when).apply();
            return true;
        } catch(SecurityException denied){return false;}
    }
    public void onReceive(Context c,Intent intent) {
        SharedPreferences p=state(c);
        if("ring".equals(intent.getAction())){
            if(!p.getBoolean("daily",false) && !p.getBoolean("resume",false)) return;
            SharedPreferences.Editor e=p.edit().remove("resume");
            if(!p.contains("start")) e.putLong("start",System.currentTimeMillis()/1000)
                .remove("slug").remove("title").remove("status").remove("accepted");
            e.commit();
            c.startForegroundService(new Intent(c,Ring.class));
        } else if(p.contains("start") && (Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(intent.getAction()) || Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction()))) {
            p.edit().putBoolean("resume",true).apply();
        }
        schedule(c);
    }
}
