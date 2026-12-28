package com.easyconsultoria.musiccloudplayer;
import android.animation.ObjectAnimator;
import android.content.*;
import android.graphics.*;
import android.os.*;
import android.text.*;
import android.text.style.*;
import android.net.*;
import androidx.appcompat.app.AlertDialog;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.*;
import androidx.media3.session.*;
import com.google.common.util.concurrent.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.concurrent.*;
/** Reprodutor expandido (abre ao tocar no miniplayer), com tela de letras. */
public class NowPlayingActivity extends AppCompatActivity {
    private androidx.media3.session.MediaController controller;
    private ListenableFuture<androidx.media3.session.MediaController> future;
    private TextView txtTitle,txtArtist,txtGenre,txtCurrent,txtDuration,btnShuffle,btnRepeat,txtLyrics,txtLyricsSource;
    private SeekBar seekBar; private ImageView imgPlay,coverImg,coverIcon; private View albumArt,glow,lyricsPanel,lyricsEditBox;
    private boolean hasCoverPhoto=false;
    private ScrollView lyricsScroll; private EditText editLyrics;
    private boolean seeking=false, lyricsOpen=false, searchingLyrics=false;
    private String currentArtistHint=null;
    private android.widget.Button btnSearchLyrics;
    private String currentId=null, currentTitle=null, rawLyrics=null;
    private List<LyricsStore.Line> lines=new ArrayList<>();
    private int activeLine=-2;
    private ObjectAnimator spinAnim, glowAnim;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ExecutorService executor=Executors.newSingleThreadExecutor();
    private final Runnable ticker=new Runnable(){@Override public void run(){updateSeek();handler.postDelayed(this,300);}};

