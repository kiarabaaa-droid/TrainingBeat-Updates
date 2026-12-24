package com.kiara.trainingbeat;

import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.*;

/** Shares just a verified APK under a temporary, read-only installer grant. */
public final class UpdateProvider extends ContentProvider {
 static final String MIME="application/vnd.android.package-archive";
 static File dir(Context c){return new File(c.getCacheDir(),"verified-updates");}
 static Uri uri(Context c,File f){return new Uri.Builder().scheme("content").authority(c.getPackageName()+".updates").appendPath(f.getName()).build();}
 File resolve(Uri u){
  String name=u.getLastPathSegment();
  if(name==null||!name.matches("verified-[0-9]+[.]apk"))throw new IllegalArgumentException("Invalid update URI");
  File f=new File(dir(getContext()),name);
  if(!u.equals(uri(getContext(),f))||!f.isFile())throw new IllegalArgumentException("Invalid update URI");
  return f;
 }
 public boolean onCreate(){return true;}
 public String getType(Uri u){resolve(u);return MIME;}
 public ParcelFileDescriptor openFile(Uri u,String mode)throws FileNotFoundException{
  if(!"r".equals(mode))throw new FileNotFoundException("read only");
  return ParcelFileDescriptor.open(resolve(u),ParcelFileDescriptor.MODE_READ_ONLY);
 }
 public Cursor query(Uri u,String[] cols,String selection,String[] args,String order){
  File f=resolve(u);
  if(cols==null)cols=new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE};
  MatrixCursor result=new MatrixCursor(cols,1);MatrixCursor.RowBuilder row=result.newRow();
  for(String col:cols){if(OpenableColumns.DISPLAY_NAME.equals(col))row.add("TrainingBeat.apk");else if(OpenableColumns.SIZE.equals(col))row.add(f.length());else row.add(null);}
  return result;
 }
 public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
 public int update(Uri u,ContentValues v,String s,String[] a){throw new UnsupportedOperationException();}
 public int delete(Uri u,String s,String[] a){throw new UnsupportedOperationException();}
}
