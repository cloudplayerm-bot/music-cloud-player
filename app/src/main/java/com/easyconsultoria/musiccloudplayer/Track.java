package com.easyconsultoria.musiccloudplayer;
import java.util.Locale;
public class Track {
    public final String id, name, subtitle, uri;
    public boolean folder=false;
    public boolean lyrics=false;
    public boolean cover=false;
    /** true somente quando a origem confirmou arquivo de áudio (mime audio/* ou extensão). */
    public boolean audio=false;
    public String mime=null;
    public String genre=null;
    public Track(String id,String name,String subtitle,String uri){this.id=id;this.name=name;this.subtitle=subtitle;this.uri=uri;}
    public String displayName(){
        String n=name==null?"Música":name;
        int dot=n.lastIndexOf('.');
        if(dot>0 && n.length()-dot<=5) n=n.substring(0,dot);
        return n.replace('_',' ').trim();
    }
    public static boolean hasAudioExtension(String name){
        if(name==null) return false;
        String n=name.toLowerCase(Locale.ROOT).trim();
        return n.endsWith(".mp3")||n.endsWith(".m4a")||n.endsWith(".aac")||n.endsWith(".ogg")
            ||n.endsWith(".opus")||n.endsWith(".flac")||n.endsWith(".wav")||n.endsWith(".oga");
    }
    /**
     * Áudio real: mime audio/*, ou extensão de áudio quando o mime é genérico/ausente.
     * Documento, script, planilha etc. (mime conhecido não-áudio) nunca é música,
     * mesmo que o nome pareça. Foi assim que o arquivo do Apps Script
     * "MusicCloud Pedidos de Acesso" entrou na lista e travou o miniplayer.
     */
    public static boolean isAudioFile(String name,String mime){
        String m=mime==null?"":mime.toLowerCase(Locale.ROOT).trim();
        if(m.startsWith("audio/")) return true;
        if(!m.isEmpty()&&!m.equals("application/octet-stream")&&!m.equals("binary/octet-stream")) return false;
        return hasAudioExtension(name);
    }
    /** Pode entrar em lista de músicas, fila, busca, gênero e recentes. */
    public boolean isPlayableAudio(){
        if(folder||lyrics||cover) return false;
        if(audio) return true;
        if(mime!=null&&!mime.isEmpty()) return isAudioFile(name,mime);
        // itens salvos (favoritos/registro) sem mime: só com extensão de áudio
        return hasAudioExtension(name);
    }
}
