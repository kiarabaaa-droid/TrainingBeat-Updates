package com.kiara.trainingbeat;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.*;
import android.util.Rational;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;

public class MainActivity extends Activity {
 static final int BG=0xff101313, PANEL=0xff1c2420, CARD=0xff232d27, LIME=0xffc7fa78, WHITE=0xfff4f6ef, MUTED=0xffa3b4a9, LINE=0xff34453b, WARM=0xfff5c18b;
 static final String DEFAULT_REPO="kiarabaaa-droid/TrainingBeat-Updates";
 static final int PICK=500, NOTIFY_PERMISSION=501; 
 ArrayList<Models.Plan> plans; Models.Plan selected; int page=0; boolean music=false;
 LinearLayout root,body,nav,workContent; ScrollView scroll; TextView timerText,activeTimeText,totalRemainingText,pauseButton; Ring ring; ClockFace clockFace;
 boolean fullClock=true, immersive=false, workoutWindow=false, orientationLocked=false; int workoutOrientation=ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
 Handler ui=new Handler(Looper.getMainLooper()); int prevStage=-3; boolean prevPaused=false,prevFinish=false; boolean activePage=false;
 Models.Move editingMove; Models.Plan editingPlan; int editingIndex; TextView editPhotoLabel; ImageView editPreview; String pickedTemp="";
 MediaPlayer previewPlayer;
 AppUpdater updater;
 MaterialBrowser materialBrowser;
 final Runnable refresh=new Runnable(){public void run(){if(activePage||isInPictureInPictureMode())refreshWorkout();ui.postDelayed(this,100);}};
 @Override public void onCreate(Bundle saved){super.onCreate(saved);updater=new AppUpdater(this);materialBrowser=new MaterialBrowser(this);getWindow().setStatusBarColor(BG);getWindow().setNavigationBarColor(BG);setVolumeControlStream(android.media.AudioManager.STREAM_MUSIC);plans=Models.load(this);selectSaved();music=Models.prefs(this).getBoolean("music",false);if(WorkoutService.state!=null&&!WorkoutService.state.finished){page=2;}render();ui.post(refresh);}
 void selectSaved(){selected=null;String id=Models.prefs(this).getString("selected","");for(Models.Plan p:plans)if(p.id.equals(id))selected=p;if(selected==null&&!plans.isEmpty())selected=plans.get(0);}
 void persist(){Models.save(this,plans);Models.prefs(this).edit().putString("selected",selected==null?"":selected.id).apply();}
 @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);if(i.getBooleanExtra("training",false)){page=2;render();}}
 @Override public void onConfigurationChanged(Configuration config){super.onConfigurationChanged(config);if(page==2||isInPictureInPictureMode())render();}
 @Override public void onWindowFocusChanged(boolean focus){super.onWindowFocusChanged(focus);if(focus&&immersive&&workoutWindow)applyBars(true);}
 @Override protected void onResume(){super.onResume();if(updater!=null)updater.resume();}
 @Override protected void onDestroy(){if(updater!=null)updater.destroy();if(materialBrowser!=null)materialBrowser.destroy();ui.removeCallbacksAndMessages(null);if(previewPlayer!=null)previewPlayer.release();super.onDestroy();}
 int dp(float x){return (int)(getResources().getDisplayMetrics().density*x+0.5f);}
 LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
 LinearLayout horizontal(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
 GradientDrawable rounded(int color,int radius){GradientDrawable d=new GradientDrawable();d.setColor(color);d.setCornerRadius(dp(radius));return d;}
 GradientDrawable border(int fill,int radius,int stroke){GradientDrawable d=rounded(fill,radius);d.setStroke(dp(1),stroke);return d;}
 TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextColor(color);t.setTextSize(size);t.setIncludeFontPadding(true);if(bold)t.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));return t;}
 TextView button(String s,int color,int fill,Runnable action){TextView t=text(s,15,color,true);t.setGravity(Gravity.CENTER);t.setMinHeight(dp(46));t.setPadding(dp(12),dp(10),dp(12),dp(10));t.setBackground(rounded(fill,16));t.setOnClickListener(v->action.run());t.setClickable(true);t.setFocusable(true);return t;}
 void gap(LinearLayout l,int n){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(n)));}
 void add(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(-1,-2));}
 void weighted(LinearLayout l,View v,float weight){l.addView(v,new LinearLayout.LayoutParams(0,-2,weight));}
 void spacer(LinearLayout l,int n){l.addView(new View(this),new LinearLayout.LayoutParams(dp(n),1));}
 LinearLayout card(int color){LinearLayout l=vertical();l.setPadding(dp(17),dp(16),dp(17),dp(16));l.setBackground(rounded(color,22));return l;}
 void rowTitle(LinearLayout l,String title,String button,Runnable action){LinearLayout h=horizontal();weighted(h,text(title,19,WHITE,true),1);if(button!=null)h.addView(button(button,LIME,PANEL,action));add(l,h);}
 void desc(LinearLayout l,String s){add(l,text(s,13,MUTED,false));}
 void rule(LinearLayout l){View v=new View(this);v.setBackgroundColor(LINE);l.addView(v,new LinearLayout.LayoutParams(-1,dp(1)));}
 void toast(String s){Toast.makeText(this,s,Toast.LENGTH_SHORT).show();}
 void setPage(int n){page=n;render();}
 void render(){
  if(isInPictureInPictureMode()){renderPip();return;}
  WorkoutService.Snapshot snapshot=WorkoutService.state;
  boolean running=page==2&&snapshot!=null&&!snapshot.finished;
  timerText=null;activeTimeText=null;totalRemainingText=null;ring=null;clockFace=null;workContent=null;
  if(running&&fullClock){
   try{renderClock(snapshot);applyWindow(true,true);return;}
   catch(RuntimeException|LinkageError failure){android.util.Log.w("TrainingBeat","Full clock unavailable, using normal workout",failure);fullClock=false;clockFace=null;toast("全屏模式暂不可用，继续普通计时");}
  }
  root=vertical();root.setBackgroundColor(BG);root.setPadding(dp(18),dp(8),dp(18),dp(8));setContentView(root);
  LinearLayout top=horizontal();LinearLayout brand=vertical();add(brand,text("训练节拍",24,WHITE,true));add(brand,text("你的私人运动计时器",12,MUTED,false));weighted(top,brand,1);TextView badge=button("●  夜练",LIME,PANEL,()->setPage(0));top.addView(badge);add(root,top);gap(root,12);
  scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setClipToPadding(false);scroll.setVerticalScrollBarEnabled(false);body=vertical();body.setPadding(dp(1),0,dp(1),dp(14));scroll.addView(body,new ScrollView.LayoutParams(-1,-2));root.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
  activePage=page==2;prevStage=-3;
  if(page==0)home();else if(page==1)planPage();else if(page==2)buildWorkout();else settings();
  nav=horizontal();nav.setBackground(rounded(PANEL,20));nav.setPadding(dp(4),dp(4),dp(4),dp(4));
  String[] tabs={"首页","计划","训练","设置"};for(int i=0;i<tabs.length;i++){final int n=i;weighted(nav,button(tabs[i],i==page?BG:MUTED,i==page?LIME:PANEL,()->setPage(n)),1);}
  add(root,nav);
  if(running)applyWindow(true,false);else leaveWorkoutWindow();
 }
 void home(){
  add(body,text("今晚，动一动。",32,WHITE,true));gap(body,4);desc(body,"按你的节奏，不打断正在看的剧。");gap(body,18);
  WorkoutService.Snapshot s=WorkoutService.state;
  if(s!=null&&!s.finished){LinearLayout active=card(CARD);add(active,text("训练进行中",14,LIME,true));add(active,text(s.current().name+"  ·  "+Models.clock((s.left+999)/1000),22,WHITE,true));gap(active,10);add(active,button("返回训练",BG,LIME,()->setPage(2)));add(body,active);gap(body,16);}
  LinearLayout hero=card(PANEL);hero.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xff304434,0xff192620}));((GradientDrawable)hero.getBackground()).setCornerRadius(dp(25));
  LinearLayout titleRow=horizontal();weighted(titleRow,text("我的训练",14,LIME,true),1);titleRow.addView(text("◷",26,LIME,false));add(hero,titleRow);gap(hero,7);
  add(hero,text(selected==null?"新建你的计划":selected.name,29,WHITE,true));gap(hero,6);
  if(selected!=null){LinearLayout facts=horizontal();metric(facts,Integer.toString(selected.moves.size()),"个动作");metric(facts,Models.clock(selected.seconds()),"训练时长");metric(facts,Integer.toString(selected.rounds),"轮循环");add(hero,facts);gap(hero,6);if(!selected.moves.isEmpty())desc(hero,"开始前另有 10 秒准备时间");gap(hero,6);}
  add(hero,button(selected==null||selected.moves.isEmpty()?"编辑训练计划":"开始训练  ▶",BG,LIME,()->{if(selected==null||selected.moves.isEmpty())setPage(1);else startWorkout();}));gap(hero,8);add(hero,button("选择 / 编辑计划",WHITE,0xff34483a,()->setPage(1)));add(body,hero);gap(body,20);
  rowTitle(body,"声音模式",null,null);gap(body,8);LinearLayout mode=horizontal();weighted(mode,modeCard(false,"追剧模式","只保留节拍与提醒"),1);spacer(mode,10);weighted(mode,modeCard(true,"音乐模式","网易云 + 训练提示"),1);add(body,mode);gap(body,10);
  if(music){add(body,button("打开网易云音乐",WHITE,0xff4c2528,this::openMusic));gap(body,10);}
  if(selected!=null&&!selected.moves.isEmpty()){rowTitle(body,"训练顺序","编辑",()->setPage(1));gap(body,8);for(int i=0;i<Math.min(4,selected.moves.size());i++){add(body,moveRow(selected.moves.get(i),i,false));gap(body,8);}}
 }
 void metric(LinearLayout l,String val,String name){LinearLayout v=vertical();add(v,text(val,24,WHITE,true));add(v,text(name,12,MUTED,false));weighted(l,v,1);}
 LinearLayout modeCard(boolean value,String name,String hint){LinearLayout l=card(value==music?0xff354b37:PANEL);l.setBackground(border(value==music?0xff354b37:PANEL,19,value==music?LIME:LINE));add(l,text(value?"♫":"◉",23,value==music?LIME:MUTED,true));gap(l,6);add(l,text(name,17,WHITE,true));add(l,text(hint,12,MUTED,false));l.setOnClickListener(v->{music=value;Models.prefs(this).edit().putBoolean("music",music).apply();render();});return l;}
 void planPage(){
  rowTitle(body,"训练计划","+ 新计划",()->planDialog(null));gap(body,8);add(body,button("在线素材库  ·  浏览 / 导入",LIME,CARD,()->materialBrowser.open()));gap(body,12);
  if(plans.isEmpty()){desc(body,"还没有计划，点击新计划开始。");return;}
  for(Models.Plan p:plans){LinearLayout row=horizontal();row.setPadding(dp(14),dp(10),dp(12),dp(10));row.setBackground(border(p==selected?0xff354b37:PANEL,16,p==selected?LIME:LINE));LinearLayout info=vertical();add(info,text(p.name,18,WHITE,true));desc(info,p.moves.size()+" 个动作 · "+Models.clock(p.seconds())+" · "+p.rounds+" 轮");weighted(row,info,1);row.addView(button("编辑",LIME,CARD,()->planDialog(p)));row.setOnClickListener(v->{selected=p;persist();render();});add(body,row);gap(body,8);}
  if(selected==null)return;gap(body,8);rowTitle(body,selected.name+" · 动作","+ 动作",()->editMove(selected,-1));gap(body,8);
  if(selected.moves.isEmpty())desc(body,"添加动作，可设照片、提示文字、运动秒数、休息秒数及每分钟节拍。");
  for(int i=0;i<selected.moves.size();i++){add(body,moveRow(selected.moves.get(i),i,true));gap(body,9);}
  gap(body,8);add(body,button("开始此计划",BG,LIME,()->{if(selected.moves.isEmpty())toast("请先添加动作");else startWorkout();}));
 }
 LinearLayout moveRow(Models.Move m,int index,boolean editable){
  LinearLayout row=horizontal();row.setPadding(dp(11),dp(10),dp(11),dp(10));row.setBackground(rounded(PANEL,17));View cover=thumbnail(m.image,m.photo,Integer.toString(index+1),54);row.addView(cover,new LinearLayout.LayoutParams(dp(54),dp(54)));spacer(row,12);
  LinearLayout txt=vertical();add(txt,text(m.name,18,WHITE,true));desc(txt,Models.clock(m.seconds)+(m.bpm>0?"  ·  "+m.bpm+" BPM":"  ·  无节拍")+(m.rest>0?"  ·  休 "+m.rest+"秒":""));weighted(row,txt,1);
  if(editable){row.addView(button("···",LIME,CARD,()->moveMenu(index)));row.setOnClickListener(v->editMove(selected,index));}return row;
 }
 View thumbnail(String path,boolean photo,String fallback,int size){Bitmap b=photo?bitmap(path,size*3):null;if(b!=null){ImageView image=new ImageView(this);image.setImageBitmap(b);image.setScaleType(ImageView.ScaleType.CENTER_CROP);image.setBackground(rounded(CARD,12));image.setClipToOutline(true);image.setContentDescription("动作照片");return image;}
  TextView v=text(fallback,22,LIME,true);v.setGravity(Gravity.CENTER);v.setBackground(rounded(CARD,12));return v;}
 Bitmap bitmap(String path,int max){if(path==null||path.isEmpty())return null;try{File f=new File(getFilesDir(),path);if(!f.exists())return null;BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeFile(f.toString(),o);o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>max*2)o.inSampleSize*=2;o.inJustDecodeBounds=false;return BitmapFactory.decodeFile(f.toString(),o);}catch(Exception|OutOfMemoryError e){return null;}}
 LinearLayout dialogLayout(){LinearLayout l=vertical();l.setPadding(dp(22),dp(8),dp(22),dp(14));return l;}
 EditText input(LinearLayout l,String label,String val,boolean number){add(l,text(label,13,MUTED,true));EditText e=new EditText(this);e.setTextColor(WHITE);e.setHintTextColor(MUTED);e.setTextSize(16);e.setBackground(border(PANEL,12,LINE));e.setPadding(dp(12),dp(10),dp(12),dp(10));e.setInputType(number?android.text.InputType.TYPE_CLASS_NUMBER:android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);e.setText(val);e.setSelectAllOnFocus(number);add(l,e);gap(l,10);return e;}
 int value(EditText e,int min,int max){try{int v=Integer.parseInt(e.getText().toString().trim());if(v<min||v>max)throw new Exception();return v;}catch(Exception x){e.setError("范围："+min+"–"+max);throw new IllegalArgumentException();}}
 void planDialog(Models.Plan old){
  LinearLayout l=dialogLayout();EditText name=input(l,"计划名称",old==null?"":old.name,false);name.setHint("例如：睡前运动");EditText rounds=input(l,"循环次数（1–50）",old==null?"1":""+old.rounds,true);
  AlertDialog d=new AlertDialog.Builder(this).setTitle(old==null?"新建训练计划":"编辑训练计划").setView(l).setPositiveButton("保存",null).setNegativeButton("取消",null).setNeutralButton(old==null?"":"删除",null).create();
  d.setOnShowListener(x->{d.getButton(-1).setOnClickListener(v->{String n=name.getText().toString().trim();if(n.isEmpty()){name.setError("请输入名称");return;}int r;try{r=value(rounds,1,50);}catch(Exception e){return;}Models.Plan p=old==null?new Models.Plan():old;p.name=n;p.rounds=r;if(old==null)plans.add(p);selected=p;persist();d.dismiss();render();});
   if(old!=null)d.getButton(-3).setOnClickListener(v->new AlertDialog.Builder(this).setTitle("删除计划？").setMessage("该计划的动作将一并删除。").setNegativeButton("取消",null).setPositiveButton("删除",(a,b)->{plans.remove(old);selectSaved();persist();d.dismiss();render();}).show());else d.getButton(-3).setVisibility(View.GONE);
  });d.show();
 }
 void moveMenu(int i){Models.Plan p=selected;String[] opts={"编辑动作","上移","下移","复制动作","删除动作"};new AlertDialog.Builder(this).setTitle(p.moves.get(i).name).setItems(opts,(d,which)->{if(which==0){editMove(p,i);return;}if(which==1&&i>0)Collections.swap(p.moves,i,i-1);if(which==2&&i<p.moves.size()-1)Collections.swap(p.moves,i,i+1);if(which==3){Models.Move copy=new Models.Move(p.moves.get(i).json());copy.id=UUID.randomUUID().toString();p.moves.add(i+1,copy);}if(which==4){new AlertDialog.Builder(this).setTitle("删除动作？").setNegativeButton("取消",null).setPositiveButton("删除",(a,b)->{p.moves.remove(i);persist();render();}).show();return;}persist();render();}).show();}
 void editMove(Models.Plan p,int i){
  editingPlan=p;editingIndex=i;editingMove=i<0?new Models.Move():new Models.Move(p.moves.get(i).json());if(i<0)editingMove.name="";pickedTemp="";
  LinearLayout l=dialogLayout();ScrollView sv=new ScrollView(this);sv.addView(l);EditText name=input(l,"动作名称",editingMove.name,false);name.setHint("例如：站姿拉伸");EditText note=input(l,"动作提示文字",editingMove.note,false);note.setHint("自定义文字说明");note.setSingleLine(false);note.setMinLines(2);
  LinearLayout photorow=horizontal();editPreview=new ImageView(this);editPreview.setScaleType(ImageView.ScaleType.CENTER_CROP);editPreview.setBackground(rounded(CARD,12));editPreview.setClipToOutline(true);photorow.addView(editPreview,new LinearLayout.LayoutParams(dp(84),dp(84)));spacer(photorow,12);LinearLayout photoButtons=vertical();editPhotoLabel=text("",13,MUTED,false);add(photoButtons,editPhotoLabel);add(photoButtons,button("选择照片",LIME,PANEL,()->{Intent in=new Intent(Intent.ACTION_OPEN_DOCUMENT);in.setType("image/*");in.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(in,PICK);}));gap(photoButtons,4);add(photoButtons,button("移除照片",MUTED,PANEL,()->{editingMove.image="";updateEditPhoto();}));weighted(photorow,photoButtons,1);add(l,photorow);updateEditPhoto();gap(l,8);
  Switch show=new Switch(this);show.setText("训练时优先显示照片");show.setTextColor(WHITE);show.setChecked(editingMove.photo);add(l,show);gap(l,10);
  EditText seconds=input(l,"运动时间（秒，1–3600）",""+editingMove.seconds,true);EditText rest=input(l,"动作后休息时间（秒，0–3600）",""+editingMove.rest,true);EditText bpm=input(l,"每分钟节拍 BPM（0 关闭，最高 240）",""+editingMove.bpm,true);
  AlertDialog d=new AlertDialog.Builder(this).setTitle(i<0?"添加动作":"编辑动作").setView(sv).setPositiveButton("保存",null).setNegativeButton("取消",null).create();d.setOnShowListener(x->d.getButton(-1).setOnClickListener(v->{String n=name.getText().toString().trim();if(n.isEmpty()){name.setError("请输入动作名称");return;}int sec,b,r;try{sec=value(seconds,1,3600);r=value(rest,0,3600);b=value(bpm,0,240);}catch(Exception e){return;}editingMove.name=n;editingMove.note=note.getText().toString().trim();editingMove.seconds=sec;editingMove.rest=r;editingMove.bpm=b;editingMove.photo=show.isChecked();if(i<0)p.moves.add(editingMove);else p.moves.set(i,editingMove);persist();pickedTemp="";d.dismiss();render();}));d.setOnDismissListener(x->{if(!pickedTemp.isEmpty())new File(getFilesDir(),pickedTemp).delete();editingMove=null;editingPlan=null;editPreview=null;});d.show();
 }
 void updateEditPhoto(){if(editingMove==null||editPreview==null)return;Bitmap b=bitmap(editingMove.image,400);editPreview.setImageBitmap(b);editPhotoLabel.setText(b==null?"未选照片":"已选择照片");}
 @Override protected void onActivityResult(int rq,int result,Intent data){super.onActivityResult(rq,result,data);if(rq==PICK&&result==RESULT_OK&&data!=null&&editingMove!=null){try{Uri u=data.getData();BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;try(InputStream in=getContentResolver().openInputStream(u)){BitmapFactory.decodeStream(in,null,o);}if(o.outWidth<=0)throw new IOException("图片无效");o.inSampleSize=1;while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>1600)o.inSampleSize*=2;o.inJustDecodeBounds=false;Bitmap b;try(InputStream in=getContentResolver().openInputStream(u)){b=BitmapFactory.decodeStream(in,null,o);}if(b==null)throw new IOException("解码失败");String path="photos/"+UUID.randomUUID()+".jpg";File f=new File(getFilesDir(),path);f.getParentFile().mkdirs();try(OutputStream out=new FileOutputStream(f)){b.compress(Bitmap.CompressFormat.JPEG,90,out);}if(!pickedTemp.isEmpty())new File(getFilesDir(),pickedTemp).delete();pickedTemp=path;editingMove.image=path;updateEditPhoto();}catch(Exception e){toast("无法读取图片，请换一张");}}}
 void startWorkout(){
  WorkoutService.Snapshot s=WorkoutService.state;if(s!=null&&!s.finished){new AlertDialog.Builder(this).setTitle("已有训练进行中").setMessage("返回当前训练，或结束当前训练后重新开始。").setNegativeButton("取消",null).setPositiveButton("返回当前", (d,w)->setPage(2)).show();return;}
  if(selected==null||selected.moves.isEmpty()){toast("请先添加动作");return;}
  if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED&&!Models.prefs(this).getBoolean("askedNotif",false)){Models.prefs(this).edit().putBoolean("askedNotif",true).apply();requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},NOTIFY_PERMISSION);return;}
  if(music){new AlertDialog.Builder(this).setTitle("音乐模式").setMessage("可先去网易云选择音乐，再返回开始训练。训练提示音不会主动暂停其他播放器。").setNeutralButton("打开网易云",(d,w)->openMusic()).setPositiveButton("开始训练",(d,w)->launchTimer()).setNegativeButton("取消",null).show();}else launchTimer();
 }
 @Override public void onRequestPermissionsResult(int rq,String[] p,int[] grants){super.onRequestPermissionsResult(rq,p,grants);if(rq==NOTIFY_PERMISSION)startWorkout();}
 void launchTimer(){fullClock=true;workoutOrientation=ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;WorkoutService.state=null;Intent i=new Intent(this,WorkoutService.class).setAction(WorkoutService.START).putExtra("plan",selected.json().toString()).putExtra("music",music);startForegroundService(i);page=2;render();ui.postDelayed(()->{if(page==2&&!isInPictureInPictureMode())render();},250);}
 void command(String action){startService(new Intent(this,WorkoutService.class).setAction(action));}
 void buildWorkout(){workContent=vertical();add(body,workContent);WorkoutService.Snapshot s=WorkoutService.state;if(s==null){add(workContent,text("训练准备",29,WHITE,true));gap(workContent,12);desc(workContent,"选择一个计划开始计时。训练时可以返回桌面、打开视频或使用小窗。");gap(workContent,18);add(workContent,button("返回首页",BG,LIME,()->setPage(0)));return;}buildWorkoutState(s);}
 void refreshWorkout(){
  WorkoutService.Snapshot s=WorkoutService.state;
  if(s==null){if(prevStage>=0){if(isInPictureInPictureMode())renderPip();else if(page==2)render();}return;}
  if(s.index!=prevStage||s.paused!=prevPaused||s.finished!=prevFinish){
   if(isInPictureInPictureMode())renderPip();else if(page==2){if(fullClock||s.finished||workContent==null)render();else buildWorkoutState(s);}else return;
  }
  String value=Models.clock((s.left+999)/1000);
  if(timerText!=null&&!value.contentEquals(timerText.getText()))timerText.setText(value);
  if(clockFace!=null)clockFace.update(value);
  if(ring!=null){ring.left=s.left;ring.total=s.current().seconds*1000L;ring.invalidate();}
  if(activeTimeText!=null)updateStat(activeTimeText,Models.clock(s.activeElapsed/1000));
  if(totalRemainingText!=null)updateStat(totalRemainingText,Models.clock(s.remainingPlanSeconds()));
 }
 void updateStat(TextView view,String value){if(!value.contentEquals(view.getText()))view.setText(value);}
 LinearLayout trainingStats(WorkoutService.Snapshot s){
  LinearLayout stats=horizontal();stats.setGravity(Gravity.CENTER_VERTICAL);stats.setPadding(dp(6),dp(5),dp(6),dp(5));stats.setBackground(rounded(PANEL,12));
  LinearLayout total=vertical(),done=vertical(),left=vertical();
  TextView totalText=statValue(total,"计划总时长",Models.clock(s.totalPlanSeconds()),WHITE);
  activeTimeText=statValue(done,"已运动",Models.clock(s.activeElapsed/1000),WHITE);
  totalRemainingText=statValue(left,"计划剩余",Models.clock(s.remainingPlanSeconds()),LIME);
  weighted(stats,total,1);weighted(stats,done,1);weighted(stats,left,1);return stats;
 }
 TextView statValue(LinearLayout parent,String label,String value,int color){
  TextView tag=text(label,13,MUTED,true);tag.setGravity(Gravity.CENTER);add(parent,tag);
  TextView t=text(value,26,color,true);t.setGravity(Gravity.CENTER);t.setSingleLine(true);t.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));
  try{t.setAutoSizeTextTypeUniformWithConfiguration(16,26,1,android.util.TypedValue.COMPLEX_UNIT_SP);}catch(RuntimeException|LinkageError ignored){}
  parent.addView(t,new LinearLayout.LayoutParams(-1,dp(34)));return t;
 }
 String stageStatus(WorkoutService.Snapshot s){return s.paused?"已暂停":s.current().prepare?"准备倒计时":s.current().rest?"休息中":"正在训练";}
 boolean landscape(){return getResources().getConfiguration().orientation==Configuration.ORIENTATION_LANDSCAPE;}
 void changeOrientation(){
  int desired=landscape()?ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT:ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE;
  try{setRequestedOrientation(desired);workoutOrientation=desired;orientationLocked=true;}
  catch(RuntimeException|LinkageError e){android.util.Log.w("TrainingBeat","Orientation unavailable",e);toast("系统暂不允许旋转，请打开手机自动旋转");}
 }
 void applyBars(boolean hide){
  // Use minimum-SDK decor flags only. Skip this entirely on cold start.
  try{
   View decor=getWindow().getDecorView();
   int mask=View.SYSTEM_UI_FLAG_FULLSCREEN|View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY;
   int mode=decor.getSystemUiVisibility();
   decor.setSystemUiVisibility(hide?mode|mask:mode&~mask);
  }catch(RuntimeException|LinkageError failure){android.util.Log.w("TrainingBeat","Immersive mode unavailable",failure);}
 }
 void applyWindow(boolean keepAwake,boolean hide){
  if(!keepAwake&&!workoutWindow)return;
  boolean changed=!workoutWindow||immersive!=hide;
  workoutWindow=keepAwake;immersive=hide;
  try{if(keepAwake)getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}
  catch(RuntimeException|LinkageError failure){android.util.Log.w("TrainingBeat","Screen wake flag unavailable",failure);}
  if(changed||!keepAwake)applyBars(hide);
 }
 void leaveWorkoutWindow(){
  if(workoutWindow)applyWindow(false,false);
  if(orientationLocked){orientationLocked=false;workoutOrientation=ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;try{setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);}catch(RuntimeException|LinkageError failure){android.util.Log.w("TrainingBeat","Restore orientation unavailable",failure);}}
 }
 TextView compactButton(String label,int color,int fill,Runnable action){TextView b=button(label,color,fill,action);b.setTextSize(13);b.setMinHeight(dp(44));b.setPadding(dp(9),dp(6),dp(9),dp(6));return b;}
 void renderClock(WorkoutService.Snapshot s){
  prevStage=s.index;prevPaused=s.paused;prevFinish=s.finished;activePage=true;
  Models.Stage cur=s.current(),next=s.nextAction();int accent=s.paused||cur.rest||cur.prepare?WARM:LIME;
  LinearLayout clockRoot=vertical();clockRoot.setBackgroundColor(0xff080c0a);clockRoot.setPadding(dp(12),dp(8),dp(12),dp(8));setContentView(clockRoot);
  LinearLayout toolbar=horizontal();TextView status=text(stageStatus(s),15,accent,true);status.setSingleLine(true);weighted(toolbar,status,1);
  toolbar.addView(compactButton(landscape()?"竖屏":"横屏",WHITE,CARD,this::changeOrientation));spacer(toolbar,6);
  toolbar.addView(compactButton("动作详情",WHITE,CARD,()->{fullClock=false;render();}));spacer(toolbar,6);
  toolbar.addView(compactButton("小窗",LIME,CARD,this::pip));add(clockRoot,toolbar);
  boolean wide=landscape();
  LinearLayout timerArea=vertical();timerArea.setGravity(Gravity.CENTER_HORIZONTAL);
  TextView info=largeActionName(cur.prepare?"准备开始":cur.name,wide?40:42,wide?56:76);
  timerArea.addView(info,new LinearLayout.LayoutParams(-1,dp(wide?56:76)));
  TextView rhythm=text(cur.prepare?"10 秒准备":cur.rest?"休息":cur.bpm>0?cur.bpm+" BPM":"无节拍",15,accent,true);rhythm.setGravity(Gravity.CENTER);add(timerArea,rhythm);
  clockFace=new ClockFace(Models.clock((s.left+999)/1000),accent);timerArea.addView(clockFace,new LinearLayout.LayoutParams(-1,0,1));
  if(wide){
   LinearLayout middle=horizontal();middle.setGravity(Gravity.CENTER_VERTICAL);
   int side=Math.max(162,Math.min(340,getResources().getConfiguration().screenWidthDp*33/100));
   middle.addView(timerArea,new LinearLayout.LayoutParams(0,-1,1));spacer(middle,10);
   middle.addView(nextActionPanel(next,true),new LinearLayout.LayoutParams(dp(side),-1));
   clockRoot.addView(middle,new LinearLayout.LayoutParams(-1,0,1));
  }else{
   clockRoot.addView(timerArea,new LinearLayout.LayoutParams(-1,0,1));gap(clockRoot,7);
   clockRoot.addView(nextActionPanel(next,false),new LinearLayout.LayoutParams(-1,dp(122)));
  }
  gap(clockRoot,7);add(clockRoot,trainingStats(s));
  gap(clockRoot,8);LinearLayout controls=horizontal();TextView back=compactButton("上一项",s.index>1?WHITE:MUTED,CARD,()->command(WorkoutService.BACK));back.setEnabled(s.index>1);
  weighted(controls,back,1);spacer(controls,6);weighted(controls,compactButton(s.paused?"▶ 继续":"Ⅱ 暂停",BG,LIME,()->command(WorkoutService.PAUSE)),1.35f);spacer(controls,6);
  weighted(controls,compactButton("下一项",WHITE,CARD,()->command(WorkoutService.NEXT)),1);spacer(controls,6);weighted(controls,compactButton("结束",WARM,PANEL,this::confirmStop),0.8f);add(clockRoot,controls);
  if(getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)){try{setPictureInPictureParams(pipParams(s));}catch(RuntimeException e){android.util.Log.w("TrainingBeat","Picture-in-picture unavailable",e);}}
 }
 TextView largeActionName(String value,int max,int height){
  TextView t=text(value,max,WHITE,true);t.setTypeface(Typeface.create("sans-serif-medium",Typeface.BOLD));
  t.setGravity(Gravity.CENTER);t.setMaxLines(3);t.setEllipsize(android.text.TextUtils.TruncateAt.END);
  t.setIncludeFontPadding(false);
  try{t.setAutoSizeTextTypeUniformWithConfiguration(24,max,1,android.util.TypedValue.COMPLEX_UNIT_SP);}
  catch(RuntimeException|LinkageError ignored){}
  return t;
 }
 LinearLayout nextActionPanel(Models.Stage s,boolean wide){
  LinearLayout panel=wide?vertical():horizontal();panel.setGravity(Gravity.CENTER);panel.setPadding(dp(9),dp(7),dp(9),dp(7));panel.setBackground(rounded(CARD,16));
  boolean photo=s!=null&&s.photo&&!s.image.isEmpty();
  if(!wide&&photo){panel.addView(thumbnail(s.image,true,"",64),new LinearLayout.LayoutParams(dp(64),dp(64)));spacer(panel,10);}
  LinearLayout words=vertical();words.setGravity(Gravity.CENTER);
  TextView label=text("下一个动作",17,LIME,true);label.setGravity(Gravity.CENTER);add(words,label);
  if(wide&&photo){gap(words,4);words.addView(thumbnail(s.image,true,"",48),new LinearLayout.LayoutParams(dp(48),dp(48)));}
  TextView name=largeActionName(s==null?"训练完成":s.name,40,wide?90:78);
  name.setContentDescription("下一个动作："+(s==null?"训练完成":s.name));
  if(wide){
   words.addView(name,new LinearLayout.LayoutParams(-1,0,1));
   panel.addView(words,new LinearLayout.LayoutParams(-1,-1));
  }else{
   words.addView(name,new LinearLayout.LayoutParams(-1,dp(78)));
   panel.addView(words,new LinearLayout.LayoutParams(0,-1,1));
  }return panel;
 }
 class ClockFace extends View{
  final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);final Rect bounds=new Rect();String value;final int color;
  ClockFace(String value,int color){super(MainActivity.this);this.value=value;this.color=color;p.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));p.setTextAlign(Paint.Align.CENTER);setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);setContentDescription("剩余 "+value);}
  void update(String next){if(!next.equals(value)){value=next;setContentDescription("剩余 "+value);invalidate();}}
  @Override protected void onDraw(Canvas c){super.onDraw(c);float width=Math.max(1,getWidth()-dp(4)),height=Math.max(1,getHeight()-dp(8));p.setTextSize(100);p.getTextBounds("88:88",0,5,bounds);float size=100*Math.min(width/Math.max(1,p.measureText("88:88")),height/Math.max(1,bounds.height()));p.setTextSize(size);p.getTextBounds("88:88",0,5,bounds);p.setColor(color);c.drawText(value,getWidth()/2f,getHeight()/2f-(bounds.top+bounds.bottom)/2f,p);}
 }
 void buildWorkoutState(WorkoutService.Snapshot s){
  if(workContent==null)return;workContent.removeAllViews();timerText=null;activeTimeText=null;totalRemainingText=null;ring=null;prevStage=s.index;prevPaused=s.paused;prevFinish=s.finished;
  if(s.finished){LinearLayout done=card(CARD);add(done,text("✓",45,LIME,true));gap(done,8);add(done,text("训练完成！",32,WHITE,true));desc(done,s.plan.name+" · "+Models.clock(s.activeElapsed/1000));gap(done,16);add(done,button("返回首页",BG,LIME,()->{WorkoutService.state=null;getSystemService(NotificationManager.class).cancel(WorkoutService.NOTIFY);setPage(0);}));add(workContent,done);return;}
  Models.Stage current=s.current(), next=s.nextAction();
  LinearLayout head=horizontal();weighted(head,text(s.plan.name,21,WHITE,true),1);head.addView(text(current.prepare?"准备":"第 "+current.round+"/"+s.plan.rounds+" 轮",13,LIME,true));add(workContent,head);gap(workContent,6);LinearLayout modes=horizontal();weighted(modes,button("全屏时钟",BG,LIME,()->{fullClock=true;render();}),1);spacer(modes,8);weighted(modes,button(landscape()?"竖屏":"横屏",WHITE,CARD,this::changeOrientation),1);add(workContent,modes);gap(workContent,10);
  LinearLayout timerPanel=card(PANEL);timerPanel.setPadding(dp(14),dp(12),dp(14),dp(12));LinearLayout labels=horizontal();weighted(labels,text(stageStatus(s),14,s.paused?WARM:LIME,true),1);labels.addView(text((s.music?"♫ 音乐":"◉ 追剧"),13,MUTED,true));add(timerPanel,labels);
  FrameLayout timerFrame=new FrameLayout(this);ring=new Ring();ring.left=s.left;ring.total=current.seconds*1000L;ring.rest=current.rest||current.prepare;timerFrame.addView(ring,new FrameLayout.LayoutParams(-1,-1));
  LinearLayout t=vertical();t.setGravity(Gravity.CENTER);timerText=text(Models.clock((s.left+999)/1000),54,WHITE,true);timerText.setGravity(Gravity.CENTER);timerText.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));add(t,timerText);
  TextView bpm=text(current.bpm>0?current.bpm+" BPM":current.prepare?"准备第一个动作":current.rest?"放松":"无节拍",15,MUTED,true);bpm.setGravity(Gravity.CENTER);add(t,bpm);timerFrame.addView(t,new FrameLayout.LayoutParams(-1,-1));timerPanel.addView(timerFrame,new LinearLayout.LayoutParams(-1,dp(178)));
  add(timerPanel,trainingStats(s));gap(timerPanel,10);
  LinearLayout controls=horizontal();TextView previous=button("上一项",s.index>1?WHITE:MUTED,CARD,()->command(WorkoutService.BACK));previous.setEnabled(s.index>1);weighted(controls,previous,1);spacer(controls,8);pauseButton=button(s.paused?"▶ 继续":"Ⅱ 暂停",BG,LIME,()->command(WorkoutService.PAUSE));weighted(controls,pauseButton,1.5f);spacer(controls,8);weighted(controls,button("下一项",WHITE,CARD,()->command(WorkoutService.NEXT)),1);add(timerPanel,controls);add(workContent,timerPanel);gap(workContent,12);
  stageCard(workContent,"当前动作",current,true);gap(workContent,9);stageCard(workContent,"下一个动作",next,false);gap(workContent,12);
  LinearLayout options=horizontal();weighted(options,button("▣  追剧小窗",LIME,CARD,this::pip),1.3f);spacer(options,9);if(s.music){weighted(options,button("♫ 网易云",WHITE,0xff4c2528,this::openMusic),1);spacer(options,9);}weighted(options,button("结束",WARM,PANEL,this::confirmStop),1);add(workContent,options);gap(workContent,8);
  desc(workContent,"切到视频 App 后，计时和声音会继续；音量由媒体音量控制。");
  if(Build.VERSION.SDK_INT>=26&&getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE))setPictureInPictureParams(pipParams(s));
 }
 void stageCard(LinearLayout out,String label,Models.Stage s,boolean current){
  LinearLayout c=card(current?CARD:PANEL);c.setPadding(dp(13),dp(12),dp(13),dp(12));LinearLayout row=horizontal();if(s!=null&&s.photo&&!s.image.isEmpty()){row.addView(thumbnail(s.image,true,"",80),new LinearLayout.LayoutParams(dp(80),dp(80)));spacer(row,12);}LinearLayout words=vertical();add(words,text(label,current?13:12,current?LIME:MUTED,true));add(words,text(s==null?"训练完成":s.name,current?32:30,WHITE,true));if(s!=null){String detail=s.note.isEmpty()?Models.clock(s.seconds):s.note+"  ·  "+Models.clock(s.seconds);desc(words,detail);}weighted(row,words,1);add(c,row);add(out,c);
 }
 class Ring extends View{Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);long left,total=1;boolean rest;Ring(){super(MainActivity.this);}protected void onDraw(Canvas c){super.onDraw(c);float r=Math.min(getWidth(),getHeight())/2f-dp(8),x=getWidth()/2f,y=getHeight()/2f;RectF b=new RectF(x-r,y-r,x+r,y+r);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(dp(7));p.setStrokeCap(Paint.Cap.ROUND);p.setColor(LINE);c.drawOval(b,p);p.setColor(rest?WARM:LIME);c.drawArc(b,-90,360f*Math.max(0,Math.min(1,(float)left/Math.max(1,total))),false,p);}}
 void confirmStop(){new AlertDialog.Builder(this).setTitle("结束本次训练？").setMessage("当前计时将停止。训练计划仍会保存。").setNegativeButton("继续训练",null).setPositiveButton("结束",(d,w)->{command(WorkoutService.STOP);page=0;render();}).show();}
 PictureInPictureParams pipParams(WorkoutService.Snapshot s){
  ArrayList<RemoteAction> actions=new ArrayList<>();actions.add(remote(s.paused?"继续":"暂停",s.paused?android.R.drawable.ic_media_play:android.R.drawable.ic_media_pause,WorkoutService.PAUSE,11));actions.add(remote("下一项",android.R.drawable.ic_media_next,WorkoutService.NEXT,12));actions.add(remote("结束",android.R.drawable.ic_menu_close_clear_cancel,WorkoutService.STOP,13));
  return new PictureInPictureParams.Builder().setAspectRatio(new Rational(16,9)).setActions(actions).build();
 }
 RemoteAction remote(String title,int icon,String action,int req){PendingIntent p=PendingIntent.getService(this,req,new Intent(this,WorkoutService.class).setAction(action),PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);return new RemoteAction(android.graphics.drawable.Icon.createWithResource(this,icon),title,title,p);}
 void pip(){WorkoutService.Snapshot s=WorkoutService.state;if(s==null||s.finished)return;if(!getPackageManager().hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)){toast("本机不支持小窗，可用通知栏继续计时");return;}try{enterPictureInPictureMode(pipParams(s));}catch(Exception e){toast("请在系统设置允许画中画，或用通知栏");}}
 @Override public void onPictureInPictureModeChanged(boolean in,Configuration config){super.onPictureInPictureModeChanged(in,config);if(in)renderPip();else{page=2;render();}}
 void renderPip(){
  applyWindow(false,false);clockFace=null;WorkoutService.Snapshot s=WorkoutService.state;LinearLayout v=vertical();v.setBackgroundColor(BG);v.setPadding(dp(6),dp(3),dp(6),dp(3));setContentView(v);activePage=true;ring=null;activeTimeText=null;totalRemainingText=null;timerText=null;
  if(s==null||s.finished){prevStage=s==null?-1:s.index;prevPaused=s!=null&&s.paused;prevFinish=s!=null&&s.finished;TextView t=text(s==null?"训练已结束":"训练完成",26,LIME,true);t.setGravity(Gravity.CENTER);v.addView(t,new LinearLayout.LayoutParams(-1,-1));return;}
  prevStage=s.index;prevPaused=s.paused;prevFinish=s.finished;Models.Stage cur=s.current(),next=s.next();
  LinearLayout top=horizontal();TextView stage=text(stageStatus(s),11,LIME,true);weighted(top,stage,1);TextView label=text(cur.bpm>0?cur.bpm+" BPM":"",10,MUTED,false);top.addView(label);add(v,top);
  LinearLayout row=horizontal();if(cur.photo&&!cur.image.isEmpty()){row.addView(thumbnail(cur.image,true,"",42),new LinearLayout.LayoutParams(dp(38),dp(38)));spacer(row,5);}LinearLayout name=vertical();TextView c=text(cur.name,15,WHITE,true);c.setSingleLine(true);c.setEllipsize(android.text.TextUtils.TruncateAt.END);add(name,c);if(!cur.note.isEmpty()){TextView n=text(cur.note,10,MUTED,false);n.setSingleLine(true);n.setEllipsize(android.text.TextUtils.TruncateAt.END);add(name,n);}weighted(row,name,1);
  timerText=text(Models.clock((s.left+999)/1000),27,LIME,true);timerText.setGravity(Gravity.CENTER);timerText.setTypeface(Typeface.create("sans-serif-condensed",Typeface.BOLD));row.addView(timerText);v.addView(row,new LinearLayout.LayoutParams(-1,0,1));rule(v);
  LinearLayout n=horizontal();if(next!=null&&next.photo&&!next.image.isEmpty()){n.addView(thumbnail(next.image,true,"",25),new LinearLayout.LayoutParams(dp(20),dp(20)));spacer(n,5);}TextView nx=text("下一个："+(next==null?"完成":next.name),11,MUTED,true);nx.setSingleLine(true);nx.setEllipsize(android.text.TextUtils.TruncateAt.END);weighted(n,nx,1);add(v,n);try{setPictureInPictureParams(pipParams(s));}catch(Exception ignored){}
 }
 void openMusic(){String playlist=Models.prefs(this).getString("playlist","").trim();try{
  if(!playlist.isEmpty()){
   Uri u=Uri.parse(playlist);if("https".equals(u.getScheme())&&("music.163.com".equalsIgnoreCase(u.getHost())||"y.music.163.com".equalsIgnoreCase(u.getHost()))){Intent view=new Intent(Intent.ACTION_VIEW,u);view.setPackage("com.netease.cloudmusic");try{startActivity(view);return;}catch(ActivityNotFoundException x){/* open official app directly */}}
  }
  Intent i=getPackageManager().getLaunchIntentForPackage("com.netease.cloudmusic");if(i!=null){startActivity(i);return;}
  new AlertDialog.Builder(this).setTitle("未找到网易云音乐").setMessage("请先安装网易云音乐官方客户端并在其中登录。").setPositiveButton("打开官网",(d,w)->openUrl("https://music.163.com/")).setNegativeButton("取消",null).show();
 }catch(Exception e){toast("无法打开网易云音乐");}}
 void settings(){
  add(body,text("训练设置",28,WHITE,true));gap(body,13);
  LinearLayout sound=card(PANEL);add(sound,text("声音与提醒",19,WHITE,true));gap(sound,10);TextView level=text("提示音音量 · "+Models.prefs(this).getInt("volume",65)+"%",15,WHITE,true);add(sound,level);
  SeekBar slider=new SeekBar(this);slider.setMax(100);slider.setProgress(Models.prefs(this).getInt("volume",65));add(sound,slider);slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar b,int p,boolean user){level.setText("提示音音量 · "+p+"%");if(user)Models.prefs(MainActivity.this).edit().putInt("volume",p).apply();}public void onStartTrackingTouch(SeekBar b){}public void onStopTrackingTouch(SeekBar b){}});
  desc(sound,"音量使用系统媒体通道；设为 0 可静音。训练开始时读取设置。");gap(sound,12);
  LinearLayout samples=horizontal();weighted(samples,button("试听节拍",LIME,CARD,()->preview("beat",0.58f)),1);spacer(samples,7);weighted(samples,button("试听高音",LIME,CARD,()->preview("countdown",1)),1);spacer(samples,7);weighted(samples,button("完成音",LIME,CARD,()->preview("complete",1)),1);add(sound,samples);gap(sound,12);rule(sound);gap(sound,10);
  LinearLayout adv=horizontal();weighted(adv,text("倒计时提醒",15,WHITE,true),1);adv.addView(text("仅最后 3、2、1 秒",15,LIME,true));add(sound,adv);desc(sound,"每秒一声短高音，动作切换时不再重复响铃。");add(body,sound);gap(body,12);
  LinearLayout m=card(PANEL);add(m,text("网易云音乐",19,WHITE,true));gap(m,6);desc(m,"使用官方 App 播放自己的歌单，不读取账号、密码或歌曲数据。");gap(m,10);String playlist=Models.prefs(this).getString("playlist","");add(m,text(playlist.isEmpty()?"未设置歌单链接":playlist,13,MUTED,false));gap(m,6);add(m,button("设置网易云歌单链接",LIME,CARD,()->{LinearLayout content=dialogLayout();EditText e=input(content,"歌单分享链接（可留空）",playlist,false);e.setHint("https://music.163.com/playlist…");AlertDialog d=new AlertDialog.Builder(this).setTitle("歌单链接").setView(content).setNegativeButton("取消",null).setPositiveButton("保存",null).create();d.setOnShowListener(a->d.getButton(-1).setOnClickListener(v->{String link=e.getText().toString().trim();if(!link.isEmpty()){Uri uri=Uri.parse(link);if(!"https".equals(uri.getScheme())||!("music.163.com".equalsIgnoreCase(uri.getHost())||"y.music.163.com".equalsIgnoreCase(uri.getHost()))){e.setError("请输入网易云官方 https 链接");return;}}Models.prefs(this).edit().putString("playlist",link).apply();d.dismiss();render();}));d.show();}));gap(m,6);add(m,button("打开网易云音乐",WHITE,0xff4c2528,this::openMusic));add(body,m);gap(body,12);
  LinearLayout updates=card(PANEL);add(updates,text("关于及更新",19,WHITE,true));gap(updates,6);desc(updates,"当前版本 v"+AppUpdater.installedVersion(this));gap(updates,6);add(updates,button("检查应用更新",LIME,CARD,()->{if(WorkoutService.state!=null&&!WorkoutService.state.finished){toast("请先结束本次训练再更新");return;}updater.check(repo(),branch());}));gap(updates,6);add(updates,button("设置更新仓库",MUTED,PANEL,()->repoDialog()));desc(updates,"应用内下载、进度显示、签名校验，再由 Android 确认安装；无需卸载，训练计划和照片保留。");add(body,updates);gap(body,12);
  LinearLayout info=card(PANEL);add(info,text("后台运行提示",17,WHITE,true));gap(info,6);desc(info,"允许通知和画中画；如果手机厂商限制后台运行，请在系统应用设置中允许本 App 后台活动。不建议强制停止正在训练的 App。");gap(info,8);add(info,button("打开系统应用设置",LIME,CARD,()->startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+getPackageName())))));add(body,info);
 }
 void preview(String name,float scale){try{if(previewPlayer!=null){previewPlayer.release();previewPlayer=null;}int id=getResources().getIdentifier(name,"raw",getPackageName());if(id==0){toast("提示音未安装");return;}previewPlayer=MediaPlayer.create(this,id);if(previewPlayer!=null){float v=Models.prefs(this).getInt("volume",65)/100f*scale;previewPlayer.setVolume(v,v);previewPlayer.start();}}catch(Exception ex){toast("试听失败");}}
 boolean validRepo(String r){return r.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")&&!r.contains("..");}
 String repo(){return Models.prefs(this).getString("repo",DEFAULT_REPO);}
 String branch(){return Models.prefs(this).getString("branch","main");}
 void repoDialog(){LinearLayout l=dialogLayout();EditText e=input(l,"GitHub 仓库（用户名/仓库名）",repo(),false);EditText br=input(l,"更新分支（默认 main）",branch(),false);AlertDialog d=new AlertDialog.Builder(this).setTitle("更新仓库").setView(l).setNegativeButton("取消",null).setPositiveButton("保存",null).create();d.setOnShowListener(a->d.getButton(-1).setOnClickListener(v->{String n=e.getText().toString().trim();if(!validRepo(n)){e.setError("请输入 owner/repository");return;}String branch=br.getText().toString().trim();if(!branch.matches("[A-Za-z0-9_.-]+")||branch.contains("..")){br.setError("请输入有效分支名称");return;}Models.prefs(this).edit().putString("repo",n).putString("branch",branch).apply();d.dismiss();render();}));d.show();}
 void openUrl(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){toast("没有可用浏览器");}}
 @Override public void onBackPressed(){if(page==2&&fullClock&&WorkoutService.state!=null&&!WorkoutService.state.finished){fullClock=false;render();}else if(page!=0){setPage(0);}else super.onBackPressed();}
}
