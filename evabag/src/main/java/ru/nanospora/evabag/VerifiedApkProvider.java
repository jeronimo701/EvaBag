package ru.nanospora.evabag;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import java.io.File;
import java.io.FileNotFoundException;

public final class VerifiedApkProvider extends ContentProvider {
 static final String APK="application/vnd.android.package-archive";
 static File directory(Context context){return new File(context.getNoBackupFilesDir(),"verified-apks");}
 static boolean safeName(String name){return name!=null&&name.matches("eva-[0-9a-f]{8}(-[0-9a-f]{4}){3}-[0-9a-f]{12}[.]apk");}
 private File file(Uri uri){
  var paths=uri.getPathSegments();
  if(paths.size()!=1||!safeName(paths.get(0)))return null;
  File file=new File(directory(getContext()),paths.get(0));
  return file.isFile()?file:null;
 }
 @Override public boolean onCreate(){return true;}
 @Override public String getType(Uri uri){return APK;}
 @Override public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
  File file=file(uri);
  if(!"r".equals(mode)||file==null)throw new FileNotFoundException();
  return ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY);
 }
 @Override public Cursor query(Uri uri,String[] projection,String selection,String[] args,String sort){
  File file=file(uri);
  String[] columns=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;
  var result=new MatrixCursor(columns);
  if(file!=null){
   var row=new Object[columns.length];
   for(int i=0;i<columns.length;i++){
    if(OpenableColumns.DISPLAY_NAME.equals(columns[i]))row[i]=file.getName();
    if(OpenableColumns.SIZE.equals(columns[i]))row[i]=file.length();
   }
   result.addRow(row);
  }
  return result;
 }
 @Override public Uri insert(Uri uri,ContentValues values){throw new UnsupportedOperationException();}
 @Override public int update(Uri uri,ContentValues values,String selection,String[] args){throw new UnsupportedOperationException();}
 @Override public int delete(Uri uri,String selection,String[] args){throw new UnsupportedOperationException();}
}
