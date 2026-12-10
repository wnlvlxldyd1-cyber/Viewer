package com.cheonghwan.viewer;

import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import java.io.*;
import java.util.*;

final class DocumentIndex {
    static final long BACKUP_BUDGET=250L*1024*1024;
    static final String[] TYPES={"전체","PDF","Word","HWP","HWPX","MD","TXT"};
    /** 직접 고른 폴더 안의 문서 위치 앞에 붙는 표시 */
    static final String PICKED="\u0001picked";
    static class Item{
        final Uri uri;final String name,ext,where;final long time,bytes;
        Item(Uri u,String n,String e,String w,long t,long b){uri=u;name=n;ext=e;where=w;time=t;bytes=b;}
    }
    /** 문서 목록 메타데이터만 저장하는 인덱스 캐시 */
    static final class Snapshot { final List<Item> items; final long time; Snapshot(List<Item> i,long t){items=i;time=t;} }
    static android.util.AtomicFile indexFile(Context c){return new android.util.AtomicFile(new File(c.getFilesDir(),"document-index-v1.json"));}
    static synchronized Snapshot loadIndex(Context c,String scope){
        try(InputStream in=indexFile(c).openRead();ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buf=new byte[32768];for(int n;(n=in.read(buf))!=-1;){out.write(buf,0,n);if(out.size()>64*1024*1024)return null;}
            org.json.JSONObject root=new org.json.JSONObject(out.toString("UTF-8"));
            if(!scope.equals(root.optString("scope")))return null;
            org.json.JSONArray a=root.getJSONArray("items");ArrayList<Item> list=new ArrayList<>();
            for(int i=0;i<a.length();i++){org.json.JSONArray row=a.getJSONArray(i);list.add(new Item(Uri.parse(row.getString(0)),row.getString(1),row.getString(2),row.getString(3),row.getLong(4),row.getLong(5)));}
            return new Snapshot(list,root.getLong("time"));
        }catch(Exception e){return null;}
    }
    static synchronized void saveIndex(Context c,String scope,Snapshot snapshot){
        android.util.AtomicFile file=indexFile(c);FileOutputStream stream=null;
        try{org.json.JSONArray a=new org.json.JSONArray();for(Item item:snapshot.items)a.put(new org.json.JSONArray().put(item.uri.toString()).put(item.name).put(item.ext).put(item.where).put(item.time).put(item.bytes));
            byte[] bytes=new org.json.JSONObject().put("scope",scope).put("time",snapshot.time).put("items",a).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8);
            if(bytes.length>64*1024*1024)return;
            stream=file.startWrite();stream.write(bytes);file.finishWrite(stream);
        }catch(Exception e){if(stream!=null)file.failWrite(stream);}
    }
    static String ext(String name){
        if(name==null)return "";String n=name.trim().toLowerCase(Locale.ROOT);
        java.util.regex.Matcher m=java.util.regex.Pattern.compile("\\.(pdf|docx|doc|hwpx|hwp|markdown|md|txt)(?=$|[\\s(_\\[\\-])").matcher(n);
        String e="";while(m.find())e=m.group(1);return e.equals("markdown")?"md":e;
    }
    static String type(String ext){return ext.equals("doc")||ext.equals("docx")?"Word":ext.toUpperCase(Locale.ROOT);}
    static boolean allAccess(){return Build.VERSION.SDK_INT>=30?Environment.isExternalStorageManager():true;}
    static File backup(Context c,Uri u){File dir=new File(c.getFilesDir(),"recent-documents");dir.mkdirs();return new File(dir,UUID.nameUUIDFromBytes(u.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8))+".bin");}
    static void store(Context c,Uri u,File src){
        if(!"content".equals(u.getScheme())||src.length()>BACKUP_BUDGET)return;
        File dst=backup(c,u),tmp=new File(dst.getPath()+".tmp");
        try(InputStream in=new FileInputStream(src);OutputStream out=new FileOutputStream(tmp)){byte[] b=new byte[32768];for(int n;(n=in.read(b))!=-1;)out.write(b,0,n);}catch(IOException e){tmp.delete();return;}
        if(!tmp.renameTo(dst)){tmp.delete();return;}dst.setLastModified(System.currentTimeMillis());prune(c);
    }
    static void prune(Context c){File[] a=new File(c.getFilesDir(),"recent-documents").listFiles();if(a==null)return;Arrays.sort(a,Comparator.comparingLong(File::lastModified));long sum=0;for(File f:a)sum+=f.length();for(File f:a){if(sum<=BACKUP_BUDGET)break;long n=f.length();if(f.delete())sum-=n;}}
    static void clear(Context c){File[] a=new File(c.getFilesDir(),"recent-documents").listFiles();if(a!=null)for(File f:a)f.delete();}
    static List<Item> scan(Context c,Uri folder,boolean granted){
        ArrayList<Item> out=new ArrayList<>();HashSet<String> seen=new HashSet<>();int[] count={0};
        if(granted){LinkedHashSet<File> roots=new LinkedHashSet<>();roots.add(Environment.getExternalStorageDirectory());for(File f:c.getExternalFilesDirs(null)){if(f!=null){String path=f.getAbsolutePath();int p=path.indexOf("/Android/data/");if(p>0)roots.add(new File(path.substring(0,p)));}}for(File r:roots)walk(r,out,seen,count);}
        if(folder!=null)try{scanTree(c,folder,DocumentsContract.getTreeDocumentId(folder),PICKED,out,new HashSet<>(),count,0);}catch(Exception ignored){}
        return out;
    }
    static void walk(File root,List<Item> out,Set<String> seen,int[] count){
        ArrayDeque<File> q=new ArrayDeque<>();q.add(root);
        while(!q.isEmpty()&&count[0]<100000){File dir=q.removeFirst();try{String canon=dir.getCanonicalPath();if(!seen.add(canon))continue;File[] fs=dir.listFiles();if(fs==null)continue;for(File f:fs){if(++count[0]>100000)break;if(f.isHidden()||f.getName().equals("Android"))continue;if(f.isDirectory()){q.add(f);continue;}String e=ext(f.getName());if(!e.isEmpty()&&f.isFile()&&f.canRead())out.add(new Item(Uri.fromFile(f),f.getName(),e,dir.getAbsolutePath(),f.lastModified(),f.length()));}}catch(Exception ignored){}}
    }
    static void scanTree(Context c,Uri tree,String id,String path,List<Item> out,Set<String> seen,int[] count,int depth){
        if(depth>40||count[0]>=100000||!seen.add(id))return;
        Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,id);
        ArrayList<String[]> dirs=new ArrayList<>();
        String[] cols={"document_id","_display_name","mime_type","last_modified","_size"};
        try(Cursor cur=c.getContentResolver().query(children,cols,null,null,null)){if(cur==null)return;while(cur.moveToNext()&&++count[0]<=100000){String child=cur.getString(0),name=cur.getString(1),mime=cur.getString(2);if(DocumentsContract.Document.MIME_TYPE_DIR.equals(mime)){dirs.add(new String[]{child,name});continue;}String e=ext(name);if(!e.isEmpty())out.add(new Item(DocumentsContract.buildDocumentUriUsingTree(tree,child),name,e,path,cur.getLong(3),cur.getLong(4)));}}catch(Exception ignored){}
        for(String[] d:dirs)scanTree(c,tree,d[0],path+"/"+d[1],out,seen,count,depth+1);
    }
}
