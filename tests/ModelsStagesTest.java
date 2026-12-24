package com.kiara.trainingbeat;
import java.util.ArrayList;
public class ModelsStagesTest {
 static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
 public static void main(String[] args){
  Models.Plan p=new Models.Plan();
  check(Models.stages(p).isEmpty(),"empty plan");
  p.rounds=3;
  p.moves.add(new Models.Move("动作一","",15,100,0));
  Models.Move m=new Models.Move("高抬腿","",30,100,5);m.image="photo.jpg";p.moves.add(m);
  ArrayList<Models.Stage> stages=Models.stages(p);
  check(stages.size()==9,"one prep, six moves, two rests");
  Models.Stage prep=stages.get(0);
  check(prep.prepare&&prep.seconds==10&&prep.bpm==0&&!prep.photo,"silent 10-second prep");
  check(stages.get(1).name.equals("动作一")&&stages.get(1).round==1,"first actual movement");
  check(stages.get(2).image.equals("photo.jpg")&&stages.get(2).bpm==100,"preserve assets and BPM");
  check(Models.neighboringAction(stages,0,-1)==null,"no action before prep");
  check(Models.neighboringAction(stages,0,1)==stages.get(1),"prep shows first actual exercise");
  check(Models.neighboringAction(stages,2,1)==stages.get(4),"next action skips rest");
  check(Models.neighboringAction(stages,4,-1)==stages.get(2),"previous action skips rest");
  check(Models.neighboringAction(stages,8,1)==null,"no exercise after final action");
  long[] durations=new long[stages.size()];int prepCount=0;long sum=0;
  for(int i=0;i<stages.size();i++){Models.Stage s=stages.get(i);if(s.prepare)prepCount++;durations[i]=s.seconds*1000L;sum+=s.seconds;}
  check(prepCount==1&&sum==p.seconds()+10,"prep occurs once before all rounds and is extra");
  TimerCore timer=new TimerCore(durations,0);
  check(timer.remaining(0)==10000&&!timer.advance(9999),"initial full countdown");
  timer.pause(4000);check(timer.paused&&timer.remaining(15000)==6000,"pause during prep");
  timer.resume(15000);check(!timer.advance(20999)&&timer.advance(21000)&&timer.index==1,"resume transitions to first move");
  check(timer.remaining(21000)==15000,"first move duration unchanged");
  TimerCore skipped=new TimerCore(durations,0);skipped.skip(1000);check(skipped.index==1&&skipped.remaining(1000)==15000,"skip prep");
  System.out.println("ModelsStages: all assertions passed");
 }
}
