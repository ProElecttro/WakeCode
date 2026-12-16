package dev.wakecode.alarm;

import android.app.*;
import android.content.*;
import android.media.*;
import android.os.*;
import org.json.*;
import java.util.concurrent.*;

public class Ring extends Service {
    static final String CHANNEL="alarm";
    static void channel(Context c){
        NotificationChannel ch=new NotificationChannel(CHANNEL,"Daily alarm",NotificationManager.IMPORTANCE_HIGH);
        ch.setSound(null,null);
        c.getSystemService(NotificationManager.class).createNotificationChannel(ch);
    }
    static MediaPlayer sound(Context c,boolean loop){
        AudioAttributes attr=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
        MediaPlayer mp=MediaPlayer.create(c,R.raw.buzzer,attr,0);
        if(mp!=null){
            try {
                mp.setLooping(loop);
                mp.start();
            } catch(RuntimeException failure){
                mp.release();
                if(loop) throw failure;
                return null;
            }
        }
        return mp;
    }
    SharedPreferences p;
    MediaPlayer player;
    Ringtone fallback;
    PowerManager.WakeLock lock;
    final ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor();
    final Handler main=new Handler(Looper.getMainLooper());
    ScheduledFuture<?> pending;
    volatile boolean closed;
    long start;
    public IBinder onBind(Intent i){return null;}
    public int onStartCommand(Intent i,int flags,int id){
        p=Clock.state(this);
        if(!p.contains("start")){stopSelf();return START_NOT_STICKY;}
        if(start==0){
            start=p.getLong("start",0);
            channel(this);
            PendingIntent show=Clock.home(this);
            startForeground(1,new Notification.Builder(this,CHANNEL)
                .setSmallIcon(R.drawable.bell).setCategory(Notification.CATEGORY_ALARM)
                .setOngoing(true).setVisibility(Notification.VISIBILITY_PUBLIC)
                .setContentTitle("WakeCode  •  Alarm ringing")
                .setContentText("Submit the daily problem to stop the alarm.")
                .setContentIntent(show).setFullScreenIntent(show,true).build());
            lock=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"WakeCode:verify");
            lock.acquire();
            keepRinging.run();
        }
        if(pending!=null) pending.cancel(false);
        pending=worker.scheduleWithFixedDelay(this::verify,0,25,TimeUnit.SECONDS);
        return START_STICKY;
    }
    // Playback recovery runs independently of the network worker.
    final Runnable keepRinging=new Runnable(){
        public void run(){
            if(closed || p.getLong("start",0)!=start) return;
            try {
                if(player!=null && player.isPlaying()) return;
                if(player!=null){
                    player.release();
                    player=null;
                }
                if(fallback!=null && fallback.isPlaying()) return;
                try {
                    player=sound(Ring.this,true);
                    if(player!=null){
                        player.setOnErrorListener((failed,what,extra)->{
                            if(player==failed){
                                player=null;
                                failed.release();
                                main.removeCallbacks(this);
                                main.postDelayed(this,500);
                            }
                            return true;
                        });
                        return;
                    }
                } catch(RuntimeException failed){
                    android.util.Log.w("WakeCode","Buzzer unavailable",failed);
                }
                if(fallback==null){
                    fallback=RingtoneManager.getRingtone(Ring.this,
                        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM));
                }
                if(fallback!=null){
                    if(Build.VERSION.SDK_INT>=28) fallback.setLooping(true);
                    fallback.play();
                }
            } catch(RuntimeException failed){
                android.util.Log.w("WakeCode","Retrying alarm playback",failed);
                if(player!=null) player.release();
                player=null;
                fallback=null;
            } finally {
                main.postDelayed(this,1000);
            }
        }
    };
    void verify(){
        if(closed || p.getLong("start",0)!=start) return;
        p.edit().putString("status","Checking LeetCode…").apply();
        try{
            JSONObject data=Check.fetch();
            if(closed || p.getLong("start",0)!=start) return;
            String slug=p.getString("slug",null);
            if(slug==null){
                JSONObject q=Check.daily(data);
                slug=q.getString("titleSlug");
                if(!slug.matches("[a-z0-9-]+")) throw new IllegalArgumentException();
                p.edit().putString("slug",slug).putString("title",q.getString("title")).commit();
            }
            if(Check.accepted(data,slug,start)){
                main.post(()->{
                    if(!closed && p.getLong("start",0)==start){
                        p.edit().remove("start").remove("status").remove("resume")
                            .putLong("accepted",System.currentTimeMillis()).commit();
                        stopSelf();
                    }
                });
            }else p.edit().putString("status","Waiting for Accepted  ·  Checking every 25 seconds").apply();
        } catch(Exception e){
            if(!closed) p.edit().putString("status","Couldn’t verify. Check your connection. Retrying in 25 seconds.").apply();
        }
    }
    public void onDestroy(){
        closed=true;
        main.removeCallbacks(keepRinging);
        worker.shutdownNow();
        if(player!=null) player.release();
        if(fallback!=null) fallback.stop();
        if(lock!=null && lock.isHeld()) lock.release();
        super.onDestroy();
    }
}
