package com.easyconsultoria.musiccloudplayer;
import android.content.*;
import android.net.Uri;
import android.os.Bundle;
import android.text.*;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.*;
import androidx.media3.session.*;
import androidx.recyclerview.widget.*;
import com.google.common.util.concurrent.*;
import org.json.*;
import java.io.File;
import java.util.*;
import java.util.concurrent.*;
/** Navegação por gênero: agrupa pastas e músicas classificadas (automático ou manual). */
public class GenreActivity extends AppCompatActivity {
    private TrackAdapter adapter;
    private TextView txtStatus,txtEmpty,txtTitle;
    private ProgressBar progress;
    private String token, currentGenre=null;
    private final List<Track> allItems=new ArrayList<>(), shownSongs=new ArrayList<>();
    private androidx.media3.session.MediaController controller;
    private ListenableFuture<androidx.media3.session.MediaController> controllerFuture;
    private final ExecutorService executor=Executors.newSingleThreadExecutor();

    @Override protected void onCreate(Bundle s){
        super.onCreate(s); Anim.applySetting(this); setContentView(R.layout.activity_player);
        MiniPlayer.attach(this); Ui.bottomNav(this,"Buscar");
        token=DriveAuth.token(this);
        txtStatus=findViewById(R.id.txtStatus); txtEmpty=findViewById(R.id.txtEmpty);
        txtTitle=findViewById(R.id.txtLibraryTitle); progress=findViewById(R.id.progress);
        txtTitle.setText("♪ Gêneros");
        findViewById(R.id.btnRetry).setVisibility(View.GONE);
        findViewById(R.id.btnBack).setOnClickListener(v->goBack());
        getOnBackPressedDispatcher().addCallback(this,new androidx.activity.OnBackPressedCallback(true){
            @Override public void handleOnBackPressed(){goBack();}
        });
        RecyclerView rv=findViewById(R.id.recyclerTracks);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter=new TrackAdapter(new TrackAdapter.Listener(){
            public void onClick(Track t){onClicked(t);}
            public void onDownload(Track t){Toast.makeText(GenreActivity.this,"Abra a pasta no Drive para baixar",Toast.LENGTH_SHORT).show();}
            public void onFavorite(Track t){toggleFavorite(t);}
            public void onGenre(Track t){
                if(t.id!=null&&t.id.startsWith("genre:")) return;
                GenreStore.showPicker(GenreActivity.this,t,()->load());
            }
        });
        adapter.showDownload=false;
        adapter.setFavoriteIds(favoriteIds());
        rv.setAdapter(adapter);
        ((EditText)findViewById(R.id.editSearch)).setHint("Buscar gênero, pasta ou música");
        ((EditText)findViewById(R.id.editSearch)).addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence c,int a,int b,int d){}
            public void onTextChanged(CharSequence c,int a,int b,int d){adapter.setFilter(c.toString());}
            public void afterTextChanged(Editable e){}
        });
        connectController();
        String initialGenre=getIntent().getStringExtra("GENRE");
        if(initialGenre!=null&&!initialGenre.isEmpty())currentGenre=initialGenre;
        load();
    }
    private void goBack(){
        if(currentGenre!=null){currentGenre=null;showGenres();}
        else finish();
    }
    private void connectController(){
        SessionToken st=new SessionToken(this,new ComponentName(this,MusicService.class));
        controllerFuture=new androidx.media3.session.MediaController.Builder(this,st).buildAsync();
        controllerFuture.addListener(()->{try{controller=controllerFuture.get();}catch(Exception ignored){}},
            MoreExecutors.directExecutor());
    }
    private void load(){
        progress.setVisibility(View.VISIBLE); txtEmpty.setVisibility(View.GONE);
        txtStatus.setText("Classificando suas pastas e músicas…");
        executor.execute(()->{
            Map<String,Track> byId=new LinkedHashMap<>();
            for(Track t:GenreStore.registry(this)) byId.put(t.id,t);
            // favoritos ainda não classificados: classifica pelo nome
            for(Track t:loadFavorites()){
                if(!byId.containsKey(t.id)){
                    String g=GenreStore.genre(this,t);
                    if(g!=null){t.genre=g;GenreStore.register(this,t,g);byId.put(t.id,t);}
                }
            }
            // baixadas: ID3 + nome
            File dir=new File(getExternalFilesDir(null),"music_cache");
            File[] files=dir.listFiles((d,name)->{
                String n=name.toLowerCase(Locale.ROOT);
                return Track.hasAudioExtension(n);
            });
            if(files!=null) for(File f:files){
                Track t=new Track(f.getAbsolutePath(),f.getName(),"Offline • "+DriveApi.formatSize(f.length()),Uri.fromFile(f).toString());
                // se já existe a mesma música do Drive registrada, mantém aquela
                boolean dup=false;
                for(Track e:byId.values()) if(!e.folder&&GenreStore.safeName(e.name).equals(f.getName())){dup=true;break;}
                if(dup) continue;
                String g=GenreStore.classifyDownloaded(this,t,f);
                if(g!=null) byId.put(t.id,t);
            }
            List<Track> items=new ArrayList<>(byId.values());
            runOnUiThread(()->{
                progress.setVisibility(View.GONE);
                allItems.clear(); allItems.addAll(items);
                if(currentGenre!=null) showGenreItems(currentGenre); else showGenres();
            });
        });
    }
    private void showGenres(){
        txtTitle.setText("♪ Gêneros");
        Map<String,int[]> counts=new TreeMap<>();
        for(Track t:allItems){
            if(t.genre==null) continue;
            int[] c=counts.computeIfAbsent(t.genre,k->new int[2]);
            if(t.folder) c[0]++; else c[1]++;
        }
        List<Track> rows=new ArrayList<>();
        for(Map.Entry<String,int[]> e:counts.entrySet()){
            Track g=new Track("genre:"+e.getKey(),e.getKey(),
                e.getValue()[0]+" pasta(s) • "+e.getValue()[1]+" música(s)","");
            g.folder=true; g.genre=e.getKey(); rows.add(g);
        }
        rows.sort((a,b)->a.name.compareToIgnoreCase(b.name));
        adapter.setTracks(rows);
        shownSongs.clear();
        if(rows.isEmpty()){
            txtStatus.setText("Nenhum gênero ainda");
            txtEmpty.setText("Abra suas pastas no Drive: o app identifica o gênero pelo artista, pela tag do mp3 e pelo nome da pasta.\nVocê também pode tocar em \"♪ Definir gênero\" em qualquer pasta ou música.");
            txtEmpty.setVisibility(View.VISIBLE);
        }else{
            txtEmpty.setVisibility(View.GONE);
            txtStatus.setText(rows.size()+" gênero(s) • toque para explorar");
        }
    }
    private void showGenreItems(String genre){
        currentGenre=genre;
        txtTitle.setText("♪ "+genre);
        List<Track> rows=new ArrayList<>();
        shownSongs.clear();
        for(Track t:allItems) if(genre.equals(t.genre)){
            rows.add(t); if(!t.folder) shownSongs.add(t);
        }
        rows.sort((a,b)->a.folder==b.folder?a.name.compareToIgnoreCase(b.name):(a.folder?-1:1));
        adapter.setTracks(rows);
        long folders=rows.stream().filter(t->t.folder).count();
        txtStatus.setText(folders+" pasta(s) e "+shownSongs.size()+" música(s) de "+genre);
        txtEmpty.setVisibility(rows.isEmpty()?View.VISIBLE:View.GONE);
        if(rows.isEmpty()) txtEmpty.setText("Nada classificado como "+genre+" ainda.");
    }
    private void onClicked(Track t){
        if(t.id!=null&&t.id.startsWith("genre:")){showGenreItems(t.name);return;}
        if(t.folder){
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
        int idx=shownSongs.indexOf(t); if(idx<0) return;
        if(controller==null){Toast.makeText(this,"Player iniciando…",Toast.LENGTH_SHORT).show();return;}
        List<MediaItem> items=new ArrayList<>();
        for(Track s:shownSongs){
            String uri=s.uri;
            if(ProfileStore.preferDownloaded(this)){
                File cached=new File(new File(getExternalFilesDir(null),"music_cache"),GenreStore.safeName(s.name));
                if(cached.exists()&&cached.length()>0) uri=Uri.fromFile(cached).toString();
            }
            android.os.Bundle extras=new android.os.Bundle(); extras.putBoolean("is_audio",true);
            MediaMetadata.Builder meta=new MediaMetadata.Builder().setTitle(s.displayName()).setArtist(s.subtitle).setExtras(extras);
            if(s.genre!=null) meta.setGenre(s.genre);
            File cover=CoverStore.mappedFile(this,s.id,s.name);
            if(cover!=null) meta.setArtworkUri(Uri.fromFile(cover));
            items.add(new MediaItem.Builder().setUri(uri).setMediaId(s.id).setMediaMetadata(meta.build()).build());
        }
        controller.setMediaItems(items); controller.prepare();
        controller.seekTo(idx,0); controller.play(); RecentStore.record(this,t,"DRIVE");
        Toast.makeText(this,"▶ "+t.displayName(),Toast.LENGTH_SHORT).show();
    }
    private JSONArray favoritesJson(){
        try{return new JSONArray(getSharedPreferences("favorites",MODE_PRIVATE).getString("items","[]"));}
        catch(Exception e){return new JSONArray();}
    }
    private Set<String> favoriteIds(){
        Set<String> ids=new HashSet<>(); JSONArray arr=favoritesJson();
        for(int i=0;i<arr.length();i++){JSONObject o=arr.optJSONObject(i);if(o!=null)ids.add(o.optString("id"));}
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
        return out;
    }
    private void toggleFavorite(Track t){
        if(t.id!=null&&t.id.startsWith("genre:")) return;
        JSONArray arr=favoritesJson(), next=new JSONArray(); boolean found=false;
        for(int i=0;i<arr.length();i++){
            JSONObject o=arr.optJSONObject(i); if(o==null) continue;
            if(t.id.equals(o.optString("id"))) found=true; else next.put(o);
        }
        if(!found) try{
            JSONObject o=new JSONObject();
            o.put("id",t.id);o.put("name",t.name);o.put("subtitle",t.subtitle);o.put("uri",t.uri);o.put("folder",t.folder);
            next.put(o);
        }catch(Exception ignored){}
        getSharedPreferences("favorites",MODE_PRIVATE).edit().putString("items",next.toString()).apply();
        adapter.setFavoriteIds(favoriteIds());
        Toast.makeText(this,found?"Removido dos favoritos":"♥ Favoritado: "+t.displayName(),Toast.LENGTH_SHORT).show();
    }
    @Override protected void onDestroy(){
        executor.shutdownNow();
        if(controllerFuture!=null) androidx.media3.session.MediaController.releaseFuture(controllerFuture);
        super.onDestroy();
    }
}
