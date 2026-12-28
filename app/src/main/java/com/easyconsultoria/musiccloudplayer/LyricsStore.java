package com.easyconsultoria.musiccloudplayer;
import android.content.Context;
import java.util.*;
import java.util.regex.*;
/** Letras salvas no aparelho por música (SharedPreferences: sobrevive a atualização do app). */
public class LyricsStore {
    public static class Line{ public long timeMs=-1; public String text=""; }
    private static String key(String mediaId,String title){
        if(mediaId!=null&&!mediaId.isEmpty()) return "id:"+mediaId;
        return "title:"+(title==null?"":title.toLowerCase(Locale.ROOT).trim());
    }
    public static String get(Context c,String mediaId,String title){
        String v=c.getSharedPreferences("lyrics",Context.MODE_PRIVATE).getString(key(mediaId,title),null);
        if(v==null&&title!=null) v=c.getSharedPreferences("lyrics",Context.MODE_PRIVATE)
            .getString("title:"+title.toLowerCase(Locale.ROOT).trim(),null);
        return v;
    }
    public static void save(Context c,String mediaId,String title,String text){
        c.getSharedPreferences("lyrics",Context.MODE_PRIVATE).edit()
            .putString(key(mediaId,title),text)
            .putString("title:"+(title==null?"":title.toLowerCase(Locale.ROOT).trim()),text)
            .apply();
    }
    public static String baseName(String name){
        if(name==null) return "";
        String n=name.trim();
        int dot=n.lastIndexOf('.');
        if(dot>0&&n.length()-dot<=5) n=n.substring(0,dot);
        return n.trim();
    }
    public static boolean isLyricsFile(String name){
        if(name==null) return false;
        String n=name.toLowerCase(Locale.ROOT);
        return n.endsWith(".lrc")||n.endsWith(".txt");
    }
    /** Aceita .lrc com [mm:ss.xx] e texto puro. */
    public static List<Line> parse(String raw){
        List<Line> out=new ArrayList<>();
        if(raw==null) return out;
        Pattern p=Pattern.compile("\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?\\]");
        for(String row:raw.split("\\r?\\n")){
            Matcher m=p.matcher(row);
            List<Long> times=new ArrayList<>();
            int lastEnd=0;
            while(m.find()){
                long min=Long.parseLong(m.group(1)), sec=Long.parseLong(m.group(2));
                long ms=0;
                if(m.group(3)!=null){ String f=m.group(3); ms=Long.parseLong(f)*(f.length()==1?100:f.length()==2?10:1); }
                times.add((min*60+sec)*1000+ms); lastEnd=m.end();
            }
            String text=(times.isEmpty()?row:row.substring(lastEnd)).trim();
            if(times.isEmpty()){
                if(row.trim().matches("\\[(ti|ar|al|by|offset|length):.*\\]")) continue;
                Line l=new Line(); l.text=row; out.add(l);
            }else{
                for(long t:times){ Line l=new Line(); l.timeMs=t; l.text=text; out.add(l); }
            }
        }
        boolean synced=false; for(Line l:out) if(l.timeMs>=0) synced=true;
        if(synced) out.sort(Comparator.comparingLong(l->l.timeMs<0?Long.MAX_VALUE:l.timeMs));
        while(!out.isEmpty()&&out.get(0).text.trim().isEmpty()&&out.get(0).timeMs<0) out.remove(0);
        return out;
    }
    public static boolean hasSync(List<Line> lines){
        for(Line l:lines) if(l.timeMs>=0) return true;
        return false;
    }
}
