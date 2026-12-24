package com.kiara.trainingbeat;
import android.app.*;
import android.content.*;
import android.media.*;
import android.os.*;
import java.util.*;
import org.json.JSONObject;

public class WorkoutService extends Service {
 static final String START="start", PAUSE="pause", NEXT="next", BACK="back", STOP="stop";
 static final String CHANNEL="running"; static final int NOTIFY=782;
 static volatile Snapshot state=null;
 static class Snapshot {
  final Models.Plan plan;final ArrayList<Models.Stage> stages; final int index;final long left;final long elapsed,activeElapsed;final boolean paused,finished;final boolean music;
  Snapshot(Models.Plan p,ArrayList<Models.Stage> s,TimerCore t,long now,boolean music){plan=p;stages=s;index=t.index;left=t.remaining(now);elapsed=t.elapsed(now);activeElapsed=t.trainingElapsed(now);paused=t.paused;finished=t.finished;this.music=music;}
  long totalPlanSeconds(){return plan.seconds();}
  long remainingPlanSeconds(){return (Math.max(0,totalPlanSeconds()*1000L-Math.max(0,elapsed-Models.PREPARE_SECONDS*1000L))+999)/1000;}
  Models.Stage current(){return stages.get(index);}
  Models.Stage next(){return index+1<stages.size()?stages.get(index+1):null;}
  Models.Stage previousAction(){return Models.neighboringAction(stages,index,-1);}
  Models.Stage nextAction(){return Models.neighboringAction(stages,index,1);}
 }
 final Handler h=new Handler(Looper.getMainLooper()); TimerCore core;ArrayList<Models.Stage> stages;Models.Plan plan;
 SoundPool pool;int tick,countdown,finish;boolean music;int vol;long nextBeat;int lastNotified=-1;long beatsAllowedAt;PowerManager.WakeLock lock;
 final Runnable loop=new Runnable(){public void run(){update();if(core!=null&&!core.finished)h.postDelayed(this,35);}};
 @Override public void onCreate(){super.onCreate();NotificationManager n=getSystemService(NotificationManager.class);NotificationChannel channel=new NotificationChannel(CHANNEL,"训练计时",NotificationManager.IMPORTANCE_LOW);channel.setSound(null,null);channel.setShowBadge(false);n.createNotificationChannel(channel);
  pool=new SoundPool.Builder().setMaxStreams(3).setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
  tick=load("beat");countdown=load("countdown");finish=load("complete");
  lock=getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"TrainingBeat:Timer");lock.setReferenceCounted(false);
 }
 int load(String name){int id=getResources().getIdentifier(name,"raw",getPackageName());return id==0?0:pool.load(this,id,1);}
 void play(int id,float scale){if(id!=0&&vol>0)pool.play(id,vol/100f*scale,vol/100f*scale,1,0,1);}

 @Override public int onStartCommand(Intent intent,int flags,int startId){
  if(intent==null){stopSelf();return START_NOT_STICKY;}String action=intent.getAction();long now=SystemClock.elapsedRealtime();
  if(START.equals(action)){try{plan=new Models.Plan(new JSONObject(intent.getStringExtra("plan")));stages=Models.stages(plan);if(stages.isEmpty()){stopSelf();return START_NOT_STICKY;}long[] d=new long[stages.size()];for(int i=0;i<d.length;i++)d[i]=stages.get(i).seconds*1000L;core=new TimerCore(d,now);music=intent.getBooleanExtra("music",false);vol=Models.prefs(this).getInt("volume",65);if(!lock.isHeld())lock.acquire();lastNotified=-1;nextBeat=now;beatsAllowedAt=now;state=new Snapshot(plan,stages,core,now,music);startForeground(NOTIFY,notification(state));h.removeCallbacks(loop);h.post(loop);}catch(Exception e){stopSelf();}return START_NOT_STICKY;}
  if(core==null||core.finished){stopSelf();return START_NOT_STICKY;}
  if(PAUSE.equals(action)){if(core.paused){core.resume(now);if(!lock.isHeld())lock.acquire();nextBeat=now;}else{core.pause(now);if(lock.isHeld())lock.release();}lastNotified=-1;}
  else if(NEXT.equals(action)){core.skip(now);nextBeat=now;beatsAllowedAt=now;lastNotified=-1;}
  else if(BACK.equals(action)&&core.index>1){core.previous(now);nextBeat=now;beatsAllowedAt=now;lastNotified=-1;}
  else if(STOP.equals(action)){state=null;stopForeground(true);stopSelf();return START_NOT_STICKY;}
  update();return START_NOT_STICKY;
 }
 void update(){if(core==null)return;long now=SystemClock.elapsedRealtime();if(core.advance(now)){nextBeat=now;lastNotified=-1;}
  state=new Snapshot(plan,stages,core,now,music);
  if(core.finished){play(finish,1);if(lock.isHeld())lock.release();h.removeCallbacks(loop);Notification n=notification(state);stopForeground(false);getSystemService(NotificationManager.class).notify(NOTIFY,n);h.postDelayed(()->{stopSelf();},1200);return;}
  if(!core.paused){Models.Stage s=state.current();if(core.countdownCue(now)>0){play(countdown,1);beatsAllowedAt=now+170;}
   if(s.bpm>0&&now>=nextBeat){long interval=60000L/s.bpm;nextBeat=now+(interval-((now-nextBeat)%interval));if(now>=beatsAllowedAt)play(tick,0.58f);}
  }
  int seconds=(int)((state.left+999)/1000);if(seconds!=lastNotified){lastNotified=seconds;getSystemService(NotificationManager.class).notify(NOTIFY,notification(state));}
 }
 Notification notification(Snapshot s){Models.Stage current=s.current();Models.Stage next=s.next();Intent open=new Intent(this,MainActivity.class).putExtra("training",true).setFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_ACTIVITY_CLEAR_TOP);PendingIntent pi=PendingIntent.getActivity(this,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
  Notification.Builder b=new Notification.Builder(this,CHANNEL).setSmallIcon(android.R.drawable.ic_media_play).setContentTitle(s.finished?"训练完成":current.name+" · "+Models.clock((s.left+999)/1000)).setContentText(s.finished?s.plan.name:(s.paused?"已暂停 · ":"")+"下一个："+(next==null?"完成":next.name)).setContentIntent(pi).setOnlyAlertOnce(true).setOngoing(!s.finished).setShowWhen(false).setColor(0xffc7fa78);
  if(!s.finished){b.addAction(android.R.drawable.ic_media_pause,s.paused?"继续":"暂停",action(PAUSE,1));b.addAction(android.R.drawable.ic_media_next,"下一项",action(NEXT,2));b.addAction(android.R.drawable.ic_menu_close_clear_cancel,"结束",action(STOP,3));}
  return b.build();
 }
 PendingIntent action(String action,int code){return PendingIntent.getService(this,code,new Intent(this,WorkoutService.class).setAction(action),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
 @Override public IBinder onBind(Intent i){return null;}
 @Override public void onDestroy(){h.removeCallbacksAndMessages(null);if(lock!=null&&lock.isHeld())lock.release();if(pool!=null)pool.release();if(state!=null&&!state.finished)state=null;super.onDestroy();}
}
