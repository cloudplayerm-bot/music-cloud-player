package com.easyconsultoria.musiccloudplayer;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import java.io.File;
public class ProfileStore {
    public static SharedPreferences prefs(Context c){return c.getSharedPreferences("profile",Context.MODE_PRIVATE);}
    public static SharedPreferences settings(Context c){return c.getSharedPreferences("settings",Context.MODE_PRIVATE);}
    public static String name(Context c){return prefs(c).getString("name","");}
    public static String bio(Context c){return prefs(c).getString("bio","");}
    public static String accountName(Context c){return c.getSharedPreferences("cloud_prefs",Context.MODE_PRIVATE).getString("account_name","");}
    public static String accountEmail(Context c){return c.getSharedPreferences("cloud_prefs",Context.MODE_PRIVATE).getString("account_email","");}
    public static String displayName(Context c){
        String n=name(c); if(n!=null&&!n.trim().isEmpty()) return n.trim();
        String a=accountName(c); if(a!=null&&!a.trim().isEmpty()) return a.trim();
        return "Ouvinte";
    }
    public static File avatarFile(Context c){return new File(c.getFilesDir(),"avatar.jpg");}
    public static Bitmap avatar(Context c,int size){
        File f=avatarFile(c); if(!f.exists()||f.length()==0) return null;
        BitmapFactory.Options o=new BitmapFactory.Options(); o.inJustDecodeBounds=true;
        BitmapFactory.decodeFile(f.getAbsolutePath(),o);
        int s=1; while(o.outWidth/(s*2)>=size&&o.outHeight/(s*2)>=size) s*=2;
        o.inJustDecodeBounds=false; o.inSampleSize=s;
        try{return BitmapFactory.decodeFile(f.getAbsolutePath(),o);}catch(Exception e){return null;}
    }
    public static boolean animations(Context c){return settings(c).getBoolean("animations",true);}
    public static boolean wifiOnlyDownloads(Context c){return settings(c).getBoolean("wifi_only",false);}
    public static boolean preferDownloaded(Context c){return settings(c).getBoolean("prefer_downloaded",true);}
    public static boolean autoLyrics(Context c){return settings(c).getBoolean("auto_lyrics",true);}
}
