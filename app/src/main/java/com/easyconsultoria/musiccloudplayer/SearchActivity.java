package com.easyconsultoria.musiccloudplayer;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.*;
import androidx.media3.session.*;
import androidx.recyclerview.widget.*;
import com.google.common.util.concurrent.*;
import java.io.File;
import java.util.*;
import java.util.concurrent.*;
/** Busca global no Drive: pastas/álbuns e músicas, agrupados. */
public class SearchActivity extends AppCompatActivity {
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ExecutorService executor=Executors.newSingleThreadExecutor();
    private SearchAdapter adapter;
    private TextView txtStatus, txtEmpty;
    private ProgressBar progress;
    private String token;
    private int searchSeq=0;
    private androidx.media3.session.MediaController controller;
    private ListenableFuture<androidx.media3.session.MediaController> controllerFuture;
    private final List<Track> songResults=new ArrayList<>();
    private Runnable pending;

    @Override protected void onCreate(Bundle s){
        super.onCreate(s); Anim.applySetting(this); setContentView(R.layout.activity_search);
        MiniPlayer.attach(this); Ui.bottomNav(this,"Buscar");
        token=DriveAuth.token(this);
        txtStatus=findViewById(R.id.txtStatus); txtEmpty=findViewById(R.id.txtEmpty);
        progress=findViewById(R.id.progress);
        findViewById(R.id.btnProfile).setOnClickListener(v->startActivity(new Intent(this,ProfileActivity.class)));
        String nm=ProfileStore.displayName(this);
        ((TextView)findViewById(R.id.txtInitial)).setText(nm.isEmpty()?"A":nm.substring(0,1).toUpperCase(Locale.ROOT));
        buildBrowse();
        RecyclerView rv=findViewById(R.id.recyclerResults);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter=new SearchAdapter(this::onResultClicked);
        rv.setAdapter(adapter);
        EditText edit=findViewById(R.id.editSearch);
        edit.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence c,int a,int b,int d){}
            public void onTextChanged(CharSequence c,int a,int b,int d){
                if(pending!=null) handler.removeCallbacks(pending);
                String term=c.toString().trim();
                if(term.length()<2){
                    searchSeq++; progress.setVisibility(View.GONE);
                    adapter.setResults(Collections.emptyList()); songResults.clear();
                    txtStatus.setText("Pastas, álbuns e músicas do Drive");
                    txtEmpty.setVisibility(View.GONE);
                    findViewById(R.id.browseScroll).setVisibility(View.VISIBLE);
                    findViewById(R.id.recyclerResults).setVisibility(View.GONE);
                    return;
                }
                pending=()->runSearch(term);
                handler.postDelayed(pending,450);
            }
            public void afterTextChanged(Editable e){}
        });
        String initial=getIntent().getStringExtra("QUERY");
        if(initial!=null&&!initial.trim().isEmpty()) edit.setText(initial.trim());
        connectController();
    }
    private void buildBrowse(){
        LinearLayout grid=findViewById(R.id.categoryGrid); grid.removeAllViews();
        Map<String,Integer> counts=new LinkedHashMap<>();
        for(Track t:GenreStore.registry(this))if(t.genre!=null)counts.merge(t.genre,1,Integer::sum);
        List<String> cats=new ArrayList<>();
        cats.add("Música");
        List<String> userGenres=new ArrayList<>(counts.keySet());
        userGenres.sort((a,b)->counts.get(b)-counts.get(a));
        for(String g:userGenres)if(!cats.contains(g))cats.add(g);
        for(String g:new String[]{"Forró","Sertanejo","Rock","Rap / Hip Hop","Gospel","MPB","Pagode","Pop"})
            if(!cats.contains(g))cats.add(g);
        cats=cats.subList(0,Math.min(10,cats.size()));
        for(int i=0;i<cats.size();i+=2){
            LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,Ui.dp(this,92));
            rp.bottomMargin=Ui.dp(this,12);row.setLayoutParams(rp);
            row.addView(categoryCard(cats.get(i),true));
            if(i+1<cats.size())row.addView(categoryCard(cats.get(i+1),false));
            grid.addView(row);
        }
        LinearLayout discover=findViewById(R.id.discoverList); discover.removeAllViews();
        Map<String,Track> folders=new LinkedHashMap<>();
        for(Track t:Ui.favorites(this))if(t.folder)folders.put(t.id,t);
        for(Track t:GenreStore.registry(this))if(t.folder)folders.put(t.id,t);
        if(folders.isEmpty()){
            for(String g:cats.subList(1,Math.min(6,cats.size())))discover.addView(discoverCard("#"+g.toLowerCase(Locale.ROOT),Ui.genreColor(g),()->openGenre(g)));
        }else for(Track t:folders.values()){
            String g=GenreStore.genre(this,t);
            discover.addView(discoverCard(t.displayName(),Ui.genreColor(g),()->Ui.openFolder(this,t)));
        }
    }
    private void openGenre(String g){
        Intent i=new Intent(this,GenreActivity.class);i.putExtra("GENRE",g);startActivity(i);
    }
    private View categoryCard(String name,boolean first){
        FrameLayout card=new FrameLayout(this);card.setClickable(true);
        String color="Música".equals(name)?"#E1118B":Ui.genreColor(name);
        card.setBackground(Ui.round(color,8,this));card.setClipToOutline(true);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.MATCH_PARENT,1);
        if(first)lp.rightMargin=Ui.dp(this,12);card.setLayoutParams(lp);
        TextView label=Ui.text(this,name,17,"#FFFFFF",true);
        label.setPadding(Ui.dp(this,14),Ui.dp(this,12),Ui.dp(this,60),0);card.addView(label);
        TextView art=Ui.text(this,"♪",44,"#FFFFFF",true);art.setAlpha(0.85f);art.setRotation(18f);
        FrameLayout.LayoutParams ap=new FrameLayout.LayoutParams(Ui.dp(this,64),Ui.dp(this,64),Gravity.BOTTOM|Gravity.END);
        ap.rightMargin=Ui.dp(this,2);ap.bottomMargin=Ui.dp(this,2);art.setLayoutParams(ap);art.setGravity(Gravity.CENTER);
        art.setBackground(Ui.round("#33000000",6,this));card.addView(art);
        card.setOnClickListener(v->Anim.press(v,()->{
            if("Música".equals(name)){
                String token2=getSharedPreferences("cloud_prefs",MODE_PRIVATE).getString("drive_token",null);
                if(token2!=null&&!token2.isEmpty())
                    startActivity(new Intent(this,PlayerActivity.class).putExtra("MODE","DRIVE"));
                else startActivity(new Intent(this,CloudLoginActivity.class).putExtra("CLOUD","GOOGLE"));
            }else openGenre(name);
        }));
        return card;
    }
    private View discoverCard(String name,String color,Runnable click){
        FrameLayout card=new FrameLayout(this);card.setClickable(true);
        card.setBackground(Ui.round(color,8,this));card.setClipToOutline(true);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(Ui.dp(this,150),Ui.dp(this,210));
        lp.rightMargin=Ui.dp(this,14);card.setLayoutParams(lp);
        TextView glyph=Ui.text(this,"♫",54,"#FFFFFF",true);glyph.setAlpha(0.5f);glyph.setGravity(Gravity.CENTER);
        card.addView(glyph,new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,FrameLayout.LayoutParams.MATCH_PARENT));
        TextView label=Ui.text(this,name,16,"#FFFFFF",true);
        label.setMaxLines(2);label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        FrameLayout.LayoutParams ll=new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,FrameLayout.LayoutParams.WRAP_CONTENT,Gravity.BOTTOM);
        label.setPadding(Ui.dp(this,12),0,Ui.dp(this,12),Ui.dp(this,12));label.setLayoutParams(ll);card.addView(label);
        card.setOnClickListener(v->Anim.press(v,click));
        return card;
    }
    private void connectController(){
        SessionToken st=new SessionToken(this,new ComponentName(this,MusicService.class));
        controllerFuture=new androidx.media3.session.MediaController.Builder(this,st).buildAsync();
        controllerFuture.addListener(()->{
            try{controller=controllerFuture.get();}catch(Exception ignored){}
        },MoreExecutors.directExecutor());
    }
    private void runSearch(String term){
        if(token==null||token.isEmpty()){
            txtEmpty.setText("Conecte o Google Drive para buscar nas suas pastas.");
            txtEmpty.setVisibility(View.VISIBLE);
            Intent i=new Intent(this,CloudLoginActivity.class); i.putExtra("CLOUD","GOOGLE");
            startActivity(i);
            return;
        }
        final int seq=++searchSeq;
        progress.setVisibility(View.VISIBLE); txtEmpty.setVisibility(View.GONE);
        findViewById(R.id.browseScroll).setVisibility(View.GONE);
        findViewById(R.id.recyclerResults).setVisibility(View.VISIBLE);
        txtStatus.setText("Buscando \""+term+"\" em todo o Drive…");
        executor.execute(()->{
            try{
                List<Track> results=DriveApi.search(token,term);
                runOnUiThread(()->{ if(seq==searchSeq) showResults(term,results); });
            }catch(DriveApi.DriveException e){
                if(e.code==401||e.code==403){
                    DriveAuth.silent(this,t->{
                        token=t; DriveAuth.save(this,t);
                        if(seq==searchSeq) runSearch(term);
                    },()->runOnUiThread(()->{ if(seq==searchSeq) showError(true); }));
                }else runOnUiThread(()->{ if(seq==searchSeq) showError(false); });
            }catch(Exception e){
                runOnUiThread(()->{ if(seq==searchSeq) showError(false); });
            }
        });
    }
    private void showResults(String term,List<Track> results){
        progress.setVisibility(View.GONE);
        songResults.clear();
        long folders=0;
        List<Track> clean=new ArrayList<>();
        for(Track t:results){ if(!t.folder&&!t.isPlayableAudio()) continue;
            String g=GenreStore.genre(this,t); if(g!=null){t.genre=g;GenreStore.register(this,t,g);}
            clean.add(t);
            if(t.folder) folders++; else songResults.add(t); }
        results=clean;
        adapter.setResults(results);
        if(results.isEmpty()){
            txtStatus.setText("Nada encontrado para \""+term+"\"");
            txtEmpty.setText("Nenhuma pasta ou música com esse nome no Drive.\nConfira a escrita ou tente um trecho menor.");
            txtEmpty.setVisibility(View.VISIBLE);
        }else{
            txtEmpty.setVisibility(View.GONE);
            txtStatus.setText(folders+" pasta(s) e "+songResults.size()+" música(s) para \""+term+"\"");
        }
    }
    private void showError(boolean auth){
        progress.setVisibility(View.GONE);
        txtStatus.setText("Algo deu errado");
        txtEmpty.setText(auth?"O acesso ao Drive expirou. Volte e conecte de novo."
            :"Não consegui buscar agora. Confira a internet e tente de novo.");
        txtEmpty.setVisibility(View.VISIBLE);
    }
    private void onResultClicked(Track t){
        if(t.folder){
            Intent i=new Intent(this,PlayerActivity.class);
            i.putExtra("MODE","DRIVE"); i.putExtra("TOKEN",token);
            i.putExtra("FOLDER_ID",t.id); i.putExtra("FOLDER_NAME",t.name);
            startActivity(i); overridePendingTransition(R.anim.slide_in_right,R.anim.slide_out_left);
            return;
        }
        int idx=songResults.indexOf(t); if(idx<0) return;
        if(controller==null){Toast.makeText(this,"Player iniciando…",Toast.LENGTH_SHORT).show();return;}
        List<MediaItem> items=new ArrayList<>();
        for(Track s:songResults){
            String uri=s.uri;
            if(ProfileStore.preferDownloaded(this)){
                File cached=new File(new File(getExternalFilesDir(null),"music_cache"),
                    s.name==null?"musica.mp3":s.name.replaceAll("[\\\\/:*?\"<>|]","_"));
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
    @Override protected void onDestroy(){
        if(pending!=null) handler.removeCallbacks(pending);
        executor.shutdownNow();
        if(controllerFuture!=null) androidx.media3.session.MediaController.releaseFuture(controllerFuture);
        super.onDestroy();
    }

    static class SearchAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        interface Listener{void onClick(Track t);}
        private final Listener listener;
        private final List<Object> rows=new ArrayList<>(); // String header ou Track
        private final int[] albums={R.drawable.bg_album_1,R.drawable.bg_album_2,R.drawable.bg_album_3,R.drawable.bg_album_4,R.drawable.bg_album_5,R.drawable.bg_album_6};
        SearchAdapter(Listener l){listener=l;}
        void setResults(List<Track> results){
            rows.clear();
            List<Track> folders=new ArrayList<>(), songs=new ArrayList<>();
            for(Track t:results) (t.folder?folders:songs).add(t);
            if(!folders.isEmpty()){rows.add("Pastas e álbuns");rows.addAll(folders);}
            if(!songs.isEmpty()){rows.add("Músicas");rows.addAll(songs);}
            notifyDataSetChanged();
        }
        @Override public int getItemViewType(int pos){return rows.get(pos) instanceof String?0:1;}
        @Override public RecyclerView.ViewHolder onCreateViewHolder(ViewGroup p,int type){
            LayoutInflater inf=LayoutInflater.from(p.getContext());
            if(type==0) return new RecyclerView.ViewHolder(inf.inflate(R.layout.item_search_header,p,false)) {};
            return new Holder(inf.inflate(R.layout.item_track,p,false));
        }
        @Override public void onBindViewHolder(RecyclerView.ViewHolder h,int pos){
            Object row=rows.get(pos);
            if(row instanceof String){((TextView)h.itemView.findViewById(R.id.txtHeader)).setText((String)row);return;}
            Track t=(Track)row; Holder holder=(Holder)h;
            holder.title.setText(t.displayName()); holder.subtitle.setText(t.subtitle);
            holder.thumb.setBackgroundResource(t.folder?R.drawable.bg_album_3:albums[Math.abs(t.id.hashCode())%albums.length]);
            holder.icon.setImageResource(t.folder?R.drawable.ic_folder:R.drawable.ic_music);
            holder.thumb.setClipToOutline(true);
            holder.genre.setText(t.genre!=null?"♪ "+t.genre:"");
            holder.genre.setVisibility(t.genre!=null?View.VISIBLE:View.GONE);
            holder.favorite.setVisibility(View.GONE);
            holder.download.setVisibility(View.GONE);
            holder.playing.setVisibility(View.GONE);
            holder.itemView.setOnClickListener(v->{
                v.animate().scaleX(0.98f).scaleY(0.98f).setDuration(90).withEndAction(()->
                    v.animate().scaleX(1f).scaleY(1f).setDuration(140).start()).start();
                listener.onClick(t);
            });
        }
        @Override public int getItemCount(){return rows.size();}
        static class Holder extends RecyclerView.ViewHolder{
            TextView title,subtitle,playing,download,favorite,genre; View thumb; ImageView icon;
            Holder(View v){super(v);title=v.findViewById(R.id.txtTrackTitle);subtitle=v.findViewById(R.id.txtTrackSubtitle);
                playing=v.findViewById(R.id.txtPlaying);thumb=v.findViewById(R.id.albumThumb);icon=v.findViewById(R.id.imgThumbIcon);
                download=v.findViewById(R.id.btnDownload);favorite=v.findViewById(R.id.btnFavorite);genre=v.findViewById(R.id.txtGenre);}
        }
    }
}
