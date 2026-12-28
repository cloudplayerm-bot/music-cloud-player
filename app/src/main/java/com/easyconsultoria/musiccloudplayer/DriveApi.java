package com.easyconsultoria.musiccloudplayer;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
public class DriveApi {
    public static class DriveException extends Exception {
        public final int code;
        DriveException(int c,String m){super(m);code=c;}
    }
    public static List<Track> listAudio(String token) throws Exception {
        List<Track> out=new ArrayList<>();
        String pageToken=null;
        do {
            String q=URLEncoder.encode("mimeType contains 'audio/' and trashed=false","UTF-8");
            String fields=URLEncoder.encode("nextPageToken,files(id,name,mimeType,size)","UTF-8");
            StringBuilder url=new StringBuilder("https://www.googleapis.com/drive/v3/files?q="+q+"&fields="+fields+"&pageSize=100&orderBy=name&spaces=drive");
            if(pageToken!=null) url.append("&pageToken=").append(URLEncoder.encode(pageToken,"UTF-8"));
            HttpURLConnection c=(HttpURLConnection)new URL(url.toString()).openConnection();
            c.setConnectTimeout(20000); c.setReadTimeout(30000);
            c.setRequestProperty("Authorization","Bearer "+token);
            c.setRequestProperty("Accept","application/json");
            int code=c.getResponseCode();
            InputStream in=code>=200&&code<300?c.getInputStream():c.getErrorStream();
            String body=readAll(in);
            if(code<200||code>=300) throw new DriveException(code,body);
            JSONObject json=new JSONObject(body);
            JSONArray files=json.optJSONArray("files");
            if(files!=null) for(int i=0;i<files.length();i++){
                JSONObject f=files.getJSONObject(i);
                String id=f.optString("id"), name=f.optString("name","Música");
                String mime=f.optString("mimeType");
                if(!Track.isAudioFile(name,mime)) continue;
                long size=f.optLong("size",0);
                String sub="Google Drive"+(size>0?" • "+formatSize(size):"");
                Track t=new Track(id,name,sub,"https://www.googleapis.com/drive/v3/files/"+id+"?alt=media");
                t.mime=mime; t.audio=true; out.add(t);
            }
            pageToken=json.optString("nextPageToken",null);
            if(pageToken!=null&&pageToken.isEmpty()) pageToken=null;
        } while(pageToken!=null);
        return out;
    }
    public static List<Track> listFolder(String token,String folderId) throws Exception {
        List<Track> out=new ArrayList<>();
        String pageToken=null;
        do {
            String query="'"+folderId+"' in parents and trashed=false and (mimeType='application/vnd.google-apps.folder' or mimeType contains 'audio/' or mimeType contains 'image/' or name contains '.lrc' or name contains '.txt' or name contains '.mp3' or name contains '.m4a' or name contains '.aac' or name contains '.ogg' or name contains '.opus' or name contains '.flac' or name contains '.wav')";
            String q=URLEncoder.encode(query,"UTF-8");
            String fields=URLEncoder.encode("nextPageToken,files(id,name,mimeType,size)","UTF-8");
            StringBuilder url=new StringBuilder("https://www.googleapis.com/drive/v3/files?q="+q+"&fields="+fields+"&pageSize=200&orderBy=folder,name&spaces=drive");
            if(pageToken!=null) url.append("&pageToken=").append(URLEncoder.encode(pageToken,"UTF-8"));
            HttpURLConnection c=(HttpURLConnection)new URL(url.toString()).openConnection();
            c.setConnectTimeout(20000); c.setReadTimeout(30000);
            c.setRequestProperty("Authorization","Bearer "+token);
            c.setRequestProperty("Accept","application/json");
            int code=c.getResponseCode();
            InputStream in=code>=200&&code<300?c.getInputStream():c.getErrorStream();
            String body=readAll(in);
            if(code<200||code>=300) throw new DriveException(code,body);
            JSONObject json=new JSONObject(body);
            JSONArray files=json.optJSONArray("files");
            if(files!=null) for(int i=0;i<files.length();i++){
                JSONObject f=files.getJSONObject(i);
                String id=f.optString("id"), name=f.optString("name","Sem nome");
                String mime=f.optString("mimeType");
                boolean isFolder="application/vnd.google-apps.folder".equals(mime);
                Track t;
                if(isFolder){ t=new Track(id,name,"Pasta",""); t.folder=true; }
                else if(isCoverImage(name,mime)){ t=new Track(id,name,"Capa","https://www.googleapis.com/drive/v3/files/"+id+"?alt=media"); t.cover=true; }
                else if(LyricsStore.isLyricsFile(name)){ t=new Track(id,name,"Letra","https://www.googleapis.com/drive/v3/files/"+id+"?alt=media"); t.lyrics=true; }
                else if(Track.isAudioFile(name,mime)){
                    long size=f.optLong("size",0);
                    t=new Track(id,name,"Google Drive"+(size>0?" \u2022 "+formatSize(size):""),
                        "https://www.googleapis.com/drive/v3/files/"+id+"?alt=media");
                    t.audio=true;
                }
                else continue; // documento/script/outro arquivo: nunca vira música
                t.mime=mime;
                out.add(t);
            }
            pageToken=json.optString("nextPageToken",null);
            if(pageToken!=null&&pageToken.isEmpty()) pageToken=null;
        } while(pageToken!=null);
        return out;
    }
    public static boolean isCoverImage(String name,String mime){
        if(name==null) return false;
        String n=name.toLowerCase(Locale.ROOT);
        boolean ext=n.endsWith(".jpg")||n.endsWith(".jpeg")||n.endsWith(".png")||n.endsWith(".webp");
        return ext&&(mime==null||mime.isEmpty()||mime.startsWith("image/"));
    }
    public static int coverScore(String name){
        String n=name==null?"":name.toLowerCase(Locale.ROOT);
        int score=0;
        if(n.contains("capa")) score+=50;
        if(n.contains("cover")) score+=50;
        if(n.contains("folder")) score+=40;
        if(n.contains("album")) score+=40;
        if(n.contains("front")) score+=30;
        if(n.contains("arte")) score+=20;
        return score;
    }
    /** Procura .lrc/.txt com o mesmo nome da música em qualquer pasta do Drive e baixa o texto. */
    public static String findLyrics(String token,String baseName) throws Exception {
        String safe=baseName.replace("'","\\'");
        String query="trashed=false and (name='"+safe+".lrc' or name='"+safe+".txt')";
        String q=URLEncoder.encode(query,"UTF-8");
        String fields=URLEncoder.encode("files(id,name)","UTF-8");
        String url="https://www.googleapis.com/drive/v3/files?q="+q+"&fields="+fields+"&pageSize=10&spaces=drive";
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        c.setConnectTimeout(20000); c.setReadTimeout(30000);
        c.setRequestProperty("Authorization","Bearer "+token);
        int code=c.getResponseCode();
        String body=readAll(code>=200&&code<300?c.getInputStream():c.getErrorStream());
        if(code<200||code>=300) throw new DriveException(code,body);
        JSONArray files=new JSONObject(body).optJSONArray("files");
        if(files==null||files.length()==0) return null;
        String chosen=null;
        for(int i=0;i<files.length();i++){
            JSONObject f=files.getJSONObject(i);
            if(f.optString("name").toLowerCase(Locale.ROOT).endsWith(".lrc")){ chosen=f.optString("id"); break; }
            if(chosen==null) chosen=f.optString("id");
        }
        return downloadText(token,chosen);
    }
    public static String downloadText(String token,String fileId) throws Exception {
        HttpURLConnection c=(HttpURLConnection)new URL("https://www.googleapis.com/drive/v3/files/"+fileId+"?alt=media").openConnection();
        c.setConnectTimeout(20000); c.setReadTimeout(30000);
        c.setRequestProperty("Authorization","Bearer "+token);
        c.setInstanceFollowRedirects(true);
        int code=c.getResponseCode();
        String body=readAll(code>=200&&code<300?c.getInputStream():c.getErrorStream());
        if(code<200||code>=300) throw new DriveException(code,body);
        return body;
    }
    /** Busca global: pastas (álbuns) e músicas em todas as pastas acessíveis. */
    public static List<Track> search(String token,String term) throws Exception {
        String safe=term.replace("\\","\\\\").replace("'","\\'");
        String query="trashed=false and name contains '"+safe+"' and (mimeType='application/vnd.google-apps.folder' or mimeType contains 'audio/')";
        String q=URLEncoder.encode(query,"UTF-8");
        String fields=URLEncoder.encode("files(id,name,mimeType,size)","UTF-8");
        String url="https://www.googleapis.com/drive/v3/files?q="+q+"&fields="+fields+"&pageSize=100&orderBy=folder,name&spaces=drive";
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        c.setConnectTimeout(20000); c.setReadTimeout(30000);
        c.setRequestProperty("Authorization","Bearer "+token);
        c.setRequestProperty("Accept","application/json");
        int code=c.getResponseCode();
        String body=readAll(code>=200&&code<300?c.getInputStream():c.getErrorStream());
        if(code<200||code>=300) throw new DriveException(code,body);
        List<Track> folders=new ArrayList<>(), songs=new ArrayList<>();
        JSONArray files=new JSONObject(body).optJSONArray("files");
        if(files!=null) for(int i=0;i<files.length();i++){
            JSONObject f=files.getJSONObject(i);
            String id=f.optString("id"), name=f.optString("name","Sem nome");
            String mime=f.optString("mimeType");
            if("application/vnd.google-apps.folder".equals(mime)){
                Track t=new Track(id,name,"Pasta / álbum",""); t.folder=true; folders.add(t);
            }else if(Track.isAudioFile(name,mime)){
                long size=f.optLong("size",0);
                Track t=new Track(id,name,"Google Drive"+(size>0?" \u2022 "+formatSize(size):""),
                    "https://www.googleapis.com/drive/v3/files/"+id+"?alt=media");
                t.mime=mime; t.audio=true; songs.add(t);
            }
        }
        folders.addAll(songs);
        return folders;
    }
    /** Conta conectada: nome e e-mail. Retorna [nome,email] ou null. */
    public static String[] about(String token) throws Exception {
        String url="https://www.googleapis.com/drive/v3/about?fields="+URLEncoder.encode("user(displayName,emailAddress)","UTF-8");
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        c.setConnectTimeout(15000); c.setReadTimeout(20000);
        c.setRequestProperty("Authorization","Bearer "+token);
        int code=c.getResponseCode();
        String body=readAll(code>=200&&code<300?c.getInputStream():c.getErrorStream());
        if(code<200||code>=300) throw new DriveException(code,body);
        JSONObject user=new JSONObject(body).optJSONObject("user");
        if(user==null) return null;
        return new String[]{user.optString("displayName",""),user.optString("emailAddress","")};
    }
    static String readAll(InputStream in) throws IOException {
        if(in==null) return "";
        ByteArrayOutputStream b=new ByteArrayOutputStream(); byte[] buf=new byte[8192]; int n;
        while((n=in.read(buf))!=-1) b.write(buf,0,n);
        return new String(b.toByteArray(),StandardCharsets.UTF_8);
    }
    static String formatSize(long s){
        if(s<1024) return s+" B";
        if(s<1024*1024) return String.format(Locale.US,"%.0f KB",s/1024.0);
        return String.format(Locale.US,"%.1f MB",s/1024.0/1024.0);
    }
}
