package com.easyconsultoria.musiccloudplayer;
import android.content.Context;
import android.graphics.*;
import android.media.MediaMetadataRetriever;
import java.io.*;
import java.net.*;
import java.util.*;
/** Capa do álbum: imagem da pasta do Drive (cache por pasta), arquivo ao lado do mp3 ou capa embutida (ID3). */
public class CoverStore {
    public static File coversDir(Context c){
        File d=new File(c.getExternalFilesDir(null),"covers");
        if(!d.exists()) d.mkdirs();
        return d;
    }
    public static File fileForKey(Context c,String key){
        String safe=(key==null?"cover":key).replaceAll("[^A-Za-z0-9._-]","_");
        if(safe.length()>80) safe=safe.substring(0,80)+"_"+Math.abs(key.hashCode());
        return new File(coversDir(c),safe+".img");
    }
    public static void mapTrack(Context c,String trackId,String trackName,File cover){
        if(cover==null) return;
        android.content.SharedPreferences.Editor e=c.getSharedPreferences("covers",Context.MODE_PRIVATE).edit();
        if(trackId!=null&&!trackId.isEmpty()) e.putString("id:"+trackId,cover.getAbsolutePath());
        if(trackName!=null&&!trackName.isEmpty()){
            e.putString("name:"+LyricsStore.baseName(trackName).toLowerCase(Locale.ROOT),cover.getAbsolutePath());
        }
        e.apply();
    }
    public static File mappedFile(Context c,String trackId,String title){
        android.content.SharedPreferences p=c.getSharedPreferences("covers",Context.MODE_PRIVATE);
        String path=null;
        if(trackId!=null) path=p.getString("id:"+trackId,null);
        if((path==null||path.isEmpty())&&title!=null)
            path=p.getString("name:"+LyricsStore.baseName(title).toLowerCase(Locale.ROOT),null);
        if(path==null) return null;
        File f=new File(path);
        return f.exists()&&f.length()>0?f:null;
    }
    /** Baixa a imagem de capa do Drive para o cache (se ainda não estiver lá). */
    public static File downloadCover(Context c,String token,Track cover,String folderKey) throws Exception {
        File dest=fileForKey(c,folderKey!=null?folderKey:cover.id);
        if(dest.exists()&&dest.length()>0) return dest;
        File part=new File(dest.getAbsolutePath()+".part");
        HttpURLConnection conn=(HttpURLConnection)new URL(cover.uri).openConnection();
        conn.setConnectTimeout(20000); conn.setReadTimeout(60000);
        if(token!=null&&!token.isEmpty()) conn.setRequestProperty("Authorization","Bearer "+token);
        conn.setInstanceFollowRedirects(true);
        int code=conn.getResponseCode();
        if(code<200||code>=300) throw new DriveApi.DriveException(code,"cover");
        try(InputStream in=conn.getInputStream(); OutputStream out=new FileOutputStream(part)){
            byte[] buf=new byte[65536]; int n;
            while((n=in.read(buf))!=-1) out.write(buf,0,n);
        }
        if(!part.renameTo(dest)){ part.delete(); throw new IOException("rename cover"); }
        return dest;
    }
    public static Bitmap decode(File f,int maxPx){
        if(f==null||!f.exists()) return null;
        try{
            BitmapFactory.Options o=new BitmapFactory.Options(); o.inJustDecodeBounds=true;
            BitmapFactory.decodeFile(f.getAbsolutePath(),o);
            int sample=1;
            while(Math.max(o.outWidth,o.outHeight)/sample>maxPx) sample*=2;
            BitmapFactory.Options o2=new BitmapFactory.Options(); o2.inSampleSize=sample;
            return BitmapFactory.decodeFile(f.getAbsolutePath(),o2);
        }catch(Exception e){ return null; }
    }
    /** Bitmap da capa para uma faixa: cache mapeado, imagem ao lado do arquivo local, ou ID3 embutido. */
    public static Bitmap loadForTrack(Context c,String trackId,String title,int maxPx){
        File mapped=mappedFile(c,trackId,title);
        Bitmap b=decode(mapped,maxPx);
        if(b!=null) return b;
        if(trackId!=null&&trackId.startsWith("/")){
            File audio=new File(trackId);
            File sibling=siblingCover(audio);
            b=decode(sibling,maxPx);
            if(b!=null) return b;
            return embedded(audio,maxPx);
        }
        // faixa do Drive já baixada: tenta capa embutida no arquivo local de mesmo nome
        if(title!=null){
            File dir=new File(c.getExternalFilesDir(null),"music_cache");
            File[] files=dir.listFiles();
            if(files!=null) for(File f:files){
                if(LyricsStore.baseName(f.getName()).equalsIgnoreCase(LyricsStore.baseName(title))){
                    b=embedded(f,maxPx);
                    if(b!=null) return b;
                }
            }
        }
        return null;
    }
    private static File siblingCover(File audio){
        File parent=audio.getParentFile();
        if(parent==null) return null;
        String base=LyricsStore.baseName(audio.getName());
        File best=null; int bestScore=-1;
        File[] files=parent.listFiles();
        if(files==null) return null;
        for(File f:files){
            String n=f.getName();
            if(!DriveApi.isCoverImage(n,"")) continue;
            int score=DriveApi.coverScore(n);
            if(LyricsStore.baseName(n).equalsIgnoreCase(base)) score+=100;
            // na pasta plana de baixadas, imagem genérica só vale se tiver nome de capa
            if(score>bestScore){ bestScore=score; best=f; }
        }
        return bestScore>0?best:null;
    }
    public static Bitmap embedded(File audio,int maxPx){
        if(audio==null||!audio.exists()) return null;
        MediaMetadataRetriever r=new MediaMetadataRetriever();
        try{
            r.setDataSource(audio.getAbsolutePath());
            byte[] pic=r.getEmbeddedPicture();
            if(pic==null||pic.length==0) return null;
            BitmapFactory.Options o=new BitmapFactory.Options(); o.inJustDecodeBounds=true;
            BitmapFactory.decodeByteArray(pic,0,pic.length,o);
            int sample=1;
            while(Math.max(o.outWidth,o.outHeight)/sample>maxPx) sample*=2;
            BitmapFactory.Options o2=new BitmapFactory.Options(); o2.inSampleSize=sample;
            return BitmapFactory.decodeByteArray(pic,0,pic.length,o2);
        }catch(Exception e){ return null; }
        finally{ try{r.release();}catch(Exception ignored){} }
    }
}
