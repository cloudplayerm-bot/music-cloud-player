package com.easyconsultoria.musiccloudplayer;
import android.media.MediaMetadataRetriever;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;
/** Busca de letras na LRCLIB (fonte pública gratuita, sem chave): https://lrclib.net/api */
public class LyricsSearch {
    public static final String ENDPOINT="https://lrclib.net/api/search";
    public static class Candidate{
        public long id; public String track,artist,album,synced,plain; public double duration; public int score;
        public boolean hasSync(){return synced!=null&&!synced.trim().isEmpty();}
        public String lyrics(){return hasSync()?synced:plain;}
        public String label(){
            StringBuilder b=new StringBuilder();
            b.append(track==null?"Música":track);
            if(artist!=null&&!artist.isEmpty()) b.append(" — ").append(artist);
            if(album!=null&&!album.isEmpty()) b.append("\n").append(album);
            b.append(hasSync()?"\n♪ sincronizada (karaokê)":"\nletra simples");
            if(duration>0) b.append(" • ").append((int)duration/60).append(":")
                .append(String.format(Locale.US,"%02d",(int)duration%60));
            return b.toString();
        }
    }
    public static class Query{ public String title="",artist=""; }
    /** Limpa número da faixa, extensão e ruídos; separa "Artista - Música" quando houver. */
    public static Query buildQuery(String rawTitle,String artistHint,String mediaId){
        Query q=new Query();
        String t=LyricsStore.baseName(rawTitle==null?"":rawTitle).replace('_',' ').trim();
        t=t.replaceAll("(?i)\\[(official|oficial|video|vídeo|audio|áudio|lyrics?|letra|hd|4k)[^\\]]*\\]"," ");
        t=t.replaceAll("(?i)\\((official|oficial|video|vídeo|audio|áudio|lyrics?|letra|hd|4k)[^)]*\\)"," ");
        t=t.replaceAll("^\\s*\\d{1,3}\\s*[-–.)]\\s*","").trim();
        String artist=cleanArtist(artistHint);
        // ID3 do arquivo baixado ajuda quando o nome é genérico
        if(mediaId!=null&&mediaId.startsWith("/")){
            try{
                MediaMetadataRetriever r=new MediaMetadataRetriever();
                r.setDataSource(mediaId);
                String a=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST);
                if(a==null||a.trim().isEmpty()) a=r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST);
                if(artist.isEmpty()&&a!=null) artist=cleanArtist(a);
                r.release();
            }catch(Exception ignored){}
        }
        String[] parts=t.split("\\s+[-–]\\s+",2);
        if(parts.length==2&&!parts[0].trim().isEmpty()&&!parts[1].trim().isEmpty()
            &&!parts[0].trim().matches("\\d+")){
            if(artist.isEmpty()) artist=cleanArtist(parts[0]);
            // se a primeira parte é o artista conhecido, o título é a segunda
            if(norm(parts[0]).equals(norm(artist))||artist.isEmpty()) t=parts[1].trim();
            else if(norm(artist).contains(norm(parts[0]))||norm(parts[0]).contains(norm(artist))) t=parts[1].trim();
        }
        t=t.replaceAll("(?i)\\s*[-–]\\s*(official|oficial|ao vivo|live|video|vídeo|audio|áudio).*$","").trim();
        q.title=t.replaceAll("\\s+"," ").trim();
        q.artist=artist;
        return q;
    }
    private static String cleanArtist(String a){
        if(a==null) return "";
        String s=a.trim();
        String low=norm(s);
        if(low.isEmpty()||low.startsWith("google drive")||low.startsWith("offline")
            ||low.equals("musicas")||low.equals("musicas e pastas")||low.equals("pasta")
            ||low.equals("pasta / album")||low.equals("favoritos")) return "";
        s=s.split("\\s+•\\s+")[0].trim();
        String[] parts=s.split("\\s+[-–]\\s+",2);
        if(parts.length==2) s=parts[0].trim(); // "Calcinha Preta - Atemporal" -> artista
        return s.replaceAll("\\s+"," ").trim();
    }
    public static String norm(String s){
        if(s==null) return "";
        String n=Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}","");
        return n.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9 ]"," ").replaceAll("\\s+"," ").trim();
    }
    public static List<Candidate> search(Query q,long durationSec) throws Exception{
        LinkedHashMap<Long,Candidate> byId=new LinkedHashMap<>();
        List<String> urls=new ArrayList<>();
        if(!q.artist.isEmpty())
            urls.add(ENDPOINT+"?track_name="+enc(q.title)+"&artist_name="+enc(q.artist));
        urls.add(ENDPOINT+"?q="+enc((q.artist+" "+q.title).trim()));
        if(!q.artist.isEmpty()) urls.add(ENDPOINT+"?track_name="+enc(q.title));
        for(String url:urls){
            try{
                JSONArray arr=new JSONArray(httpGet(url));
                for(int i=0;i<arr.length();i++){
                    JSONObject o=arr.getJSONObject(i);
                    Candidate c=new Candidate();
                    c.id=o.optLong("id",i);
                    c.track=o.optString("trackName",o.optString("name",""));
                    c.artist=o.optString("artistName","");
                    c.album=o.optString("albumName","");
                    c.duration=o.optDouble("duration",0);
                    c.synced=o.isNull("syncedLyrics")?null:o.optString("syncedLyrics",null);
                    c.plain=o.isNull("plainLyrics")?null:o.optString("plainLyrics",null);
                    if(o.optBoolean("instrumental",false)) continue;
                    if((c.synced==null||c.synced.trim().isEmpty())&&(c.plain==null||c.plain.trim().isEmpty())) continue;
                    c.score=score(c,q,durationSec);
                    Candidate old=byId.get(c.id);
                    if(old==null||c.score>old.score) byId.put(c.id,c);
                }
            }catch(Exception e){
                if(byId.isEmpty()&&url.equals(urls.get(urls.size()-1))) throw e;
            }
            // já achou sincronizada com título/artista batendo: não gasta mais dados
            boolean strong=false;
            for(Candidate c:byId.values()) if(c.hasSync()&&c.score>=90) strong=true;
            if(strong) break;
        }
        List<Candidate> out=new ArrayList<>(byId.values());
        out.sort((a,b)->Integer.compare(b.score,a.score));
        if(out.size()>8) out=new ArrayList<>(out.subList(0,8));
        return out;
    }
    private static int score(Candidate c,Query q,long durationSec){
        int s=0;
        String ct=norm(c.track), qt=norm(q.title), ca=norm(c.artist), qa=norm(q.artist);
        if(ct.equals(qt)) s+=50;
        else if(!qt.isEmpty()&&(ct.contains(qt)||qt.contains(ct))) s+=30;
        if(!qa.isEmpty()){
            if(ca.equals(qa)) s+=40;
            else if(ca.contains(qa)||qa.contains(ca)) s+=25;
        }
        if(c.hasSync()) s+=25;
        if(durationSec>0&&c.duration>0){
            double diff=Math.abs(c.duration-durationSec);
            if(diff<=3) s+=20; else if(diff<=8) s+=12; else if(diff<=20) s+=5; else if(diff>60) s-=15;
        }
        return s;
    }
    private static String enc(String s) throws Exception{
        return URLEncoder.encode(s==null?"":s,"UTF-8");
    }
    private static String httpGet(String url) throws Exception{
        HttpURLConnection conn=(HttpURLConnection)new URL(url).openConnection();
        conn.setConnectTimeout(12000); conn.setReadTimeout(15000);
        conn.setRequestProperty("User-Agent","MusicCloudPlayer/2.5 (Android)");
        conn.setRequestProperty("Accept","application/json");
        int code=conn.getResponseCode();
        InputStream in=code>=200&&code<300?conn.getInputStream():conn.getErrorStream();
        if(in==null) throw new IOException("HTTP "+code);
        ByteArrayOutputStream bos=new ByteArrayOutputStream();
        byte[] buf=new byte[8192]; int n;
        while((n=in.read(buf))>0) bos.write(buf,0,n);
        in.close(); conn.disconnect();
        if(code<200||code>=300) throw new IOException("HTTP "+code);
        return new String(bos.toByteArray(),StandardCharsets.UTF_8);
    }
}
