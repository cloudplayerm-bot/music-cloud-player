package com.easyconsultoria.musiccloudplayer;
import android.content.*;
import android.os.*;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.*;
import androidx.media3.common.*;
import androidx.media3.session.*;
import com.google.common.util.concurrent.*;
/** Miniplayer global: aparece em todas as telas quando há música carregada. Toque expande. */
public class MiniPlayer implements DefaultLifecycleObserver {
    private final AppCompatActivity activity;
    private final View root, art, eq1, eq2, eq3;
    private final ImageView coverImg, coverIcon;
    private String coverForId=null;
    private final java.util.concurrent.ExecutorService coverExecutor=java.util.concurrent.Executors.newSingleThreadExecutor();
    private final TextView title, artist;
    private final ImageView imgPlay;
    private final ProgressBar progress;
    private androidx.media3.session.MediaController controller;
    private ListenableFuture<androidx.media3.session.MediaController> future;
    private boolean shown=false, destroyed=false;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable ticker=new Runnable(){@Override public void run(){updateProgress();handler.postDelayed(this,500);}};

    public static MiniPlayer attach(AppCompatActivity a){
        View root=a.findViewById(R.id.miniPlayer);
        if(root==null) return null;
        MiniPlayer mp=new MiniPlayer(a,root);
        a.getLifecycle().addObserver(mp);
        return mp;
    }
    private MiniPlayer(AppCompatActivity a,View root){
        activity=a; this.root=root;
        art=root.findViewById(R.id.miniArt);
        coverImg=root.findViewById(R.id.miniCoverImg); coverIcon=root.findViewById(R.id.miniCoverIcon);
        title=root.findViewById(R.id.miniTitle); artist=root.findViewById(R.id.miniArtist);
        imgPlay=root.findViewById(R.id.miniImgPlay); progress=root.findViewById(R.id.miniProgress);
        eq1=root.findViewById(R.id.miniEq1); eq2=root.findViewById(R.id.miniEq2); eq3=root.findViewById(R.id.miniEq3);
        root.setOnClickListener(v->Anim.press(v,()->{
            Intent i=new Intent(activity,NowPlayingActivity.class);
            activity.startActivity(i);
            activity.overridePendingTransition(R.anim.slide_up,R.anim.fade_in);
        }));
        root.findViewById(R.id.miniBtnPlay).setOnClickListener(v->Anim.press(v,()->{
            if(controller==null) return;
            if(controller.isPlaying()) controller.pause(); else controller.play();
        }));
        root.findViewById(R.id.miniBtnNext).setOnClickListener(v->Anim.press(v,()->{
            if(controller!=null) controller.seekToNextMediaItem();
        }));
        SessionToken st=new SessionToken(a,new ComponentName(a,MusicService.class));
        future=new androidx.media3.session.MediaController.Builder(a,st).buildAsync();
        future.addListener(()->{
            if(destroyed) return;
            try{
                controller=future.get();
                controller.addListener(new Player.Listener(){
                    @Override public void onIsPlayingChanged(boolean p){refresh();}
                    @Override public void onMediaItemTransition(MediaItem item,int r){refresh();}
                });
                refresh();
            }catch(Exception ignored){}
        },MoreExecutors.directExecutor());
        handler.post(ticker);
    }
    private void refresh(){
        if(controller==null||destroyed) return;
        MediaItem item=controller.getCurrentMediaItem();
        // Faixa inválida de versão anterior presa no miniplayer (documento/script
        // tratado como música): limpa a fila em vez de mostrar preso.
        if(item!=null&&item.mediaMetadata.title!=null){
            android.os.Bundle ex=item.mediaMetadata.extras;
            boolean markedAudio=ex!=null&&ex.getBoolean("is_audio",false);
            String title=item.mediaMetadata.title.toString();
            if(!markedAudio&&GenreStore.norm(title).contains("pedidos de acesso")){
                controller.stop(); controller.clearMediaItems();
                root.setVisibility(View.GONE); shown=false; return;
            }
        }
        boolean has=item!=null&&item.mediaMetadata.title!=null&&controller.getMediaItemCount()>0;
        if(!has){ root.setVisibility(View.GONE); shown=false; return; }
        title.setText(item.mediaMetadata.title);
        artist.setText(item.mediaMetadata.artist!=null?item.mediaMetadata.artist:"");
        int[] albums={R.drawable.bg_album_1,R.drawable.bg_album_2,R.drawable.bg_album_3,R.drawable.bg_album_4,R.drawable.bg_album_5,R.drawable.bg_album_6};
        String id=item.mediaId!=null?item.mediaId:"";
        art.setBackgroundResource(albums[Math.abs(id.hashCode())%albums.length]);
        art.setClipToOutline(true);
        if(!id.equals(coverForId)){
            coverForId=id;
            coverImg.setVisibility(View.GONE); coverIcon.setVisibility(View.VISIBLE);
            final String fid=id, ftitle=item.mediaMetadata.title!=null?item.mediaMetadata.title.toString():null;
            coverExecutor.execute(()->{
                android.graphics.Bitmap bmp=CoverStore.loadForTrack(activity,fid,ftitle,200);
                if(bmp!=null) activity.runOnUiThread(()->{
                    if(fid.equals(coverForId)&&!destroyed){
                        coverImg.setImageBitmap(bmp); coverImg.setVisibility(View.VISIBLE); coverIcon.setVisibility(View.GONE);
                    }
                });
            });
        }
        boolean playing=controller.isPlaying();
        imgPlay.setImageResource(playing?R.drawable.ic_pause:R.drawable.ic_play);
        if(!shown){ shown=true; Anim.slideUpIn(root); }
        else root.setVisibility(View.VISIBLE);
        if(playing){ animateEq(eq1,320); animateEq(eq2,240); animateEq(eq3,400); }
        else { eq1.animate().cancel(); eq2.animate().cancel(); eq3.animate().cancel();
               eq1.setScaleY(1f); eq2.setScaleY(1f); eq3.setScaleY(1f); }
        updateProgress();
    }
    private void animateEq(View v,long dur){
        v.animate().cancel(); v.setPivotY(v.getHeight());
        v.animate().scaleY(0.35f).setDuration(dur).withEndAction(()->{
            if(controller!=null&&controller.isPlaying()&&!destroyed)
                v.animate().scaleY(1.15f).setDuration(dur).withEndAction(()->animateEq(v,dur)).start();
        }).start();
    }
    private void updateProgress(){
        if(controller==null) return;
        long dur=controller.getDuration(), pos=controller.getCurrentPosition();
        progress.setProgress(dur>0?(int)Math.max(0,Math.min(1000,pos*1000/dur)):0);
    }
    @Override public void onResume(LifecycleOwner owner){ refresh(); }
    @Override public void onDestroy(LifecycleOwner owner){
        destroyed=true; handler.removeCallbacks(ticker); coverExecutor.shutdownNow();
        if(future!=null) androidx.media3.session.MediaController.releaseFuture(future);
    }
}
