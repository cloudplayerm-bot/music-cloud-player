package com.easyconsultoria.musiccloudplayer;
import android.content.*;
import android.graphics.*;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.session.*;
import com.google.common.util.concurrent.*;
import java.io.File;
import java.util.*;
/** Sua Biblioteca: playlists, álbuns/pastas, favoritas e baixadas. */
public class LibraryActivity extends AppCompatActivity {
    private LinearLayout listBox, chipRow;
    private String filter="Tudo"; private boolean sortAZ=false;
    private String playingId=null;
    private ListenableFuture<androidx.media3.session.MediaController> future;
    private final String[] FILTERS={"Tudo","Playlists","Álbuns","Pastas","Favoritas","Baixadas"};
    @Override protected void onCreate(Bundle s){
        super.onCreate(s); Anim.applySetting(this); setContentView(R.layout.activity_simple);
        FrameLayout root=findViewById(R.id.rootFrame);
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true);
        LinearLayout col=new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Ui.dp(this,16),Ui.dp(this,18),Ui.dp(this,16),Ui.dp(this,190));
        scroll.addView(col); root.addView(scroll,0);
        // topo: avatar + título + buscar + criar
        LinearLayout top=new LinearLayout(this); top.setGravity(Gravity.CENTER_VERTICAL);
        TextView avatar=Ui.text(this,initial(),17,"#FFFFFF",true); avatar.setGravity(Gravity.CENTER);
        avatar.setBackground(Ui.round("#B5651D",22,this)); avatar.setClickable(true);
        avatar.setOnClickListener(v->startActivity(new Intent(this,ProfileActivity.class)));
        top.addView(avatar,new LinearLayout.LayoutParams(Ui.dp(this,44),Ui.dp(this,44)));
        TextView title=Ui.text(this,"Sua Biblioteca",25,"#FFFFFF",true);
        LinearLayout.LayoutParams tp=new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1);
        tp.leftMargin=Ui.dp(this,12); top.addView(title,tp);
        TextView search=Ui.text(this,"⌕",30,"#FFFFFF",false); search.setPadding(Ui.dp(this,10),0,Ui.dp(this,10),0);
        search.setClickable(true); search.setOnClickListener(v->startActivity(new Intent(this,SearchActivity.class)));
        top.addView(search);
        TextView plus=Ui.text(this,"+",30,"#FFFFFF",false); plus.setPadding(Ui.dp(this,6),0,Ui.dp(this,2),0);
        plus.setClickable(true); plus.setOnClickListener(v->startActivity(new Intent(this,CreateActivity.class)));
        top.addView(plus);
        col.addView(top);
        HorizontalScrollView hsv=new HorizontalScrollView(this); hsv.setHorizontalScrollBarEnabled(false);
        chipRow=new LinearLayout(this); chipRow.setOrientation(LinearLayout.HORIZONTAL);
        chipRow.setPadding(0,Ui.dp(this,16),0,Ui.dp(this,6));
        hsv.addView(chipRow); col.addView(hsv);
        LinearLayout sortRow=new LinearLayout(this); sortRow.setGravity(Gravity.CENTER_VERTICAL);
        sortRow.setPadding(0,Ui.dp(this,12),0,Ui.dp(this,8));
        TextView sort=Ui.text(this,"⇅  Recentes",15,"#FFFFFF",true); sort.setClickable(true);
        sort.setOnClickListener(v->{sortAZ=!sortAZ;sort.setText(sortAZ?"⇅  A–Z":"⇅  Recentes");render();});
        sortRow.addView(sort,new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1));
        sortRow.addView(Ui.text(this,"▦",20,"#B3B3B3",false));
        col.addView(sortRow);
        listBox=new LinearLayout(this); listBox.setOrientation(LinearLayout.VERTICAL); col.addView(listBox);
        MiniPlayer.attach(this); Ui.bottomNav(this,"Sua Biblioteca");
        connectPlaying();
    }
    private String initial(){
        String n=ProfileStore.displayName(this);
        return n.isEmpty()?"A":n.substring(0,1).toUpperCase(Locale.ROOT);
    }
    private void connectPlaying(){
        SessionToken st=new SessionToken(this,new ComponentName(this,MusicService.class));
        future=new androidx.media3.session.MediaController.Builder(this,st).buildAsync();
        future.addListener(()->{try{
            androidx.media3.session.MediaController c=future.get();
            if(c.getCurrentMediaItem()!=null)playingId=c.getCurrentMediaItem().mediaId;
            render();
        }catch(Exception ignored){}},MoreExecutors.directExecutor());
    }
    @Override protected void onResume(){super.onResume();renderChips();render();}
    private void renderChips(){
        chipRow.removeAllViews();
        for(String f:FILTERS){
            TextView c=Ui.chip(this,f,f.equals(filter));
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.rightMargin=Ui.dp(this,8); c.setLayoutParams(lp);
            c.setOnClickListener(v->{filter=f;renderChips();render();});
            chipRow.addView(c);
        }
    }
    private static class Row{String name,sub,color,glyph;Runnable click;String id;}
    private void render(){
        if(listBox==null)return; listBox.removeAllViews();
        List<Row> rows=new ArrayList<>();
        if(filter.equals("Tudo")||filter.equals("Playlists"))
            for(PlaylistStore.Playlist p:PlaylistStore.list(this)){
                Row r=new Row(); r.name=p.name; r.id=p.id; r.glyph="♪"; r.color="#1E3264";
                r.sub="Playlist • "+p.tracks.size()+" música(s)";
                r.click=()->openPlaylist(p); rows.add(r);
            }
        List<Track> favs=Ui.favorites(this);
        if(filter.equals("Tudo")||filter.equals("Álbuns")||filter.equals("Pastas")||filter.equals("Favoritas"))
            for(Track t:favs){
                if(filter.equals("Álbuns")&&!t.folder)continue;
                if(filter.equals("Pastas")&&!t.folder)continue;
                Row r=new Row(); r.name=t.displayName(); r.id=t.id; r.glyph=t.folder?"▸":"♥";
                String g=GenreStore.genre(this,t); r.color=Ui.genreColor(g);
                r.sub=(t.folder?"Pasta":"Música")+(g!=null?" • "+g:" • Favorita");
                r.click=()->{if(t.folder)Ui.openFolder(this,t);
                    else startActivity(new Intent(this,PlayerActivity.class).putExtra("MODE","FAVORITES"));};
                rows.add(r);
            }
        if(filter.equals("Tudo")||filter.equals("Pastas")||filter.equals("Álbuns")){
            Set<String> seen=new HashSet<>(); for(Row r:rows)seen.add(r.id);
            for(Track t:GenreStore.registry(this)){
                if(!t.folder||seen.contains(t.id))continue;
                Row r=new Row(); r.name=t.displayName(); r.id=t.id; r.glyph="▸";
                r.color=Ui.genreColor(t.genre); r.sub="Pasta"+(t.genre!=null?" • "+t.genre:"");
                r.click=()->Ui.openFolder(this,t); rows.add(r);
            }
        }
        if(filter.equals("Tudo")||filter.equals("Baixadas")){
            File dir=new File(getExternalFilesDir(null),"music_cache");
            File[] files=dir.listFiles((d,n)->Track.hasAudioExtension(n));
            int n=files==null?0:files.length;
            Row r=new Row(); r.name="Baixadas / Offline"; r.id="offline"; r.glyph="↓"; r.color="#148A08";
            r.sub="Playlist • "+n+" música(s) no aparelho";
            r.click=()->startActivity(new Intent(this,PlayerActivity.class).putExtra("MODE","LOCAL"));
            rows.add(r);
        }
        if(sortAZ)rows.sort((a,b)->a.name.compareToIgnoreCase(b.name));
        if(rows.isEmpty()){
            TextView e=Ui.text(this,"Nada aqui ainda.\nToque em + para criar uma playlist ou favorite pastas e músicas.",15,"#B3B3B3",false);
            e.setPadding(0,Ui.dp(this,30),0,0); listBox.addView(e);
        }
        for(Row r:rows)listBox.addView(rowView(r));
        // adicionar artistas / criar
        LinearLayout add=new LinearLayout(this); add.setGravity(Gravity.CENTER_VERTICAL);
        add.setPadding(0,Ui.dp(this,14),0,Ui.dp(this,14)); add.setClickable(true);
        TextView circ=Ui.text(this,"+",26,"#B3B3B3",false); circ.setGravity(Gravity.CENTER);
        circ.setBackground(Ui.round("#2A2A2A",30,this));
        add.addView(circ,new LinearLayout.LayoutParams(Ui.dp(this,60),Ui.dp(this,60)));
        TextView lbl=Ui.text(this,"Criar playlist ou gênero",16,"#FFFFFF",false);
        LinearLayout.LayoutParams ll=new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1);
        ll.leftMargin=Ui.dp(this,14); add.addView(lbl,ll);
        add.setOnClickListener(v->startActivity(new Intent(this,CreateActivity.class)));
        listBox.addView(add);
    }
    private View rowView(Row r){
        LinearLayout row=new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0,Ui.dp(this,8),0,Ui.dp(this,8)); row.setClickable(true);
        TextView cover=Ui.text(this,r.glyph,24,"#FFFFFF",true); cover.setGravity(Gravity.CENTER);
        cover.setBackground(Ui.round(r.color,4,this));
        row.addView(cover,new LinearLayout.LayoutParams(Ui.dp(this,60),Ui.dp(this,60)));
        LinearLayout col=new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
        boolean playing=r.id!=null&&r.id.equals(playingId);
        TextView name=Ui.text(this,r.name,17,playing?"#1ED760":"#FFFFFF",false);
        name.setSingleLine(true); name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        TextView sub=Ui.text(this,r.sub,13,"#B3B3B3",false);
        sub.setSingleLine(true); sub.setEllipsize(android.text.TextUtils.TruncateAt.END);
        col.addView(name); col.addView(sub);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1);
        lp.leftMargin=Ui.dp(this,14); row.addView(col,lp);
        row.setOnClickListener(v->Anim.press(v,r.click));
        return row;
    }
    private void openPlaylist(PlaylistStore.Playlist p){
        Intent i=new Intent(this,PlaylistEditActivity.class); i.putExtra("PLAYLIST_ID",p.id);
        startActivity(i);
    }
    @Override protected void onDestroy(){
        if(future!=null)androidx.media3.session.MediaController.releaseFuture(future);
        super.onDestroy();
    }
}
