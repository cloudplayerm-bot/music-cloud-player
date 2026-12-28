package com.easyconsultoria.musiccloudplayer;
import android.content.Context;
import org.json.*;
import java.util.*;
/** Playlists locais salvas no aparelho (sobrevivem atualização do app). */
public class PlaylistStore {
    public static class Playlist{
        public String id,name; public long created; public final List<Track> tracks=new ArrayList<>();
    }
    private static JSONArray raw(Context c){
        try{return new JSONArray(c.getSharedPreferences("playlists",Context.MODE_PRIVATE).getString("items","[]"));}
        catch(Exception e){return new JSONArray();}
    }
    private static void save(Context c,JSONArray arr){
        c.getSharedPreferences("playlists",Context.MODE_PRIVATE).edit().putString("items",arr.toString()).apply();
    }
    public static List<Playlist> list(Context c){
        List<Playlist> out=new ArrayList<>(); JSONArray arr=raw(c);
        for(int i=0;i<arr.length();i++){
            JSONObject o=arr.optJSONObject(i); if(o==null)continue;
            Playlist p=new Playlist(); p.id=o.optString("id"); p.name=o.optString("name");
            p.created=o.optLong("created");
            JSONArray ts=o.optJSONArray("tracks");
            if(ts!=null)for(int j=0;j<ts.length();j++){
                JSONObject t=ts.optJSONObject(j); if(t==null)continue;
                Track tr=new Track(t.optString("id"),t.optString("name"),t.optString("subtitle"),t.optString("uri"));
                tr.genre=t.optString("genre",null);
                if(tr.isPlayableAudio())p.tracks.add(tr);
            }
            out.add(p);
        }
        return out;
    }
    public static Playlist get(Context c,String id){
        for(Playlist p:list(c))if(p.id.equals(id))return p;
        return null;
    }
    public static Playlist create(Context c,String name){
        Playlist p=new Playlist(); p.id="pl"+System.currentTimeMillis();
        p.name=name.trim(); p.created=System.currentTimeMillis();
        JSONArray arr=raw(c);
        try{JSONObject o=new JSONObject();o.put("id",p.id);o.put("name",p.name);
            o.put("created",p.created);o.put("tracks",new JSONArray());arr.put(o);}catch(Exception ignored){}
        save(c,arr); return p;
    }
    public static boolean addTrack(Context c,String playlistId,Track t){
        if(t==null||!t.isPlayableAudio())return false;
        JSONArray arr=raw(c);
        for(int i=0;i<arr.length();i++){
            JSONObject o=arr.optJSONObject(i);
            if(o==null||!playlistId.equals(o.optString("id")))continue;
            JSONArray ts=o.optJSONArray("tracks"); if(ts==null)ts=new JSONArray();
            for(int j=0;j<ts.length();j++)
                if(t.id.equals(ts.optJSONObject(j).optString("id")))return false;
            try{JSONObject n=new JSONObject();n.put("id",t.id);n.put("name",t.name);
                n.put("subtitle",t.subtitle);n.put("uri",t.uri);
                if(t.genre!=null)n.put("genre",t.genre);ts.put(n);o.put("tracks",ts);}catch(Exception ignored){}
            save(c,arr); return true;
        }
        return false;
    }
    public static void removeTrack(Context c,String playlistId,String trackId){
        JSONArray arr=raw(c);
        for(int i=0;i<arr.length();i++){
            JSONObject o=arr.optJSONObject(i);
            if(o==null||!playlistId.equals(o.optString("id")))continue;
            JSONArray ts=o.optJSONArray("tracks"),next=new JSONArray();
            if(ts!=null)for(int j=0;j<ts.length();j++){
                JSONObject t=ts.optJSONObject(j);
                if(t!=null&&!trackId.equals(t.optString("id")))next.put(t);
            }
            try{o.put("tracks",next);}catch(Exception ignored){}
        }
        save(c,arr);
    }
    public static void delete(Context c,String playlistId){
        JSONArray arr=raw(c),next=new JSONArray();
        for(int i=0;i<arr.length();i++){
            JSONObject o=arr.optJSONObject(i);
            if(o!=null&&!playlistId.equals(o.optString("id")))next.put(o);
        }
        save(c,next);
    }
}
