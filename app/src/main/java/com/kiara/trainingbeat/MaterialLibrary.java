package com.kiara.trainingbeat;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Base64;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.Signature;
import java.util.*;

/** A signed, data-only catalog, independent of application version updates. */
final class MaterialLibrary {
 static final int MAX_INDEX=128*1024,MAX_PLAN=512*1024,MAX_IMAGE=2*1024*1024,MAX_PHOTOS=24*1024*1024,MAX_ITEMS=200;
 static final class Entry {
  final String id,name,description,path,hash,source;final int size,seconds,count;
  Entry(JSONObject j)throws Exception{
   id=string(j,"id",64,false);name=string(j,"name",120,false);description=string(j,"description",1000,true);source=string(j,"source",512,true);
   if(!id.matches("[a-z0-9][a-z0-9-]{0,63}"))throw invalid();path=string(j,"path",180,false);if(!path.equals("materials/"+id+"/plan.json"))throw invalid();
   hash=hash(j,"sha256");size=integer(j,"size",1,MAX_PLAN);seconds=integer(j,"seconds",1,Integer.MAX_VALUE);count=integer(j,"moveCount",1,MAX_ITEMS);
  }
 }
 static final class Asset {
  final String path,hash;final int size;
  Asset(JSONObject j,String id)throws Exception{
   path=string(j,"image",200,false);if(!path.matches("materials/"+id+"/photos/[a-z0-9-]+[.]jpg")||path.contains(".."))throw invalid();hash=hash(j,"imageSha256");size=integer(j,"imageSize",1,MAX_IMAGE);
  }
 }
 static final class Preview {
  final Entry entry;final Models.Plan plan;final LinkedHashMap<String,Asset> assets;
  Preview(Entry e,Models.Plan p,LinkedHashMap<String,Asset> a){entry=e;plan=p;assets=a;}
 }
 static final class Imported {
  final Models.Plan plan;final ArrayList<File> files;
  Imported(Models.Plan p,ArrayList<File> f){plan=p;files=f;}
  void discard(){for(File f:files)f.delete();}
 }
 interface Progress {void set(int done,int total);}
 static IOException invalid(){return new IOException("锻炼素材格式无效");}
 static String string(JSONObject j,String k,int limit,boolean empty)throws Exception{
  Object o=j.get(k);if(!(o instanceof String))throw invalid();String s=(String)o;if(s.length()>limit||(!empty&&s.trim().isEmpty()))throw invalid();return s;
 }
 static int integer(JSONObject j,String k,int lo,int hi)throws Exception{
  Object o=j.get(k);if(!(o instanceof Number))throw invalid();double d=((Number)o).doubleValue();if(!Double.isFinite(d)||d!=Math.floor(d)||d<lo||d>hi)throw invalid();return (int)d;
 }
 static String hash(JSONObject j,String k)throws Exception{String s=string(j,k,64,false);if(!s.matches("[0-9a-f]{64}"))throw invalid();return s;}
 static void schema(JSONObject j)throws Exception{if(integer(j,"schemaVersion",1,1)!=1)throw invalid();}
 static String base(String repo,String branch)throws IOException{
  if(!repo.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")||repo.contains("..")||!branch.matches("[A-Za-z0-9_.-]+")||branch.contains(".."))throw new IOException("请检查更新仓库设置");
  return "https://raw.githubusercontent.com/"+repo+"/"+branch+"/";
 }
 static byte[] read(SignedUpdate.Job job,String base,String path,int limit,long size,String hash)throws Exception{
  ByteArrayOutputStream b=new ByteArrayOutputStream();MessageDigest d=hash==null?null:MessageDigest.getInstance("SHA-256");
  job.fetch(base+path,b,limit,size,null,d);
  if(d!=null&&!hash.equals(SignedUpdate.hex(d.digest())))throw new IOException("素材文件校验失败，请刷新素材库后重试");return b.toByteArray();
 }
 static ArrayList<Entry> list(Context c,SignedUpdate.Job job,String base)throws Exception{
  byte[] bytes=read(job,base,"materials/index.json",MAX_INDEX,-1,null),sig=read(job,base,"materials/index.sig",4096,-1,null);
  Signature v=Signature.getInstance("SHA256withRSA");v.initVerify(SignedUpdate.publicKey(SignedUpdate.installed(c)));v.update(bytes);
  if(!v.verify(Base64.decode(new String(sig,StandardCharsets.US_ASCII),Base64.DEFAULT)))throw new IOException("素材库签名无效，请稍后刷新");
  JSONObject j=new JSONObject(new String(bytes,StandardCharsets.UTF_8));schema(j);JSONArray a=j.getJSONArray("items");if(a.length()>MAX_ITEMS)throw invalid();
  ArrayList<Entry> list=new ArrayList<>();HashSet<String> ids=new HashSet<>();for(int i=0;i<a.length();i++){Entry e=new Entry(a.getJSONObject(i));if(!ids.add(e.id))throw invalid();list.add(e);}return list;
 }
 static Preview parsePlan(Entry e,byte[] b)throws Exception{
  JSONObject j=new JSONObject(new String(b,StandardCharsets.UTF_8));schema(j);
  if(!e.id.equals(string(j,"id",64,false))||!e.name.equals(string(j,"name",120,false)))throw invalid();
  Models.Plan p=new Models.Plan();p.name=e.name;p.rounds=integer(j,"rounds",1,50);JSONArray a=j.getJSONArray("moves");if(a.length()!=e.count||a.length()==0||a.length()>MAX_ITEMS)throw invalid();
  LinkedHashMap<String,Asset> assets=new LinkedHashMap<>();HashSet<String> ids=new HashSet<>();long bytes=0;
  for(int i=0;i<a.length();i++){
   JSONObject m=a.getJSONObject(i);if(!ids.add(string(m,"id",120,false)))throw invalid();Models.Move move=new Models.Move(string(m,"name",100,false),string(m,"note",1000,true),integer(m,"seconds",1,3600),integer(m,"bpm",0,240),integer(m,"rest",0,3600));
   Object photo=m.get("photo");if(!(photo instanceof Boolean))throw invalid();move.photo=(Boolean)photo;move.image=string(m,"image",200,true);
   if(!move.image.isEmpty()){Asset asset=new Asset(m,e.id),old=assets.get(asset.path);if(old==null){assets.put(asset.path,asset);bytes+=asset.size;}else if(old.size!=asset.size||!old.hash.equals(asset.hash))throw invalid();}
   p.moves.add(move);
  }
  if(bytes>MAX_PHOTOS||p.seconds()!=e.seconds||p.seconds()!=integer(j,"seconds",1,Integer.MAX_VALUE))throw invalid();return new Preview(e,p,assets);
 }
 static Preview preview(SignedUpdate.Job job,String base,Entry e)throws Exception{return parsePlan(e,read(job,base,e.path,MAX_PLAN,e.size,e.hash));}
 static Imported copyPlan(Context c,SignedUpdate.Job job,String base,Preview p,Progress progress)throws Exception{
  ArrayList<File> files=new ArrayList<>();HashMap<String,String> local=new HashMap<>();boolean ok=false;
  try{
   File dir=new File(c.getFilesDir(),"photos");if(!dir.exists()&&!dir.mkdirs())throw new IOException("无法创建图片目录");int done=0;
   for(Asset a:p.assets.values()){
    job.active();byte[] image=read(job,base,a.path,MAX_IMAGE,a.size,a.hash);
    if(image.length<4||image[0]!=(byte)0xff||image[1]!=(byte)0xd8||image[image.length-2]!=(byte)0xff||image[image.length-1]!=(byte)0xd9)throw new IOException("素材图片格式不受支持");
    BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(image,0,image.length,opts);if(opts.outWidth<1||opts.outHeight<1||opts.outWidth>4096||opts.outHeight>4096||(long)opts.outWidth*opts.outHeight>12000000)throw new IOException("素材图片尺寸不正确");
    opts.inJustDecodeBounds=false;opts.inSampleSize=Math.max(1,(Math.max(opts.outWidth,opts.outHeight)+1599)/1600);Bitmap bitmap=BitmapFactory.decodeByteArray(image,0,image.length,opts);if(bitmap==null)throw new IOException("素材图片无法解码");bitmap.recycle();
    String path="photos/"+UUID.randomUUID()+".jpg";File f=new File(c.getFilesDir(),path);files.add(f);try(OutputStream out=new FileOutputStream(f)){out.write(image);}local.put(a.path,path);if(progress!=null)progress.set(++done,p.assets.size());
   }
   job.active();Models.Plan newPlan=new Models.Plan();newPlan.name=p.plan.name;newPlan.rounds=p.plan.rounds;
   for(Models.Move mv:p.plan.moves){Models.Move m=new Models.Move(mv.name,mv.note,mv.seconds,mv.bpm,mv.rest);m.photo=mv.photo;m.image=mv.image.isEmpty()?"":local.get(mv.image);if(m.image==null)throw invalid();newPlan.moves.add(m);}ok=true;return new Imported(newPlan,files);
  }finally{if(!ok)for(File f:files)f.delete();}
 }
}
