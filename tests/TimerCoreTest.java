package com.kiara.trainingbeat;
public class TimerCoreTest{
 static void check(boolean b){if(!b)throw new AssertionError("failed");}
 public static void main(String[] args){
  TimerCore t=new TimerCore(new long[]{1000,2000,3000},100);
  check(t.remaining(100)==1000);t.pause(500);check(t.remaining(5000)==600);t.resume(5000);check(!t.advance(5599));check(t.advance(5600));check(t.index==1&&t.remaining(5600)==2000);
  t.skip(5700);check(t.index==2&&t.remaining(5700)==3000);t.previous(5800);check(t.index==1&&t.remaining(5800)==2000);
  t.pause(5900);t.skip(6000);check(t.paused&&t.index==2&&t.remaining(9000)==3000);t.resume(9000);check(t.advance(12000)&&t.finished&&t.elapsed(12000)==6000);
  TimerCore t2=new TimerCore(new long[]{100,200,300},0);check(t2.advance(500)&&t2.index==2&&t2.remaining(500)==100);check(t2.advance(600)&&t2.finished);System.out.println("TimerCore: all assertions passed");
 }
}