    @Override protected void onCreate(Bundle s){
        super.onCreate(s); setContentView(R.layout.activity_now_playing);
        txtTitle=findViewById(R.id.npTitle); txtArtist=findViewById(R.id.npArtist); txtGenre=findViewById(R.id.npGenre);
        txtCurrent=findViewById(R.id.npCurrent); txtDuration=findViewById(R.id.npDuration);
        seekBar=findViewById(R.id.npSeekBar); imgPlay=findViewById(R.id.npImgPlay);
        albumArt=findViewById(R.id.npAlbumArt); glow=findViewById(R.id.npGlow);
        coverImg=findViewById(R.id.npCoverImg); coverIcon=findViewById(R.id.npCoverIcon);
        albumArt.setClipToOutline(true);
        btnShuffle=findViewById(R.id.npBtnShuffle); btnRepeat=findViewById(R.id.npBtnRepeat);
        lyricsPanel=findViewById(R.id.lyricsPanel); lyricsEditBox=findViewById(R.id.lyricsEditBox);
        txtLyrics=findViewById(R.id.txtLyrics); txtLyricsSource=findViewById(R.id.txtLyricsSource);
        lyricsScroll=findViewById(R.id.lyricsScroll); editLyrics=findViewById(R.id.editLyrics);
        btnSearchLyrics=findViewById(R.id.btnSearchLyrics);
        btnSearchLyrics.setOnClickListener(v->Anim.press(v,()->searchLyrics(false)));
        txtLyrics.setMovementMethod(android.text.method.LinkMovementMethod.getInstance());
        txtLyrics.setHighlightColor(0x00000000);
        findViewById(R.id.npBtnBack).setOnClickListener(v->{finish();overridePendingTransition(R.anim.fade_in,R.anim.slide_down);});
        Anim.stagger(albumArt,txtTitle,txtArtist,seekBar,findViewById(R.id.npBtnLyrics));
        albumArt.setScaleX(0.85f); albumArt.setScaleY(0.85f);
        albumArt.animate().scaleX(1f).scaleY(1f).setDuration(650).start();
        findViewById(R.id.npBtnPlay).setOnClickListener(v->Anim.press(v,()->{
            if(controller==null) return;
            if(controller.isPlaying()) controller.pause(); else controller.play();
        }));
        findViewById(R.id.npBtnNext).setOnClickListener(v->Anim.press(v,()->{if(controller!=null)controller.seekToNextMediaItem();}));
        findViewById(R.id.npBtnPrev).setOnClickListener(v->Anim.press(v,()->{if(controller!=null)controller.seekToPreviousMediaItem();}));
        btnShuffle.setOnClickListener(v->Anim.press(v,()->{
            if(controller==null) return;
            boolean on=!controller.getShuffleModeEnabled(); controller.setShuffleModeEnabled(on);
            btnShuffle.setTextColor(on?0xFF1ED760:0xFFB3B3B3);
        }));
        btnRepeat.setOnClickListener(v->Anim.press(v,()->{
            if(controller==null) return;
            int next=controller.getRepeatMode()==Player.REPEAT_MODE_OFF?Player.REPEAT_MODE_ALL:
                controller.getRepeatMode()==Player.REPEAT_MODE_ALL?Player.REPEAT_MODE_ONE:Player.REPEAT_MODE_OFF;
            controller.setRepeatMode(next); updateRepeatUi();
        }));
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar sb,int p,boolean fromUser){if(fromUser)txtCurrent.setText(fmt(p));}
            public void onStartTrackingTouch(SeekBar sb){seeking=true;}
            public void onStopTrackingTouch(SeekBar sb){seeking=false;if(controller!=null)controller.seekTo(sb.getProgress());}
        });
        txtGenre.setOnClickListener(v->{
            if(currentId==null) return;
            Track t=new Track(currentId,currentTitle,"","");
            GenreStore.showPicker(this,t,this::updateGenreChip);
        });
        findViewById(R.id.npBtnLyrics).setOnClickListener(v->Anim.press(v,this::toggleLyrics));
        findViewById(R.id.btnCloseLyrics).setOnClickListener(v->toggleLyrics());
        findViewById(R.id.btnEditLyrics).setOnClickListener(v->{
            editLyrics.setText(rawLyrics!=null?rawLyrics:"");
            lyricsScroll.setVisibility(View.GONE); lyricsEditBox.setVisibility(View.VISIBLE);
            Anim.stagger(lyricsEditBox);
        });
        findViewById(R.id.btnCancelLyrics).setOnClickListener(v->{
            lyricsEditBox.setVisibility(View.GONE); lyricsScroll.setVisibility(View.VISIBLE);
        });
        findViewById(R.id.btnSaveLyrics).setOnClickListener(v->Anim.press(v,()->{
            String text=editLyrics.getText().toString();
            LyricsStore.save(this,currentId,currentTitle,text);
            setLyrics(text,"Letra salva por você neste aparelho");
            lyricsEditBox.setVisibility(View.GONE); lyricsScroll.setVisibility(View.VISIBLE);
            Toast.makeText(this,"Letra salva ✓",Toast.LENGTH_SHORT).show();
        }));
        SessionToken st=new SessionToken(this,new ComponentName(this,MusicService.class));
        future=new androidx.media3.session.MediaController.Builder(this,st).buildAsync();
        future.addListener(()->{
            try{
                controller=future.get();
                controller.addListener(new Player.Listener(){
                    @Override public void onIsPlayingChanged(boolean p){updatePlayUi(p);}
                    @Override public void onMediaItemTransition(MediaItem item,int r){updateNowPlaying();}
                });
                updatePlayUi(controller.isPlaying()); updateNowPlaying(); updateRepeatUi();
                btnShuffle.setTextColor(controller.getShuffleModeEnabled()?0xFF1ED760:0xFFB3B3B3);
            }catch(Exception e){ Toast.makeText(this,"Erro ao iniciar o player",Toast.LENGTH_LONG).show(); }
        },MoreExecutors.directExecutor());
        handler.post(ticker);
    }
    private void updateRepeatUi(){
        if(controller==null) return;
        int m=controller.getRepeatMode();
        btnRepeat.setTextColor(m==Player.REPEAT_MODE_OFF?0xFFB3B3B3:0xFF1ED760);
        btnRepeat.setText(m==Player.REPEAT_MODE_ONE?"↻¹":"↻");
    }
    private void updateNowPlaying(){
        if(controller==null) return;
        MediaItem item=controller.getCurrentMediaItem();
        if(item==null||item.mediaMetadata.title==null) return;
        String id=item.mediaId, title=item.mediaMetadata.title.toString();
        txtTitle.setText(title);
        txtArtist.setText(item.mediaMetadata.artist!=null?item.mediaMetadata.artist:"");
        currentArtistHint=item.mediaMetadata.albumTitle!=null?item.mediaMetadata.albumTitle.toString()
            :(item.mediaMetadata.artist!=null?item.mediaMetadata.artist.toString():null);
        int[] albums={R.drawable.bg_album_1,R.drawable.bg_album_2,R.drawable.bg_album_3,R.drawable.bg_album_4,R.drawable.bg_album_5,R.drawable.bg_album_6};
        albumArt.setBackgroundResource(albums[Math.abs((id==null?"":id).hashCode())%albums.length]);
        if(!title.equals(currentTitle)||!Objects.equals(id,currentId)){
            currentId=id; currentTitle=title; loadLyrics(); loadCover(id,title); updateGenreChip();
            txtTitle.setAlpha(0f); txtTitle.setTranslationY(18f);
            txtTitle.animate().alpha(1f).translationY(0f).setDuration(420).start();
        }
    }
    private void updateGenreChip(){
        if(currentId==null){txtGenre.setText("+ Definir gênero");return;}
        Track t=new Track(currentId,currentTitle,"","");
        String g=GenreStore.genre(this,t);
        if(g==null&&controller!=null&&controller.getCurrentMediaItem()!=null
            &&controller.getCurrentMediaItem().mediaMetadata.genre!=null)
            g=controller.getCurrentMediaItem().mediaMetadata.genre.toString();
        txtGenre.setText(g!=null?"♪ "+g+"  ✎":"+ Definir gênero");
    }
    private void loadCover(String id,String title){
        hasCoverPhoto=false;
        coverImg.setVisibility(View.GONE); coverIcon.setVisibility(View.VISIBLE);
        if(spinAnim!=null) spinAnim.cancel();
        albumArt.setRotation(0f);
        executor.execute(()->{
            android.graphics.Bitmap bmp=CoverStore.loadForTrack(this,id,title,800);
            runOnUiThread(()->{
                if(!Objects.equals(id,currentId)) return;
                if(bmp!=null){
                    hasCoverPhoto=true;
                    coverImg.setImageBitmap(bmp);
                    coverImg.setAlpha(0f); coverImg.setVisibility(View.VISIBLE);
                    coverImg.animate().alpha(1f).setDuration(450).start();
                    coverIcon.setVisibility(View.GONE);
                    albumArt.setRotation(0f);
                    if(spinAnim!=null) spinAnim.cancel();
                }
            });
        });
    }
    private void loadLyrics(){
        rawLyrics=null; lines=new ArrayList<>(); activeLine=-2;
        String saved=LyricsStore.get(this,currentId,currentTitle);
        if(saved!=null&&!saved.trim().isEmpty()){ setLyrics(saved,"Letra salva neste aparelho"); return; }
        setLyrics(null,"Procurando letra…");
        final String id=currentId, title=currentTitle;
        executor.execute(()->{
            String found=null, source=null;
            try{
                // arquivo .lrc/.txt ao lado do mp3 baixado
                if(id!=null&&id.startsWith("/")){
                    File audio=new File(id); String base=LyricsStore.baseName(audio.getName());
                    for(String ext:new String[]{".lrc",".txt"}){
                        File f=new File(audio.getParentFile(),base+ext);
                        if(f.exists()){ found=new String(Files.readAllBytes(f.toPath()),StandardCharsets.UTF_8);
                            source="Letra do arquivo "+f.getName(); break; }
                    }
                }
                if(found==null){
                    String token=getSharedPreferences("cloud_prefs",MODE_PRIVATE).getString("drive_token",null);
                    if(token!=null&&!token.isEmpty()&&title!=null){
                        found=DriveApi.findLyrics(token,LyricsStore.baseName(title));
                        if(found!=null) source="Letra do arquivo no Google Drive";
                    }
                }
            }catch(Exception ignored){}
            final String f=found, src=source;
            runOnUiThread(()->{
                if(!Objects.equals(id,currentId)) return;
                if(f!=null&&!f.trim().isEmpty()){
                    LyricsStore.save(this,id,title,f);
                    setLyrics(f,src);
                }else setLyrics(null,"Sem letra ainda. Toque em Buscar letra para trazer da internet, ou em Editar / colar.");
                    maybeAutoSearchLyrics();
            });
        });
    }
    private void setLyrics(String raw,String source){
        rawLyrics=raw; lines=LyricsStore.parse(raw); activeLine=-2;
        if(btnSearchLyrics!=null&&!searchingLyrics)
            btnSearchLyrics.setText(raw!=null&&!raw.trim().isEmpty()?"🔍  Buscar outra letra":"🔍  Buscar letra");
        txtLyricsSource.setText(source!=null?source:"");
        renderLyrics(-1);
        lyricsScroll.post(()->lyricsScroll.scrollTo(0,0));
    }
    private void renderLyrics(int active){
        if(lines.isEmpty()){
            txtLyrics.setText("♪\n\nNenhuma letra para esta música ainda.\nToque em Buscar letra.");
            return;
        }
        boolean synced=LyricsStore.hasSync(lines);
        SpannableStringBuilder sb=new SpannableStringBuilder();
        for(int i=0;i<lines.size();i++){
            int start=sb.length();
            sb.append(lines.get(i).text.isEmpty()?"♪":lines.get(i).text);
            int end=sb.length();
            if(synced&&lines.get(i).timeMs>=0){
                final long t=lines.get(i).timeMs;
                sb.setSpan(new ClickableSpan(){
                    @Override public void onClick(View v){ if(controller!=null) controller.seekTo(t); }
                    @Override public void updateDrawState(TextPaint ds){ ds.setUnderlineText(false); }
                },start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            if(i==active){
                sb.setSpan(new ForegroundColorSpan(0xFF1ED760),start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new StyleSpan(Typeface.BOLD),start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new RelativeSizeSpan(1.32f),start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }else if(active>=0&&(i==active-1||i==active+1)){
                sb.setSpan(new ForegroundColorSpan(0xFFFFFFFF),start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new RelativeSizeSpan(1.05f),start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }else if(active>=0&&i<active){
                sb.setSpan(new ForegroundColorSpan(0xFF777777),start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new RelativeSizeSpan(0.92f),start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }else if(active>=0){
                sb.setSpan(new ForegroundColorSpan(0xFFB3B3B3),start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                sb.setSpan(new RelativeSizeSpan(0.95f),start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            if(i<lines.size()-1) sb.append("\n");
        }
        txtLyrics.setText(sb);
    }
    private boolean onWifi(){
        try{
            ConnectivityManager cm=(ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
            Network n=cm==null?null:cm.getActiveNetwork();
            NetworkCapabilities cap=n==null?null:cm.getNetworkCapabilities(n);
            return cap!=null&&cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI);
        }catch(Exception e){ return false; }
    }
    private void maybeAutoSearchLyrics(){
        if(!lyricsOpen||searchingLyrics) return;
        if(rawLyrics!=null&&!rawLyrics.trim().isEmpty()) return;
        if(!ProfileStore.autoLyrics(this)||!onWifi()) return;
        searchLyrics(true);
    }
    private void searchLyrics(boolean auto){
        if(searchingLyrics||currentTitle==null) return;
        searchingLyrics=true;
        btnSearchLyrics.setEnabled(false); btnSearchLyrics.setText("Buscando letra…");
        if(rawLyrics==null||rawLyrics.trim().isEmpty())
            txtLyricsSource.setText("Buscando letra na internet…");
        final String id=currentId, title=currentTitle, hint=currentArtistHint;
        final long durSec=controller!=null&&controller.getDuration()>0?controller.getDuration()/1000:0;
        executor.execute(()->{
            List<LyricsSearch.Candidate> found=null; String error=null;
            try{
                LyricsSearch.Query q=LyricsSearch.buildQuery(title,hint,id);
                found=LyricsSearch.search(q,durSec);
            }catch(Exception e){ error=e.getMessage(); }
            final List<LyricsSearch.Candidate> result=found; final String err=error;
            runOnUiThread(()->{
                searchingLyrics=false; btnSearchLyrics.setEnabled(true);
                if(!Objects.equals(id,currentId)) return;
                btnSearchLyrics.setText(rawLyrics!=null&&!rawLyrics.trim().isEmpty()
                    ?"🔍  Buscar outra letra":"🔍  Buscar letra");
                if(result==null||result.isEmpty()){
                    if(!auto){
                        txtLyricsSource.setText(err!=null
                            ?"Não consegui buscar agora. Confira a internet e toque em Buscar letra de novo."
                            :"Não achei letra para esta música. Você pode colar em Editar / colar.");
                        Toast.makeText(this,"Letra não encontrada",Toast.LENGTH_SHORT).show();
                    }else if(rawLyrics==null||rawLyrics.trim().isEmpty()){
                        txtLyricsSource.setText("Sem letra ainda. Toque em Buscar letra para tentar de novo, ou em Editar / colar.");
                    }
                    return;
                }
                LyricsSearch.Candidate best=result.get(0);
                boolean clear=result.size()==1||best.score>=85
                    ||(result.size()>1&&best.score-result.get(1).score>=25);
                if(auto&&!clear){
                    txtLyricsSource.setText("Achei opções de letra. Toque em Buscar letra para escolher.");
                    return;
                }
                if(result.size()>1&&!clear) showLyricsCandidates(result,id,title);
                else applyLyricsCandidate(best,id,title);
            });
        });
    }
    private void showLyricsCandidates(List<LyricsSearch.Candidate> list,String id,String title){
        String[] labels=new String[list.size()];
        for(int i=0;i<list.size();i++) labels[i]=list.get(i).label();
        new AlertDialog.Builder(this)
            .setTitle("Qual é a letra certa?")
            .setItems(labels,(d,w)->applyLyricsCandidate(list.get(w),id,title))
            .setNegativeButton("Cancelar",null).show();
    }
    private void applyLyricsCandidate(LyricsSearch.Candidate c,String id,String title){
        String text=c.lyrics();
        if(text==null||text.trim().isEmpty()) return;
        LyricsStore.save(this,id,title,text);
        lyricsEditBox.setVisibility(View.GONE); lyricsScroll.setVisibility(View.VISIBLE);
        setLyrics(text,c.hasSync()
            ?"Letra sincronizada (karaokê) salva neste aparelho • toque numa linha para pular"
            :"Letra salva neste aparelho");
        Toast.makeText(this,c.hasSync()?"Letra sincronizada salva ✓":"Letra salva ✓",Toast.LENGTH_SHORT).show();
        if(controller!=null) syncLyrics(controller.getCurrentPosition());
    }
    private void syncLyrics(long pos){
        if(!lyricsOpen||!LyricsStore.hasSync(lines)) return;
        int idx=-1;
        for(int i=0;i<lines.size();i++) if(lines.get(i).timeMs>=0&&lines.get(i).timeMs<=pos) idx=i;
        if(idx!=activeLine){
            activeLine=idx; renderLyrics(idx);
            if(idx>=0){ final int target=idx; txtLyrics.post(()->{
                Layout layout=txtLyrics.getLayout(); if(layout==null) return;
                int offset=0, count=0;
                CharSequence text=txtLyrics.getText();
                for(int i=0;i<text.length()&&count<target;i++) if(text.charAt(i)=='\n'){count++;offset=i+1;}
                int line=layout.getLineForOffset(Math.min(offset,text.length()));
                int y=layout.getLineTop(line)-lyricsScroll.getHeight()/3;
                lyricsScroll.smoothScrollTo(0,Math.max(0,y));
            }); }
        }
    }
    private void toggleLyrics(){
        lyricsOpen=!lyricsOpen;
        if(lyricsOpen){ Anim.slideUpIn(lyricsPanel); if(rawLyrics==null) loadLyrics(); else maybeAutoSearchLyrics(); }
        else Anim.slideDownOut(lyricsPanel);
    }
    private void updatePlayUi(boolean playing){
        imgPlay.setImageResource(playing?R.drawable.ic_pause:R.drawable.ic_play);
        if(playing){
            if(spinAnim==null){
                spinAnim=ObjectAnimator.ofFloat(albumArt,"rotation",0f,360f);
                spinAnim.setDuration(14000); spinAnim.setRepeatCount(ObjectAnimator.INFINITE);
                spinAnim.setInterpolator(new LinearInterpolator());
            }
            if(!hasCoverPhoto&&!spinAnim.isRunning()) spinAnim.start();
            if(glowAnim==null){
                glowAnim=ObjectAnimator.ofFloat(glow,"alpha",0.35f,0.85f);
                glowAnim.setDuration(1600); glowAnim.setRepeatCount(ObjectAnimator.INFINITE);
                glowAnim.setRepeatMode(ObjectAnimator.REVERSE);
            }
            if(!glowAnim.isRunning()) glowAnim.start();
            albumArt.animate().scaleX(1.03f).scaleY(1.03f).setDuration(500).start();
        }else{
            if(spinAnim!=null) spinAnim.pause();
            if(glowAnim!=null) glowAnim.pause();
            albumArt.animate().scaleX(0.97f).scaleY(0.97f).setDuration(400).start();
        }
    }
    private void updateSeek(){
        if(controller==null||seeking) return;
        long dur=controller.getDuration(), pos=controller.getCurrentPosition();
        if(dur>0){seekBar.setMax((int)dur);seekBar.setProgress((int)Math.min(pos,dur));txtDuration.setText(fmt(dur));}
        txtCurrent.setText(fmt(Math.max(0,pos)));
        syncLyrics(pos);
    }
    private String fmt(long ms){ long s=ms/1000; return String.format(Locale.US,"%d:%02d",s/60,s%60); }
    @Override protected void onDestroy(){
        handler.removeCallbacks(ticker); executor.shutdownNow();
        if(spinAnim!=null) spinAnim.cancel(); if(glowAnim!=null) glowAnim.cancel();
        if(future!=null) androidx.media3.session.MediaController.releaseFuture(future);
        super.onDestroy();
    }
}
