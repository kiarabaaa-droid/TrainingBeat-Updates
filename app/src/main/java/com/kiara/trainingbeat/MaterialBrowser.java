package com.kiara.trainingbeat;

import android.app.*;
import java.io.IOException;
import java.util.*;

/** Fetch and import only on an explicit library action. All network and file work is off the UI thread. */
final class MaterialBrowser {
 private final MainActivity a;
 private SignedUpdate.Job job;
 private ProgressDialog dialog;
 MaterialBrowser(MainActivity a){this.a=a;}
 private boolean alive(){return !a.isFinishing()&&!a.isDestroyed();}
 private void clear(){if(dialog!=null){dialog.dismiss();dialog=null;}job=null;}
 private void cancel(){if(job!=null)job.cancel();clear();}
 private void start(SignedUpdate.Job next,String title,String hint,int total){
  cancel();job=next;dialog=new ProgressDialog(a);dialog.setTitle(title);dialog.setMessage(hint);dialog.setCancelable(true);
  if(total>0){dialog.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);dialog.setMax(total);}else dialog.setIndeterminate(true);
  dialog.setButton(ProgressDialog.BUTTON_NEGATIVE,"取消",(d,w)->cancel());dialog.setOnCancelListener(d->cancel());dialog.show();
 }
 private void message(String title,String s){if(alive())new AlertDialog.Builder(a).setTitle(title).setMessage(s).setPositiveButton("知道了",null).show();}
 private void fail(SignedUpdate.Job next,Exception e){a.runOnUiThread(()->{if(next==job&&alive()){clear();message("素材库操作失败",e instanceof IOException&&e.getMessage()!=null?e.getMessage():"素材无效或网络异常，请稍后重试。");}});}
 void open(){
  if(job!=null||!alive())return;String base;try{base=MaterialLibrary.base(a.repo(),a.branch());}catch(Exception e){message("仓库设置无效",e.getMessage());return;}
  SignedUpdate.Job next=new SignedUpdate.Job();start(next,"在线素材库","正在获取并校验最新训练素材…",0);
  new Thread(()->{try{ArrayList<MaterialLibrary.Entry> list=MaterialLibrary.list(a.getApplicationContext(),next,base);a.runOnUiThread(()->{
   if(next!=job||!alive())return;clear();if(list.isEmpty()){message("在线素材库","暂无可下载的训练计划。以后添加素材后，打开此处即可同步。");return;}
   String[] names=new String[list.size()];for(int i=0;i<list.size();i++){MaterialLibrary.Entry e=list.get(i);names[i]=e.name+"\n"+e.count+" 个训练段 · "+Models.clock(e.seconds);}
   new AlertDialog.Builder(a).setTitle("在线素材库").setItems(names,(d,w)->preview(base,list.get(w))).setNegativeButton("关闭",null).setNeutralButton("刷新",(d,w)->open()).show();
  });}catch(Exception e){fail(next,e);}},"material-index").start();
 }
 private void preview(String base,MaterialLibrary.Entry entry){
  SignedUpdate.Job next=new SignedUpdate.Job();start(next,"加载训练计划","校验动作与照片信息…",0);
  new Thread(()->{try{MaterialLibrary.Preview p=MaterialLibrary.preview(next,base,entry);a.runOnUiThread(()->{
   if(next!=job||!alive())return;clear();StringBuilder text=new StringBuilder(entry.description).append("\n\n").append(entry.count).append(" 个训练段 · ").append(Models.clock(entry.seconds)).append(" · ").append(p.assets.size()).append(" 张动作图\n\n");
   long sec=0;for(int i=0;i<p.plan.moves.size();i++){Models.Move m=p.plan.moves.get(i);text.append(String.format(Locale.ROOT,"%02d  %s  %s  %s秒\n",i+1,Models.clock(sec),m.name,m.seconds));sec+=m.seconds+m.rest;}
   text.append("\n导入后可编辑动作、时长、照片和节拍；计划和照片保存在本机，不覆盖原有计划。以后打开素材库可获取新增内容。");
   new AlertDialog.Builder(a).setTitle(entry.name).setMessage(text).setNegativeButton("返回",(d,w)->open()).setPositiveButton("导入训练",(d,w)->download(base,p)).show();
  });}catch(Exception e){fail(next,e);}},"material-preview").start();
 }
 private void download(String base,MaterialLibrary.Preview p){
  SignedUpdate.Job next=new SignedUpdate.Job();start(next,"导入训练","下载动作图并校验 SHA-256…",p.assets.size());
  new Thread(()->{try{MaterialLibrary.Imported imported=MaterialLibrary.copyPlan(a.getApplicationContext(),next,base,p,(done,total)->a.runOnUiThread(()->{if(next==job&&dialog!=null){dialog.setProgress(done);dialog.setMessage("已下载 "+done+" / "+total+" 张动作图");}}));a.runOnUiThread(()->{
   if(next!=job||!alive()){imported.discard();return;}clear();a.plans.add(imported.plan);a.selected=imported.plan;a.persist();a.setPage(1);a.toast("训练计划已导入，可离线使用");
  });}catch(Exception e){fail(next,e);}},"material-import").start();
 }
 void destroy(){cancel();}
}
