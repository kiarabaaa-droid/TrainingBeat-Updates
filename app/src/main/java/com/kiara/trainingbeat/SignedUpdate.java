package com.kiara.trainingbeat;

import android.content.Context;
import android.content.pm.*;
import android.os.Build;
import android.util.Base64;
import org.json.JSONObject;
import javax.net.ssl.HttpsURLConnection;
import java.io.*;
import java.net.*;
import java.security.*;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.util.*;

final class SignedUpdate {
 static final int MAX_FEED=65536,MAX_APK=100*1024*1024;
 static final class Release {
  final String name,notes,path,hash; final long code,size; final int minSdk;
  Release(String n,String no,String p,String h,long c,long s,int m){name=n;notes=no;path=p;hash=h;code=c;size=s;minSdk=m;}
 }
 static PackageInfo installed(Context c)throws Exception{return c.getPackageManager().getPackageInfo(c.getPackageName(),flags());}
 static int flags(){return Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES|PackageManager.GET_SIGNATURES:PackageManager.GET_SIGNATURES;}
 static long version(PackageInfo p){return Build.VERSION.SDK_INT>=28?p.getLongVersionCode():p.versionCode;}
 static android.content.pm.Signature[] signers(PackageInfo p){
  if(Build.VERSION.SDK_INT>=28&&p.signingInfo!=null){android.content.pm.Signature[] s=p.signingInfo.getApkContentsSigners();if(s!=null&&s.length>0)return s;}
  return p.signatures;
 }
 static boolean sameSigner(PackageInfo a,PackageInfo b){
  android.content.pm.Signature[] x=signers(a),y=signers(b);
  return x!=null&&y!=null&&x.length>0&&x.length==y.length&&new HashSet<>(Arrays.asList(x)).equals(new HashSet<>(Arrays.asList(y)));
 }
 static PublicKey publicKey(PackageInfo p)throws Exception{
  android.content.pm.Signature[] s=signers(p);if(s==null||s.length!=1)throw new IOException("无法获取唯一应用签名");
  return ((X509Certificate)CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(s[0].toByteArray()))).getPublicKey();
 }
 static Release parse(String json,PackageInfo installed)throws Exception{
  try {
   JSONObject wrap=new JSONObject(json);
   if(!"SHA256withRSA".equals(wrap.getString("algorithm")))throw new IOException("更新清单签名算法不正确");
   byte[] content=Base64.decode(wrap.getString("payload"),Base64.DEFAULT),proof=Base64.decode(wrap.getString("signature"),Base64.DEFAULT);
   java.security.Signature signature=java.security.Signature.getInstance("SHA256withRSA");
   signature.initVerify(publicKey(installed));signature.update(content);
   if(!signature.verify(proof))throw new IOException("更新清单签名无效，已停止");
   JSONObject j=new JSONObject(new String(content,"UTF-8"));
   if(!installed.packageName.equals(j.getString("packageName")))throw new IOException("更新包名不属于训练节拍");
   String n=j.getString("versionName"),notes=j.optString("notes",""),path=j.getString("apk"),hash=j.getString("sha256").toLowerCase(Locale.ROOT);
   long code=j.getLong("versionCode"),size=j.getLong("size");int min=j.getInt("minSdk");
   if(!n.matches("[A-Za-z0-9._+-]{1,48}")||notes.length()>3000||!path.matches("releases/[A-Za-z0-9_.-]+[.]apk")||path.contains("..")||!hash.matches("[0-9a-f]{64}")||code<1||size<1||size>MAX_APK||min<26)throw new IOException("更新清单内容无效");
   return new Release(n,notes,path,hash,code,size,min);
  }catch(IOException e){throw e;}catch(Exception e){throw new IOException("更新清单无法验证",e);}
 }
 static final class Job {
  volatile boolean cancelled;
  volatile HttpsURLConnection connection;
  void cancel(){cancelled=true;HttpsURLConnection c=connection;if(c!=null)new Thread(c::disconnect).start();}
  void active()throws InterruptedIOException{if(cancelled||Thread.currentThread().isInterrupted())throw new InterruptedIOException("已取消");}
  interface Progress {void set(long done,long total);}
  void fetch(String address,OutputStream out,long limit,long expected,Progress progress,MessageDigest digest)throws Exception{
   active();URL url=new URL(address);
   if(!"https".equals(url.getProtocol())||!"raw.githubusercontent.com".equals(url.getHost())||url.getUserInfo()!=null||url.getRef()!=null)throw new IOException("更新链接不是受支持的 GitHub HTTPS 地址");
   HttpsURLConnection c=(HttpsURLConnection)url.openConnection();connection=c;
   try{
    c.setInstanceFollowRedirects(false);c.setConnectTimeout(12000);c.setReadTimeout(18000);c.setUseCaches(false);
    c.setRequestProperty("Accept-Encoding","identity");c.setRequestProperty("Cache-Control","no-cache");c.setRequestProperty("User-Agent","TrainingBeat-Android-Updater");
    int status=c.getResponseCode();if(status==404)throw new IOException("仓库或发布文件尚未公开");if(status!=200)throw new IOException("更新服务器返回 HTTP "+status);
    long len=c.getContentLengthLong();if(len>limit||(expected>0&&len>=0&&len!=expected))throw new IOException("文件大小与版本说明不一致");
    long done=0,reported=0;long started=System.nanoTime();byte[] b=new byte[32768];
    try(InputStream in=c.getInputStream()){for(int n;(n=in.read(b))!=-1;){active();done+=n;if(done>limit||(expected>0&&done>expected))throw new IOException("下载文件超出预期大小");if(System.nanoTime()-started>300_000_000_000L)throw new IOException("下载超时");out.write(b,0,n);if(digest!=null)digest.update(b,0,n);if(progress!=null&&(done-reported>=32768||done==expected)){progress.set(done,expected);reported=done;}}}
    if(done==0||(expected>0&&done!=expected)||(len>=0&&done!=len))throw new IOException("下载不完整");
    active();
   }finally{connection=null;c.disconnect();}
  }
  Release check(String base,PackageInfo installed)throws Exception{ByteArrayOutputStream buf=new ByteArrayOutputStream();fetch(base+"update.json",buf,MAX_FEED,-1,null,null);return parse(buf.toString("UTF-8"),installed);}
  File download(Context ctx,String base,Release release,PackageInfo installed,Progress progress)throws Exception{
   File dir=UpdateProvider.dir(ctx);if(!dir.exists()&&!dir.mkdirs())throw new IOException("无法创建更新缓存");
   File file=File.createTempFile("verified-",".apk",dir);boolean ok=false;
   try{
    MessageDigest digest=MessageDigest.getInstance("SHA-256");
    try(OutputStream out=new BufferedOutputStream(new FileOutputStream(file))){fetch(base+release.path,out,MAX_APK,release.size,progress,digest);}
    String actual=hex(digest.digest());if(!release.hash.equals(actual))throw new IOException("安装包 SHA-256 校验失败");
    active();PackageInfo archive=ctx.getPackageManager().getPackageArchiveInfo(file.getAbsolutePath(),flags());
    if(archive==null||!installed.packageName.equals(archive.packageName))throw new IOException("安装包不属于训练节拍");
    if(version(archive)!=release.code||version(archive)<=version(installed)||!release.name.equals(archive.versionName))throw new IOException("安装包版本不正确");
    if(!sameSigner(installed,archive))throw new IOException("安装包签名不一致，已停止更新");
    active();ok=true;return file;
   }finally{if(!ok)file.delete();}
  }
 }
 static String hex(byte[] digest){StringBuilder s=new StringBuilder();for(byte b:digest)s.append(String.format(Locale.ROOT,"%02x",b&255));return s.toString();}
}
