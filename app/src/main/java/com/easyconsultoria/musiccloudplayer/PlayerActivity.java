package com.easyconsultoria.musiccloudplayer;
import android.Manifest;
import android.animation.ObjectAnimator;
import android.content.*;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import androidx.media3.common.*;
import androidx.media3.session.*;
import androidx.recyclerview.widget.*;
import com.google.common.util.concurrent.*;
import java.io.*;
import java.net.*;
import org.json.*;
import java.util.*;
import java.util.concurrent.*;
public class PlayerActivity extends AppCompatActivity {
    private androidx.media3.session.MediaController controller;
    private ListenableFuture<androidx.media3.session.MediaController> controllerFuture;
    private TrackAdapter adapter;
    private final List<Track> tracks=new ArrayList<>();
    private final List<Track> audioTracks=new ArrayList<>();
    private final Deque<String[]> folderStack=new ArrayDeque<>();
    private String mode="LOCAL", token=null;
    private TextView txtStatus,txtEmpty;
    private ProgressBar progress; private Button btnRetry;
    private boolean playlistReady=false, reauthTried=false;
    private final ExecutorService executor=Executors.newSingleThreadExecutor();
    private final ExecutorService downloadExecutor=Executors.newFixedThreadPool(2);

    @Override protected void onCreate(Bundle s){
        super.onCreate(s); Anim.applySetting(this); setContentView(R.layout.activity_player);
        String m=getIntent().getStringExtra("MODE"); if(m!=null) mode=m;
        token=getIntent().getStringExtra("TOKEN");
        if(token==null) token=getSharedPreferences("cloud_prefs",MODE_PRIVATE).getString("drive_token",null);
        txtStatus=findViewById(R.id.txtStatus); txtEmpty=findViewById(R.id.txtEmpty);
        progress=findViewById(R.id.progress); btnRetry=findViewById(R.id.btnRetry);
        MiniPlayer.attach(this); Ui.bottomNav(this,"Sua Biblioteca");
        ((TextView)findViewById(R.id.txtLibraryTitle)).setText("DRIVE".equals(mode)?"Músicas e pastas":("FAVORITES".equals(mode)?"♥ Favoritos":("PLAYLIST".equals(mode)?playlistName():"Baixadas / Offline")));
        findViewById(R.id.btnBack).setOnClickListener(v->goBack());
        getOnBackPressedDispatcher().addCallback(this,new androidx.activity.OnBackPressedCallback(true){
            @Override public void handleOnBackPressed(){goBack();}
        });
        if("DRIVE".equals(mode)&&folderStack.isEmpty()){
            String fid=getIntent().getStringExtra("FOLDER_ID");
            String fname=getIntent().getStringExtra("FOLDER_NAME");
            if(fid!=null&&fname!=null){
                folderStack.push(new String[]{"root","Músicas"});
                folderStack.push(new String[]{fid,fname});
            }else folderStack.push(new String[]{"root","Músicas"});
        }
        RecyclerView rv=findViewById(R.id.recyclerTracks);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter=new TrackAdapter(new TrackAdapter.Listener(){
            public void onClick(Track t){onTrackClicked(t);}
            public void onDownload(Track t){onDownloadClicked(t);}
            public void onFavorite(Track t){toggleFavorite(t);}
            public void onGenre(Track t){GenreStore.showPicker(PlayerActivity.this,t,()->adapter.notifyDataSetChanged());}
        });
        adapter.showDownload="DRIVE".equals(mode)||"FAVORITES".equals(mode);
        adapter.setFavoriteIds(favoriteIds());
        rv.setAdapter(adapter);
        ((EditText)findViewById(R.id.editSearch)).addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence c,int a,int b,int d){}
            public void onTextChanged(CharSequence c,int a,int b,int d){adapter.setFilter(c.toString());}
            public void afterTextChanged(Editable e){}
        });
        btnRetry.setOnClickListener(v->loadTracks());
        if(Build.VERSION.SDK_INT>=33&&ContextCompat.checkSelfPermission(this,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
            ActivityCompat.requestPermissions(this,new String[]{Manifest.permission.POST_NOTIFICATIONS},101);
        connectController();
        loadTracks();
    }
    private void connectController(){
        SessionToken st=new SessionToken(this,new ComponentName(this,MusicService.class));
        controllerFuture=new androidx.media3.session.MediaController.Builder(this,st).buildAsync();
        controllerFuture.addListener(()->{
            try{
                controller=controllerFuture.get();
                controller.addListener(new Player.Listener(){
                    @Override public void onMediaItemTransition(MediaItem item,int reason){updateNowPlaying();}
                    @Override public void onPlayerError(PlaybackException e){
                        // MusicService pula para a próxima faixa válida; aqui só avisa.
                        Toast.makeText(PlayerActivity.this,"Esta faixa não tocou, pulando para a próxima…",Toast.LENGTH_SHORT).show();
                    }
                });
                // Navegar/voltar é só navegação: nunca recarregar a fila aqui,
                // senão a música que está tocando pausa e sai da playlist.
                updateNowPlaying();
            }catch(Exception e){
                Toast.makeText(this,"Erro ao iniciar o player",Toast.LENGTH_LONG).show();
            }
        },MoreExecutors.directExecutor());
    }
    private void loadTracks(){
        progress.setVisibility(View.VISIBLE); txtEmpty.setVisibility(View.GONE); btnRetry.setVisibility(View.GONE);
        txtStatus.setText("DRIVE".equals(mode)?"Buscando suas músicas…":("FAVORITES".equals(mode)?"Carregando favoritos…":("PLAYLIST".equals(mode)?"Carregando playlist…":"Procurando músicas baixadas…")));
        executor.execute(()->{
            try{
                List<Track> result="DRIVE".equals(mode)?loadDrive():("FAVORITES".equals(mode)?loadFavorites():("PLAYLIST".equals(mode)?loadPlaylist():loadLocal()));
                runOnUiThread(()->onTracksLoaded(result));
            }catch(DriveApi.DriveException e){
                runOnUiThread(()->onLoadError(e.code));
            }catch(Exception e){
                runOnUiThread(()->onLoadError(-1));
            }
        });
    }
    private List<Track> loadDrive() throws Exception {
        if(token==null||token.isEmpty()) throw new DriveApi.DriveException(401,"sem token");
        String folderId=folderStack.isEmpty()?"root":folderStack.peek()[0];
        return DriveApi.listFolder(token,folderId);
    }
    private void goBack(){
        if("DRIVE".equals(mode)&&folderStack.size()>1){
            folderStack.pop(); playlistReady=false; loadTracks();
        }else finish();
    }
    private String breadcrumb(){
        List<String> names=new ArrayList<>();
        Iterator<String[]> it=folderStack.descendingIterator();
        while(it.hasNext()) names.add(it.next()[1]);
        return String.join(" / ",names);
    }
    private String playlistName(){
        PlaylistStore.Playlist p=PlaylistStore.get(this,getIntent().getStringExtra("PLAYLIST_ID"));
        return p==null?"Playlist":p.name;
    }
    private List<Track> loadPlaylist(){
        PlaylistStore.Playlist p=PlaylistStore.get(this,getIntent().getStringExtra("PLAYLIST_ID"));
        return p==null?new ArrayList<>():new ArrayList<>(p.tracks);
    }
    private List<Track> loadLocal(){
        List<Track> out=new ArrayList<>();
        File dir=new File(getExternalFilesDir(null),"music_cache");
        File[] files=dir.listFiles((d,name)->{
            String n=name.toLowerCase(Locale.ROOT);
            return Track.hasAudioExtension(n);
        });
        if(files!=null){
            Arrays.sort(files,Comparator.comparing(File::getName,String.CASE_INSENSITIVE_ORDER));
            for(File f:files) out.add(new Track(f.getAbsolutePath(),f.getName(),"Offline • "+DriveApi.formatSize(f.length()),Uri.fromFile(f).toString()));
        }
        String fp=getIntent().getStringExtra("FILE_PATH");
        if(fp!=null){File f=new File(fp); if(f.exists()) out.add(0,new Track(fp,f.getName(),"Offline",Uri.fromFile(f).toString()));}
        return out;
    }
    private void onTracksLoaded(List<Track> result){
        reauthTried=false;
        progress.setVisibility(View.GONE);
        List<Track> visible=new ArrayList<>();
        for(Track t:result) if(t.folder||t.isPlayableAudio()) visible.add(t);
        // letra .txt/.lrc da pasta: guarda para abrir junto da música
        for(Track t:result) if(t.lyrics) cacheLyricsFile(t);
        handleFolderCover(result);
        result=visible;
        tracks.clear(); tracks.addAll(result); adapter.setTracks(result);
        audioTracks.clear(); for(Track t:result) if(t.isPlayableAudio()) audioTracks.add(t);
        if("DRIVE".equals(mode)||"FAVORITES".equals(mode)) for(Track t:audioTracks)
            if(cacheFileFor(t).exists()&&cacheFileFor(t).length()>0) adapter.setDownloadState(t.id,2,100);
        classifyGenres(result);
        playlistReady=queueMatches();
        if("DRIVE".equals(mode)&&!folderStack.isEmpty())
            ((TextView)findViewById(R.id.txtLibraryTitle)).setText(folderStack.peek()[1]);
        if(result.isEmpty()){
            txtStatus.setText("Nenhuma música encontrada");
            txtEmpty.setVisibility(View.VISIBLE);
            if("FAVORITES".equals(mode)) txtEmpty.setText("Nenhum favorito ainda.\nToque no coração ♡ de uma música ou pasta do Drive para ela aparecer aqui.");
            else if("DRIVE".equals(mode)) txtEmpty.setText("Esta pasta está vazia.\nNão há subpastas nem áudios aqui. Volte para escolher outra pasta.");
            else {
                File dir=new File(getExternalFilesDir(null),"music_cache");
                txtEmpty.setText("Nenhuma música no cache ainda.\nColoque arquivos de áudio em:\n"+dir.getAbsolutePath());
            }
            btnRetry.setText("Tentar de novo"); btnRetry.setVisibility(View.VISIBLE);
            return;
        }
        long folders=result.stream().filter(t->t.folder).count();
        if("FAVORITES".equals(mode))
            txtStatus.setText(folders+" pasta(s) e "+audioTracks.size()+" música(s) favoritadas");
        else if("DRIVE".equals(mode))
            txtStatus.setText(breadcrumb()+" • "+folders+" pasta(s), "+audioTracks.size()+" música(s)");
        else txtStatus.setText(result.size()+(result.size()==1?" música":" músicas")+" • toque para tocar");
        // Não montar fila ao abrir/voltar de pasta: a fila só muda quando o
        // usuário toca numa música. Montar aqui pausava o que estava tocando.
        updateNowPlaying();
    }
    /** A fila atual do player é exatamente esta lista de músicas? */
    private boolean queueMatches(){
        if(controller==null||audioTracks.isEmpty()) return false;
        if(controller.getMediaItemCount()!=audioTracks.size()) return false;
        for(int i=0;i<audioTracks.size();i++){
            MediaItem item=controller.getMediaItemAt(i);
            if(item==null||!audioTracks.get(i).id.equals(item.mediaId)) return false;
        }
        return true;
    }
    private void classifyGenres(List<Track> result){
        final List<Track> items=new ArrayList<>(result);
        final String fid="DRIVE".equals(mode)&&!folderStack.isEmpty()?folderStack.peek()[0]:null;
        final String fname="DRIVE".equals(mode)&&!folderStack.isEmpty()?folderStack.peek()[1]:null;
        executor.execute(()->{
            String folderGenre=null;
            if(fid!=null&&!"root".equals(fid))
                folderGenre=GenreStore.classifyFolder(this,fid,fname,items,cacheDir());
            else{
                for(Track t:items){
                    if(t.folder){ String g=GenreStore.genre(this,t); if(g!=null){t.genre=g;GenreStore.register(this,t,g);} }
                    else if("LOCAL".equals(mode)){
                        File f=new File(t.id);
                        GenreStore.classifyDownloaded(this,t,f.exists()?f:new File(cacheDir(),GenreStore.safeName(t.name)));
                    }else{
                        String g=GenreStore.genre(this,t);
                        if(g!=null){t.genre=g;GenreStore.register(this,t,g);}
                    }
                }
            }
            final String fg=folderGenre;
            runOnUiThread(()->{
                adapter.notifyDataSetChanged();
                if(fg!=null&&"DRIVE".equals(mode))
                    txtStatus.setText(breadcrumb()+" \u2022 \u266a "+fg+" \u2022 "+audioTracks.size()+" m\u00fasica(s)");
            });
        });
    }
    private void cacheLyricsFile(Track t){
        String base=LyricsStore.baseName(t.name);
        executor.execute(()->{
            try{
                String text=DriveApi.downloadText(token,t.id);
                if(text!=null&&!text.trim().isEmpty())
                    LyricsStore.save(this,null,base,text);
            }catch(Exception ignored){}
        });
    }
    private Track currentCoverTrack=null;
    private void handleFolderCover(List<Track> result){
        currentCoverTrack=null;
        adapter.setFolderCover(null);
        Track best=null;
        for(Track t:result) if(t.cover&&(best==null||DriveApi.coverScore(t.name)>DriveApi.coverScore(best.name))) best=t;
        if(best!=null&&"DRIVE".equals(mode)){
            currentCoverTrack=best;
            final Track cover=best;
            final String folderKey=folderStack.isEmpty()?"root":folderStack.peek()[0];
            final List<Track> audios=new ArrayList<>();
            for(Track t:result) if(t.isPlayableAudio()) audios.add(t);
            executor.execute(()->{
                try{
                    java.io.File f=CoverStore.downloadCover(this,token,cover,folderKey);
                    for(Track t:audios) CoverStore.mapTrack(this,t.id,t.name,f);
                    android.graphics.Bitmap bmp=CoverStore.decode(f,400);
                    runOnUiThread(()->adapter.setFolderCover(bmp));
                }catch(Exception ignored){}
            });
            return;
        }
        // offline/favoritos: capa mapeada, imagem ao lado ou ID3 embutido, por faixa
        final List<Track> audios=new ArrayList<>();
        for(Track t:result) if(t.isPlayableAudio()) audios.add(t);
        if(!audios.isEmpty()) executor.execute(()->{
            for(Track t:audios){
                android.graphics.Bitmap bmp=CoverStore.loadForTrack(this,t.id,t.name,300);
                if(bmp!=null){ final String id=t.id; runOnUiThread(()->adapter.setTrackCover(id,bmp)); }
            }
        });
    }
    private void onLoadError(int code){
        if((code==401||code==403)&&"DRIVE".equals(mode)&&!reauthTried){
            reauthTried=true;
            txtStatus.setText("Renovando acesso ao Drive…");
            DriveAuth.silent(this,t->{ token=t; DriveAuth.save(this,t); loadTracks(); },
                ()->runOnUiThread(()->showLoadError(code)));
            return;
        }
        showLoadError(code);
    }
    private void showLoadError(int code){
        progress.setVisibility(View.GONE);
        txtStatus.setText("Algo deu errado");
        txtEmpty.setVisibility(View.VISIBLE);
        if(code==401||code==403){
            txtEmpty.setText("O acesso ao Drive expirou ou foi negado.\nToque para reconectar com sua conta Google.");
            btnRetry.setText("Reconectar Google Drive");
            btnRetry.setOnClickListener(v->{
                Intent i=new Intent(this,CloudLoginActivity.class); i.putExtra("CLOUD","GOOGLE");
                startActivity(i); finish();
            });
        }else{
            txtEmpty.setText("Não consegui carregar suas músicas. Confira a internet e tente de novo.");
            btnRetry.setText("Tentar de novo"); btnRetry.setOnClickListener(v->loadTracks());
        }
        btnRetry.setVisibility(View.VISIBLE);
    }
    private void setPlaylist(boolean autoplay){
        if(controller==null||audioTracks.isEmpty())return;
        List<MediaItem> items=new ArrayList<>();
        for(Track t:audioTracks){
            String playUri=t.uri;
            if(!"LOCAL".equals(mode)&&ProfileStore.preferDownloaded(this)){
                java.io.File cached=cacheFileFor(t);
                if(cached.exists()&&cached.length()>0) playUri=Uri.fromFile(cached).toString();
            }
            android.os.Bundle extras=new android.os.Bundle(); extras.putBoolean("is_audio",true);
            MediaMetadata.Builder meta=new MediaMetadata.Builder().setTitle(t.displayName()).setArtist(t.subtitle).setExtras(extras);
            if("DRIVE".equals(mode)&&folderStack.size()>1) meta.setAlbumTitle(folderStack.peek()[1]);
            String g=GenreStore.genre(this,t); if(g!=null){t.genre=g;meta.setGenre(g);}
            java.io.File coverFile=CoverStore.mappedFile(this,t.id,t.name);
            if(coverFile!=null) meta.setArtworkUri(Uri.fromFile(coverFile));
            items.add(new MediaItem.Builder().setUri(playUri).setMediaId(t.id)
                .setMediaMetadata(meta.build()).build());
        }
        controller.setMediaItems(items); controller.prepare();
        if(autoplay) controller.play();
        playlistReady=true; updateNowPlaying();
    }
    private void onTrackClicked(Track t){
        if(t.folder&&"FAVORITES".equals(mode)){
            if(token==null||token.isEmpty()){
                Toast.makeText(this,"Conecte o Google Drive para abrir esta pasta",Toast.LENGTH_LONG).show();
                Intent ci=new Intent(this,CloudLoginActivity.class); ci.putExtra("CLOUD","GOOGLE"); startActivity(ci);
                return;
            }
            Intent i=new Intent(this,PlayerActivity.class);
            i.putExtra("MODE","DRIVE"); i.putExtra("TOKEN",token);
            i.putExtra("FOLDER_ID",t.id); i.putExtra("FOLDER_NAME",t.name);
            startActivity(i); overridePendingTransition(R.anim.slide_in_right,R.anim.slide_out_left);
            return;
        }
        if(t.folder){
            folderStack.push(new String[]{t.id,t.name});
            ((EditText)findViewById(R.id.editSearch)).setText("");
            loadTracks(); return;
        }
        if(!t.isPlayableAudio()) return;
        int idx=audioTracks.indexOf(t); if(idx<0)return;
        if(controller==null){Toast.makeText(this,"Player iniciando…",Toast.LENGTH_SHORT).show();return;}
        // Só troca a fila se ela ainda não for esta lista; voltar para a pasta
        // e tocar de novo não pode derrubar a reprodução em andamento.
        if(!queueMatches()) setPlaylist(false);
        playlistReady=true;
        controller.seekTo(idx,0); controller.play(); RecentStore.record(this,t,mode);
    }
    private JSONArray favoritesJson(){
        String raw=getSharedPreferences("favorites",MODE_PRIVATE).getString("items","[]");
        try{return new JSONArray(raw);}catch(Exception e){return new JSONArray();}
    }
    private Set<String> favoriteIds(){
        Set<String> ids=new HashSet<>(); JSONArray arr=favoritesJson();
        for(int i=0;i<arr.length();i++){JSONObject o=arr.optJSONObject(i); if(o!=null) ids.add(o.optString("id"));}
        return ids;
    }
    private List<Track> loadFavorites(){
        List<Track> out=new ArrayList<>(); JSONArray arr=favoritesJson();
        for(int i=0;i<arr.length();i++){
            JSONObject o=arr.optJSONObject(i); if(o==null) continue;
            Track t=new Track(o.optString("id"),o.optString("name"),o.optString("subtitle"),o.optString("uri"));
            t.folder=o.optBoolean("folder");
            if(t.folder||t.isPlayableAudio()) out.add(t);
        }
        out.sort((a,b)->a.folder==b.folder?a.name.compareToIgnoreCase(b.name):(a.folder?-1:1));
        return out;
    }
    private void toggleFavorite(Track t){
        JSONArray arr=favoritesJson(); JSONArray next=new JSONArray(); boolean found=false;
        for(int i=0;i<arr.length();i++){
            JSONObject o=arr.optJSONObject(i); if(o==null) continue;
            if(t.id.equals(o.optString("id"))) found=true; else next.put(o);
        }
        if(!found){
            try{
                JSONObject o=new JSONObject();
                o.put("id",t.id); o.put("name",t.name); o.put("subtitle",t.subtitle);
                o.put("uri",t.uri); o.put("folder",t.folder); next.put(o);
            }catch(Exception ignored){}
        }
        getSharedPreferences("favorites",MODE_PRIVATE).edit().putString("items",next.toString()).apply();
        adapter.setFavoriteIds(favoriteIds());
        Toast.makeText(this,found?"Removido dos favoritos":"♥ Favoritado: "+t.displayName(),Toast.LENGTH_SHORT).show();
        if("FAVORITES".equals(mode)&&found) loadTracks();
    }
    private File cacheDir(){ File d=new File(getExternalFilesDir(null),"music_cache"); if(!d.exists()) d.mkdirs(); return d; }
    private File cacheFileFor(Track t){
        String name=t.name==null?"musica.mp3":t.name.replaceAll("[\\\\/:*?\"<>|]","_");
        return new File(cacheDir(),name);
    }
    private void onDownloadClicked(Track t){
        if(ProfileStore.wifiOnlyDownloads(this)){
            android.net.ConnectivityManager cm=(android.net.ConnectivityManager)getSystemService(CONNECTIVITY_SERVICE);
            android.net.NetworkInfo ni=cm!=null?cm.getActiveNetworkInfo():null;
            boolean wifi=ni!=null&&ni.isConnected()&&ni.getType()==android.net.ConnectivityManager.TYPE_WIFI;
            if(!wifi){ Toast.makeText(this,"Downloads só no Wi-Fi está ligado nos Ajustes. Conecte no Wi-Fi para baixar.",Toast.LENGTH_LONG).show(); return; }
        }
        if(t.folder){
            new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Baixar pasta inteira?")
                .setMessage("Vou baixar todas as músicas de \""+t.name+"\" e das subpastas para ouvir offline.")
                .setPositiveButton("Baixar",(d,w)->downloadFolder(t))
                .setNegativeButton("Cancelar",null).show();
            return;
        }
        File dest=cacheFileFor(t);
        if(dest.exists()&&dest.length()>0){
            Toast.makeText(this,"Já está baixada: "+t.displayName(),Toast.LENGTH_SHORT).show(); return;
        }
        adapter.setDownloadState(t.id,1,0);
        Toast.makeText(this,"Baixando "+t.displayName()+"…",Toast.LENGTH_SHORT).show();
        downloadExecutor.execute(()->{
            try{
                if(currentCoverTrack!=null){
                    try{
                        String folderKey=folderStack.isEmpty()?"root":folderStack.peek()[0];
                        java.io.File cf=CoverStore.downloadCover(this,token,currentCoverTrack,folderKey);
                        CoverStore.mapTrack(this,t.id,t.name,cf);
                    }catch(Exception ignored){}
                }
                downloadTrack(t);
                GenreStore.classifyDownloaded(this,t,dest);
                runOnUiThread(()->{adapter.setDownloadState(t.id,2,100);adapter.notifyDataSetChanged();
                    Toast.makeText(this,"Baixada ✓ "+t.displayName(),Toast.LENGTH_SHORT).show();});
            }catch(Exception e){
                runOnUiThread(()->{adapter.setDownloadState(t.id,0,0);
                    Toast.makeText(this,"Falha no download. Token pode ter expirado.",Toast.LENGTH_LONG).show();});
            }
        });
    }
    private void downloadTrack(Track t) throws Exception {
        File dest=cacheFileFor(t);
        if(dest.exists()&&dest.length()>0) return;
        File part=new File(dest.getAbsolutePath()+".part");
        HttpURLConnection c=(HttpURLConnection)new URL(t.uri).openConnection();
        c.setConnectTimeout(20000); c.setReadTimeout(60000);
        c.setRequestProperty("Authorization","Bearer "+token);
        c.setInstanceFollowRedirects(true);
        int code=c.getResponseCode();
        if(code<200||code>=300) throw new DriveApi.DriveException(code,"download");
        long total=c.getContentLengthLong(), done=0; int lastPct=-1;
        try(InputStream in=c.getInputStream(); OutputStream out=new FileOutputStream(part)){
            byte[] buf=new byte[65536]; int n;
            while((n=in.read(buf))!=-1){
                out.write(buf,0,n); done+=n;
                if(total>0){
                    int pct=(int)(done*100/total);
                    if(pct!=lastPct&&(pct%5==0||pct==100)){
                        lastPct=pct; final int p=pct;
                        runOnUiThread(()->adapter.setDownloadState(t.id,1,p));
                    }
                }
            }
        }
        if(!part.renameTo(dest)){ part.delete(); throw new IOException("rename"); }
    }
    private void downloadFolder(Track folder){
        adapter.setDownloadState(folder.id,1,0);
        Toast.makeText(this,"Baixando pasta "+folder.name+"…",Toast.LENGTH_LONG).show();
        downloadExecutor.execute(()->{
            try{
                { String g=GenreStore.genre(this,folder); if(g!=null){folder.genre=g;GenreStore.register(this,folder,g);} }
                List<Track> all=new ArrayList<>();
                List<Object[]> covers=new ArrayList<>();
                collectAudios(folder.id,all,covers);
                for(Object[] entry:covers){
                    try{
                        Track cover=(Track)entry[0]; String fid=(String)entry[1];
                        @SuppressWarnings("unchecked") List<Track> folderAudios=(List<Track>)entry[2];
                        java.io.File cf=CoverStore.downloadCover(this,token,cover,fid);
                        for(Track t:folderAudios) CoverStore.mapTrack(this,t.id,t.name,cf);
                    }catch(Exception ignored){}
                }
                int ok=0;
                for(int i=0;i<all.size();i++){
                    Track t=all.get(i);
                    final int pct=all.isEmpty()?100:(i*100/all.size());
                    runOnUiThread(()->{adapter.setDownloadState(folder.id,1,pct);
                        txtStatus.setText("Baixando pasta… "+pct+"% ("+all.size()+" músicas)");});
                    try{ downloadTrack(t); GenreStore.classifyDownloaded(this,t,cacheFileFor(t)); ok++;
                        runOnUiThread(()->adapter.setDownloadState(t.id,2,100));
                    }catch(Exception ignored){}
                }
                final int doneCount=ok;
                runOnUiThread(()->{adapter.setDownloadState(folder.id,2,100);
                    txtStatus.setText(breadcrumb());
                    Toast.makeText(this,"Pasta baixada ✓ "+doneCount+" de "+all.size()+" músicas offline",Toast.LENGTH_LONG).show();});
            }catch(Exception e){
                runOnUiThread(()->{adapter.setDownloadState(folder.id,0,0);
                    Toast.makeText(this,"Falha ao baixar a pasta. Token pode ter expirado.",Toast.LENGTH_LONG).show();});
            }
        });
    }
    private void collectAudios(String folderId,List<Track> out,List<Object[]> covers) throws Exception {
        Track bestCover=null;
        List<Track> folderAudios=new ArrayList<>();
        for(Track t:DriveApi.listFolder(token,folderId)){
            if(t.cover){
                if(bestCover==null||DriveApi.coverScore(t.name)>DriveApi.coverScore(bestCover.name)) bestCover=t;
            }
            else if(t.folder) collectAudios(t.id,out,covers);
            else if(t.lyrics){
                try{
                    String text=DriveApi.downloadText(token,t.id);
                    if(text!=null&&!text.trim().isEmpty())
                        LyricsStore.save(this,null,LyricsStore.baseName(t.name),text);
                }catch(Exception ignored){}
            }
            else if(t.isPlayableAudio()) { out.add(t); folderAudios.add(t); }
        }
        if(bestCover!=null) covers.add(new Object[]{bestCover,folderId,folderAudios});
    }
    private void updateNowPlaying(){
        if(controller==null) return;
        MediaItem item=controller.getCurrentMediaItem();
        if(item!=null) adapter.setPlayingId(item.mediaId);
    }
    @Override protected void onDestroy(){
        executor.shutdownNow(); downloadExecutor.shutdownNow();
        if(controllerFuture!=null) androidx.media3.session.MediaController.releaseFuture(controllerFuture);
        super.onDestroy();
    }
}
