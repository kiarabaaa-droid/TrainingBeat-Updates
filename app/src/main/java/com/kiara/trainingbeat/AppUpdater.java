package com.kiara.trainingbeat;

import android.app.*;
import android.content.*;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import java.io.*;

final class AppUpdater {
 private final Activity a;
 private SignedUpdate.Job job;
 private ProgressDialog dialog;
 private File permissionFile;
 private String permissionVersion;
 private boolean awaitingPermission=false;
 AppUpdater(Activity activity){a=activity;cleanOld();}
 static String installedVersion(Activity a){try{return SignedUpdate.installed(a).versionName;}catch(Exception e){return "未知";}}
 private boolean alive(){return !a.isFinishing()&&!a.isDestroyed();}
 private void cleanOld(){File[] files=UpdateProvider.dir(a).listFiles();if(files!=null)for(File f:files)if(f.isFile()&&f.getName().matches("verified-[0-9]+[.]apk")&&System.currentTimeMillis()-f.lastModified()>24*3600*1000L)f.delete();}
 private void message(String title,String message){if(alive())new AlertDialog.Builder(a).setTitle(title).setMessage(message).setPositiveButton("知道了",null).show();}
 private void clear(){if(dialog!=null){dialog.dismiss();dialog=null;}job=null;}
 private void cancel(){if(job!=null)job.cancel();clear();}
 private String error(Exception e){return e instanceof IOException&&e.getMessage()!=null?e.getMessage():"请检查网络或稍后重试";}
 private void start(SignedUpdate.Job next,String title,String hint,boolean progress){
  cancel();job=next;dialog=new ProgressDialog(a);dialog.setTitle(title);dialog.setMessage(hint);dialog.setCancelable(true);
  if(progress){dialog.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);dialog.setMax(100);dialog.setProgress(0);}else dialog.setIndeterminate(true);
  dialog.setButton(ProgressDialog.BUTTON_NEGATIVE,"取消",(d,w)->cancel());dialog.setOnCancelListener(d->cancel());dialog.show();
 }
 void check(String repo,String branch){
  if(job!=null)return;
  if(!repo.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")||repo.contains("..")||!branch.matches("[A-Za-z0-9_.-]+")||branch.contains("..")){message("更新地址无效","请检查仓库设置。");return;}
  String base="https://raw.githubusercontent.com/"+repo+"/"+branch+"/";SignedUpdate.Job next=new SignedUpdate.Job();start(next,"检查更新","正在查询并验证版本说明…",false);
  new Thread(()->{
   try{
    PackageInfo installed=SignedUpdate.installed(a);SignedUpdate.Release release=next.check(base,installed);
    a.runOnUiThread(()->{
     if(job!=next||!alive())return;clear();
     if(release.code<=SignedUpdate.version(installed)){message("已是最新版本","当前版本 v"+installed.versionName+"\n线上版本 v"+release.name);return;}
     if(Build.VERSION.SDK_INT<release.minSdk){message("暂不支持此更新","新版本要求更高的 Android 系统版本。");return;}
     new AlertDialog.Builder(a).setTitle("发现新版本 v"+release.name).setMessage((release.notes.isEmpty()?"训练节拍新版本":release.notes)+"\n\n安装包 "+String.format(java.util.Locale.ROOT,"%.2f",release.size/1048576.0)+" MB\n无需卸载，原有训练数据会保留。").setNegativeButton("以后再说",null).setPositiveButton("下载更新",(d,w)->download(base,release,installed)).show();
    });
   }catch(Exception e){a.runOnUiThread(()->{if(job==next&&alive()){clear();message("检查更新失败",error(e));}});}
  },"trainingbeat-check").start();
 }
 private void download(String base,SignedUpdate.Release release,PackageInfo installed){
  SignedUpdate.Job next=new SignedUpdate.Job();start(next,"正在下载更新","下载后校验包名、版本及签名",true);
  new Thread(()->{
   try{
    File f=next.download(a.getApplicationContext(),base,release,installed,(done,total)->a.runOnUiThread(()->{if(job==next&&dialog!=null){dialog.setProgress((int)(done*100/total));dialog.setMessage(done==total?"正在校验 APK…":"下载 "+(done*100/total)+"%");}}));
    a.runOnUiThread(()->{if(job!=next||!alive()){f.delete();return;}clear();confirm(f,release.name);});
   }catch(Exception e){a.runOnUiThread(()->{if(job==next&&alive()){clear();message("更新下载失败",error(e));}});}
  },"trainingbeat-download").start();
 }
 private void confirm(File f,String version){if(!f.isFile()){message("安装包已失效","请重新下载。");return;}
  new AlertDialog.Builder(a).setTitle("可以安装 v"+version).setMessage("安装包大小、SHA-256、包名、版本和应用签名均已验证。\n请在 Android 系统安装界面确认覆盖安装，原有训练数据不会删除。").setNegativeButton("取消",(d,w)->f.delete()).setOnCancelListener(d->f.delete()).setPositiveButton("继续安装",(d,w)->install(f,version)).show();
 }
 private void install(File f,String version){
  if(!f.isFile()){message("安装包已失效","请重新下载。");return;}
  try{
   if(!a.getPackageManager().canRequestPackageInstalls()){
    new AlertDialog.Builder(a).setTitle("允许安装更新").setMessage("首次从训练节拍安装 APK 时，Android 要求允许“安装未知应用”。打开设置授权后，返回这里继续安装。").setNegativeButton("取消",(d,w)->f.delete()).setPositiveButton("去设置",(d,w)->{try{permissionFile=f;permissionVersion=version;awaitingPermission=true;a.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,Uri.parse("package:"+a.getPackageName())));}catch(Exception e){awaitingPermission=false;permissionFile=null;message("无法打开设置","请到系统应用设置检查安装权限。");}}).show();return;
   }
   Intent i=new Intent(Intent.ACTION_INSTALL_PACKAGE,UpdateProvider.uri(a,f));i.setFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setClipData(ClipData.newRawUri("TrainingBeat.apk",UpdateProvider.uri(a,f)));a.startActivity(i);
  }catch(Exception e){message("无法启动安装","请检查系统安装权限及设备限制。");}
 }
 void resume(){
  if(!awaitingPermission)return;File f=permissionFile;String version=permissionVersion;awaitingPermission=false;permissionFile=null;
  if(f!=null){if(a.getPackageManager().canRequestPackageInstalls())confirm(f,version);else{f.delete();message("更新未安装","未授予安装权限；可之后重新检查更新。");}}
 }
 void destroy(){cancel();}
}
