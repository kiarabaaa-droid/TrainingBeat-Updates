package com.kiara.trainingbeat;
/** Monotonic timing engine; no Android dependencies. All times in milliseconds. */
final class TimerCore {
 final long[] durations; int index=0; long end,remaining; boolean paused=false,finished=false; private int countdownMask=0;
 TimerCore(long[] durations,long now){if(durations.length==0)throw new IllegalArgumentException("empty");this.durations=durations.clone();for(long n:durations)if(n<1)throw new IllegalArgumentException("duration");remaining=durations[0];end=now+remaining;}
 long remaining(long now){return finished?0:paused?remaining:Math.max(0,end-now);}
 void pause(long now){if(!finished&&!paused){advance(now);if(!finished){remaining=remaining(now);paused=true;}}}
 void resume(long now){if(paused&&!finished){end=now+remaining;paused=false;}}
 boolean advance(long now){if(paused||finished)return false;boolean changed=false;while(now>=end&&!finished){changed=true;countdownMask=0;if(++index>=durations.length){index=durations.length-1;finished=true;}else end+=durations[index];}return changed;}
 void skip(long now){if(finished)return;countdownMask=0;if(++index>=durations.length){index=durations.length-1;finished=true;return;}remaining=durations[index];end=now+remaining;}
 void previous(long now){if(finished)return;countdownMask=0;index=Math.max(0,index-1);remaining=durations[index];end=now+remaining;}
 /** Emit each 3, 2, 1 second cue exactly once in the current stage.
  * Pause does not replay a cue; skipped time does not create a burst of missed cues.
  */
 int countdownCue(long now){
  if(paused||finished)return 0;
  long left=remaining(now);
  if(left<=0||left>3000)return 0;
  int second=(int)((left+999)/1000),bit=1<<second;
  if((countdownMask&bit)!=0)return 0;
  countdownMask|=bit;return second;
 }
 long elapsed(long now){long n=0;for(int i=0;i<index;i++)n+=durations[i];return n+(finished?durations[index]:durations[index]-remaining(now));}
}
