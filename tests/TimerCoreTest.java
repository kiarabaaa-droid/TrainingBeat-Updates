package com.kiara.trainingbeat;
public class TimerCoreTest{
 static void check(boolean b){if(!b)throw new AssertionError("failed");}
 public static void main(String[] args){
  TimerCore t=new TimerCore(new long[]{1000,2000,3000},100);
  check(t.remaining(100)==1000);t.pause(500);check(t.remaining(5000)==600);t.resume(5000);check(!t.advance(5599));check(t.advance(5600));check(t.index==1&&t.remaining(5600)==2000);
  t.skip(5700);check(t.index==2&&t.remaining(5700)==3000);t.previous(5800);check(t.index==1&&t.remaining(5800)==2000);
  t.pause(5900);t.skip(6000);check(t.paused&&t.index==2&&t.remaining(9000)==3000);t.resume(9000);check(t.advance(12000)&&t.finished&&t.elapsed(12000)==6000);
  TimerCore t2=new TimerCore(new long[]{100,200,300},0);check(t2.advance(500)&&t2.index==2&&t2.remaining(500)==100);check(t2.advance(600)&&t2.finished);// Exact 3-2-1 countdown: no 5s or extra transition prompt.
  TimerCore cue=new TimerCore(new long[]{10000,15000,2000},0);
  check(cue.countdownCue(0)==0&&cue.countdownCue(5000)==0&&cue.countdownCue(6999)==0);
  check(cue.countdownCue(7000)==3&&cue.countdownCue(7100)==0);
  cue.pause(7500);check(cue.countdownCue(9000)==0);cue.resume(9000);
  check(cue.countdownCue(9000)==0&&cue.countdownCue(9500)==2&&cue.countdownCue(9600)==0);
  check(cue.countdownCue(10500)==1&&cue.countdownCue(11499)==0);
  check(cue.advance(11500)&&cue.countdownCue(11500)==0);
  check(cue.countdownCue(23500)==3&&cue.countdownCue(24500)==2&&cue.countdownCue(25500)==1);
  check(cue.advance(26500)&&cue.countdownCue(26500)==2&&cue.countdownCue(27500)==1);
  check(cue.advance(28500)&&cue.finished&&cue.countdownCue(28500)==0);
  TimerCore jumps=new TimerCore(new long[]{10000,3000},0);
  check(jumps.countdownCue(9000)==1&&jumps.countdownCue(9001)==0);
  jumps.skip(9002);check(jumps.countdownCue(9002)==3);
  jumps.previous(9003);check(jumps.countdownCue(9003)==0&&jumps.countdownCue(16003)==3);
  TimerCore active=new TimerCore(new long[]{10000,15000,30000},0);
  check(active.trainingElapsed(8000)==0);
  check(active.advance(10000)&&active.trainingElapsed(11500)==1500);
  active.pause(12000);check(active.trainingElapsed(20000)==2000);
  active.resume(20000);check(active.trainingElapsed(23000)==5000);
  active.skip(23000);check(active.trainingElapsed(25000)==7000);
  active.previous(25000);check(active.trainingElapsed(25000)==7000);
  check(active.advance(40000)&&active.trainingElapsed(40000)==22000);
  check(active.advance(70000)&&active.finished&&active.trainingElapsed(80000)==52000);
  TimerCore skippedPrep=new TimerCore(new long[]{10000,5000},0);skippedPrep.skip(3000);check(skippedPrep.trainingElapsed(4000)==1000);
  System.out.println("TimerCore: all assertions passed");
 }
}
