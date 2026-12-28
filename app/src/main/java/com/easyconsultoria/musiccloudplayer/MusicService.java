package com.easyconsultoria.musiccloudplayer;
import android.app.*;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import androidx.annotation.Nullable;
import androidx.media3.common.*;
import androidx.media3.datasource.*;
import androidx.media3.exoplayer.*;
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory;
import androidx.media3.session.*;
import java.util.*;
public class MusicService extends MediaSessionService {
    private ExoPlayer player; private MediaSession session;
    @Override public void onCreate(){
        super.onCreate();
        DefaultHttpDataSource.Factory http=new DefaultHttpDataSource.Factory()
            .setUserAgent("MusicCloudPlayer/2.6").setAllowCrossProtocolRedirects(true);
        // DefaultDataSource handles file://, content://, asset etc. and delegates http(s) to http factory.
        // (Before, only the HTTP factory was set, so downloaded local files failed to play.)
        DataSource.Factory upstream=new DefaultDataSource.Factory(this,http);
        // Add fresh Drive token only to remote requests, never to local files.
        DataSource.Factory factory=new ResolvingDataSource.Factory(upstream,spec->{
            String scheme=spec.uri.getScheme();
            if("http".equals(scheme)||"https".equals(scheme)){
                android.content.SharedPreferences prefs=getSharedPreferences("cloud_prefs",MODE_PRIVATE);
                String token=prefs.getString("drive_token",null);
                if(token!=null&&!token.isEmpty()){
                    Map<String,String> headers=new HashMap<>(spec.httpRequestHeaders);
                    headers.put("Authorization","Bearer "+token);
                    return spec.buildUpon().setHttpRequestHeaders(headers).build();
                }
            }
            return spec;
        });
        player=new ExoPlayer.Builder(this)
            .setMediaSourceFactory(new DefaultMediaSourceFactory(this).setDataSourceFactory(factory))
            .setAudioAttributes(new AudioAttributes.Builder().setUsage(C.USAGE_MEDIA).setContentType(C.AUDIO_CONTENT_TYPE_MUSIC).build(),true)
            .setHandleAudioBecomingNoisy(true).build();
        // Faixa que falha (arquivo inválido, sem internet) não prende o miniplayer:
        // pula para a próxima da fila; se não houver próxima válida, limpa a fila.
        player.addListener(new Player.Listener(){
            private int consecutiveErrors=0;
            @Override public void onMediaItemTransition(MediaItem item,int reason){ consecutiveErrors=0; }
            @Override public void onIsPlayingChanged(boolean isPlaying){ if(isPlaying) consecutiveErrors=0; }
            @Override public void onPlayerError(PlaybackException error){
                consecutiveErrors++;
                int count=player.getMediaItemCount();
                int idx=player.getCurrentMediaItemIndex();
                if(count>1&&consecutiveErrors<count){
                    int next=idx+1<count?idx+1:0;
                    player.seekTo(next,0);
                    player.prepare();
                    player.play();
                }else{
                    // nenhuma faixa válida para continuar: não deixar miniplayer preso
                    player.stop();
                    player.clearMediaItems();
                    consecutiveErrors=0;
                }
            }
        });
        session=new MediaSession.Builder(this,player).build();
        if(Build.VERSION.SDK_INT>=Build.VERSION_CODES.O){
            NotificationChannel ch=new NotificationChannel("music_channel","Música",NotificationManager.IMPORTANCE_LOW);
            NotificationManager nm=getSystemService(NotificationManager.class);
            if(nm!=null) nm.createNotificationChannel(ch);
        }
        try{
            setMediaNotificationProvider(new DefaultMediaNotificationProvider.Builder(this).setChannelId("music_channel").build());
        }catch(Exception ignored){}
    }
    @Nullable @Override public MediaSession onGetSession(MediaSession.ControllerInfo info){return session;}
    @Override public void onTaskRemoved(Intent rootIntent){
        if(player==null||!player.getPlayWhenReady()||player.getMediaItemCount()==0) stopSelf();
        super.onTaskRemoved(rootIntent);
    }
    @Override public void onDestroy(){
        if(session!=null){ if(session.getPlayer()!=null) session.getPlayer().release(); session.release(); session=null; }
        super.onDestroy();
    }
}
