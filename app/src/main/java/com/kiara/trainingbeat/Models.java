package com.kiara.trainingbeat;
import android.content.Context;
import android.content.SharedPreferences;
import org.json.*;
import java.util.*;

final class Models {
 static final int PREPARE_SECONDS=10;
 static final class Move {
  String id=UUID.randomUUID().toString(),name="动作",note="",image="";
  int seconds=30, bpm=60, rest=10;
  boolean photo=true;
  Move(){}
  Move(String n,String desc,int sec,int b,int r){name=n;note=desc;seconds=sec;bpm=b;rest=r;}
  Move(JSONObject j){id=j.optString("id",id);name=j.optString("name","动作");note=j.optString("note","");image=j.optString("image","");seconds=clamp(j.optInt("seconds",30),1,3600);rest=clamp(j.optInt("rest",0),0,3600);bpm=clamp(j.optInt("bpm",60),0,240);photo=j.optBoolean("photo",true);}
  JSONObject json(){JSONObject j=new JSONObject();try{j.put("id",id).put("name",name).put("note",note).put("image",image).put("seconds",seconds).put("bpm",bpm).put("rest",rest).put("photo",photo);}catch(Exception e){throw new IllegalStateException(e);}return j;}
 }
 static final class Plan {
  String id=UUID.randomUUID().toString(), name="我的训练";int rounds=1;
  ArrayList<Move> moves=new ArrayList<>();
  Plan(){}
  Plan(JSONObject j){id=j.optString("id",id);name=j.optString("name",name);rounds=clamp(j.optInt("rounds",1),1,50);JSONArray a=j.optJSONArray("moves");if(a!=null)for(int i=0;i<a.length();i++)if(a.optJSONObject(i)!=null)moves.add(new Move(a.optJSONObject(i)));}
  JSONObject json(){JSONObject j=new JSONObject();JSONArray a=new JSONArray();for(Move m:moves)a.put(m.json());try{j.put("id",id).put("name",name).put("rounds",rounds).put("moves",a);}catch(Exception e){throw new IllegalStateException(e);}return j;}
  long seconds(){long s=0;for(Move m:moves)s+=m.seconds+m.rest;return s*rounds-(moves.isEmpty()?0:moves.get(moves.size()-1).rest);}
 }
 static final class Stage {
  final String name,note,image; final int seconds,bpm,round,move; final boolean rest,photo,prepare;
  Stage(Move m,int round,int move,boolean rest){this.round=round;this.move=move;this.rest=rest;this.prepare=false;name=rest?"休息":m.name; note=rest?"放松，准备下一项":m.note;image=rest?"":m.image;seconds=rest?m.rest:m.seconds;bpm=rest?0:m.bpm;photo=!rest&&m.photo;}
  private Stage(){name="准备开始";note="调整站姿，准备第一个动作";image="";seconds=PREPARE_SECONDS;bpm=0;round=0;move=0;rest=false;photo=false;prepare=true;}
 }
 static ArrayList<Stage> stages(Plan p){ArrayList<Stage> result=new ArrayList<>();if(!p.moves.isEmpty())result.add(new Stage());for(int r=0;r<p.rounds;r++)for(int m=0;m<p.moves.size();m++){Move a=p.moves.get(m);result.add(new Stage(a,r+1,m+1,false));if(a.rest>0 && !(r==p.rounds-1&&m==p.moves.size()-1))result.add(new Stage(a,r+1,m+1,true));}return result;}
 /** The neighboring exercise, ignoring prep and rest intervals. */
 static Stage neighboringAction(java.util.List<Stage> stages,int index,int direction){
  if(direction!=1&&direction!=-1)throw new IllegalArgumentException("direction");
  for(int n=index+direction;n>=0&&n<stages.size();n+=direction){Stage s=stages.get(n);if(!s.prepare&&!s.rest)return s;}return null;
 }
 static int clamp(int x,int a,int b){return Math.min(b,Math.max(a,x));}
 static SharedPreferences prefs(Context c){return c.getSharedPreferences("training",Context.MODE_PRIVATE);}
 static ArrayList<Plan> load(Context c){
  ArrayList<Plan> result=new ArrayList<>();
  String source=prefs(c).getString("plans",null);
  if(source!=null){try{JSONArray a=new JSONArray(source);for(int i=0;i<a.length();i++)result.add(new Plan(a.getJSONObject(i)));return result;}catch(Exception ignored){}}
  Plan p=new Plan();p.name="轻松夜练";p.moves.add(new Move("原地踏步","自然摆臂，保持舒适节奏",40,80,15));p.moves.add(new Move("深蹲","按自己的能力调整动作幅度",30,36,15));p.moves.add(new Move("站姿拉伸","放松身体，保持自然呼吸",30,0,0));result.add(p);return result;
 }
 static void save(Context c,ArrayList<Plan> plans){JSONArray a=new JSONArray();for(Plan p:plans)a.put(p.json());prefs(c).edit().putString("plans",a.toString()).apply();}
 static String clock(long sec){return String.format(Locale.ROOT,"%02d:%02d",sec/60,sec%60);}
}
