package com.easyconsultoria.musiccloudplayer;
import android.content.Context;
import org.json.*;
import java.util.*;
public class RecentStore {
    /** Nome de item salvo antigo que não é música (documento/script do Drive). */
    private static boolean looksInvalid(String name){
        if(name==null||name.trim().isEmpty()) return true;
        String n=GenreStore.norm(name);
        return n.contains("pedidos de acesso")||n.contains("apps script")||n.endsWith(" script");
    }
    /** Limpa recentes inválidos salvos por versões anteriores (ao atualizar o app). */
    public static void cleanup(Context c){
        try{
            JSONArray arr=new JSONArray(c.getSharedPreferences("recent",Context.MODE_PRIVATE).getString("items","[]"));
            JSONArray next=new JSONArray();
            for(int i=0;i<arr.length();i++){
                JSONObject o=arr.optJSONObject(i); if(o==null) continue;
                if(o.has("audio")&&!o.optBoolean("audio")) continue;
                if(looksInvalid(o.optString("name"))) continue;
                next.put(o);
            }
            if(next.length()!=arr.length())
                c.getSharedPreferences("recent",Context.MODE_PRIVATE).edit().putString("items",next.toString()).apply();
        }catch(Exception ignored){}
    }
    public static void record(Context c, Track t, String mode){
        if(t==null||!t.isPlayableAudio()) return;
        try{
            JSONArray arr=new JSONArray(c.getSharedPreferences("recent",Context.MODE_PRIVATE).getString("items","[]"));
            JSONArray next=new JSONArray();
            JSONObject o=new JSONObject();
            o.put("id",t.id); o.put("name",t.displayName()); o.put("rawName",t.name);
            o.put("audio",true);
            o.put("subtitle",t.subtitle==null?"":t.subtitle); o.put("mode",mode);
            next.put(o);
            for(int i=0;i<arr.length()&&next.length()<8;i++){
                JSONObject old=arr.optJSONObject(i);
                if(old!=null&&!t.id.equals(old.optString("id"))
                    &&!(old.has("audio")&&!old.optBoolean("audio"))
                    &&!looksInvalid(old.optString("name"))) next.put(old);
            }
            c.getSharedPreferences("recent",Context.MODE_PRIVATE).edit().putString("items",next.toString()).apply();
        }catch(Exception ignored){}
    }
    public static List<String[]> items(Context c){
        cleanup(c);
        List<String[]> out=new ArrayList<>();
        try{
            JSONArray arr=new JSONArray(c.getSharedPreferences("recent",Context.MODE_PRIVATE).getString("items","[]"));
            for(int i=0;i<arr.length()&&out.size()<5;i++){
                JSONObject o=arr.optJSONObject(i);
                if(o!=null) out.add(new String[]{o.optString("name"),o.optString("subtitle"),o.optString("mode","LOCAL")});
            }
        }catch(Exception ignored){}
        return out;
    }
}
