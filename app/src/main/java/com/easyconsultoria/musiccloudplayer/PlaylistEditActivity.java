package com.easyconsultoria.musiccloudplayer;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import java.io.File;
import java.util.*;
/** Playlist local: tocar, adicionar das favoritas/baixadas/pastas e remover. */
public class PlaylistEditActivity extends AppCompatActivity {
    private String playlistId; private LinearLayout col;
    @Override protected void onCreate(Bundle s){
        super.onCreate(s); Anim.applySetting(this); setContentView(R.layout.activity_simple);
        playlistId=getIntent().getStringExtra("PLAYLIST_ID");
        FrameLayout root=findViewById(R.id.rootFrame);
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true);
        col=new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Ui.dp(this,16),Ui.dp(this,18),Ui.dp(this,16),Ui.dp(this,190));
        scroll.addView(col); root.addView(scroll,0);
        MiniPlayer.attach(this); Ui.bottomNav(this,"Sua Biblioteca");
    }
    @Override protected void onResume(){super.onResume();render();}
    private void render(){
        col.removeAllViews();
        PlaylistStore.Playlist p=PlaylistStore.get(this,playlistId);
        if(p==null){col.addView(Ui.text(this,"Playlist não encontrada",18,"#FFFFFF",true));return;}
        TextView back=Ui.text(this,"‹",34,"#FFFFFF",false); back.setClickable(true);
        back.setOnClickListener(v->finish()); col.addView(back);
        TextView cover=Ui.text(this,"♪",54,"#FFFFFF",true); cover.setGravity(Gravity.CENTER);
        cover.setBackground(Ui.round("#1E3264",6,this));
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(Ui.dp(this,170),Ui.dp(this,170));
        cp.gravity=Gravity.CENTER_HORIZONTAL; cp.topMargin=Ui.dp(this,10); cover.setLayoutParams(cp);
        col.addView(cover);
        TextView name=Ui.text(this,p.name,27,"#FFFFFF",true); name.setGravity(Gravity.CENTER);
        name.setPadding(0,Ui.dp(this,16),0,0); col.addView(name);
        TextView sub=Ui.text(this,"Playlist • "+p.tracks.size()+" música(s)",14,"#B3B3B3",false);
        sub.setGravity(Gravity.CENTER); sub.setPadding(0,Ui.dp(this,4),0,Ui.dp(this,16)); col.addView(sub);
        LinearLayout actions=new LinearLayout(this); actions.setGravity(Gravity.CENTER);
        TextView play=Ui.text(this,"▶  Tocar playlist",16,"#000000",true);
        play.setBackground(Ui.round("#1ED760",24,this));
        play.setPadding(Ui.dp(this,24),Ui.dp(this,12),Ui.dp(this,24),Ui.dp(this,12)); play.setClickable(true);
        play.setOnClickListener(v->{
            if(p.tracks.isEmpty()){Toast.makeText(this,"Adicione músicas primeiro",Toast.LENGTH_SHORT).show();return;}
            Intent i=new Intent(this,PlayerActivity.class);
            i.putExtra("MODE","PLAYLIST"); i.putExtra("PLAYLIST_ID",p.id); startActivity(i);
        });
        actions.addView(play);
        TextView del=Ui.text(this,"Excluir",15,"#B3B3B3",false);
        del.setPadding(Ui.dp(this,18),Ui.dp(this,12),Ui.dp(this,6),Ui.dp(this,12)); del.setClickable(true);
        del.setOnClickListener(v->new AlertDialog.Builder(this)
            .setTitle("Excluir playlist?").setMessage(p.name)
            .setPositiveButton("Excluir",(d,w)->{PlaylistStore.delete(this,p.id);finish();})
            .setNegativeButton("Cancelar",null).show());
        actions.addView(del); col.addView(actions);
        TextView inTitle=Ui.text(this,"Nesta playlist",19,"#FFFFFF",true);
        inTitle.setPadding(0,Ui.dp(this,24),0,Ui.dp(this,6)); col.addView(inTitle);
        if(p.tracks.isEmpty())
            col.addView(Ui.text(this,"Nenhuma música ainda. Adicione abaixo.",14,"#B3B3B3",false));
        Set<String> inIds=new HashSet<>();
        for(Track t:p.tracks){inIds.add(t.id);col.addView(trackRow(t,"✕",()->
            {PlaylistStore.removeTrack(this,p.id,t.id);render();}));}
        TextView addTitle=Ui.text(this,"Adicionar músicas",19,"#FFFFFF",true);
        addTitle.setPadding(0,Ui.dp(this,26),0,Ui.dp(this,4)); col.addView(addTitle);
        col.addView(Ui.text(this,"Das suas favoritas, baixadas e pastas já abertas",13,"#B3B3B3",false));
        Map<String,Track> candidates=new LinkedHashMap<>();
        for(Track t:Ui.favorites(this))if(!t.folder)candidates.put(t.id,t);
        for(Track t:GenreStore.registry(this))if(!t.folder)candidates.put(t.id,t);
        File dir=new File(getExternalFilesDir(null),"music_cache");
        File[] files=dir.listFiles((d,n)->Track.hasAudioExtension(n));
        if(files!=null)for(File f:files){
            Track t=new Track(f.getAbsolutePath(),f.getName(),"Offline",Uri.fromFile(f).toString());
            candidates.put(t.id,t);
        }
        int shown=0;
        for(Track t:candidates.values()){
            if(inIds.contains(t.id))continue;
            shown++;
            col.addView(trackRow(t,"+",()->{
                if(PlaylistStore.addTrack(this,p.id,t))
                    Toast.makeText(this,"Adicionada: "+t.displayName(),Toast.LENGTH_SHORT).show();
                render();
            }));
        }
        if(shown==0){
            TextView e=Ui.text(this,"Nada para adicionar ainda.\nAbra pastas no Drive, favorite músicas ou baixe para offline, e elas aparecem aqui.",
                14,"#B3B3B3",false);
            e.setPadding(0,Ui.dp(this,12),0,0); col.addView(e);
        }
    }
    private View trackRow(Track t,String action,Runnable click){
        LinearLayout row=new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0,Ui.dp(this,8),0,Ui.dp(this,8));
        String g=t.genre!=null?t.genre:GenreStore.genre(this,t);
        TextView cover=Ui.text(this,"♪",22,"#FFFFFF",true); cover.setGravity(Gravity.CENTER);
        cover.setBackground(Ui.round(Ui.genreColor(g),4,this));
        row.addView(cover,new LinearLayout.LayoutParams(Ui.dp(this,52),Ui.dp(this,52)));
        LinearLayout c=new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
        TextView name=Ui.text(this,t.displayName(),16,"#FFFFFF",false);
        name.setSingleLine(true); name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        c.addView(name);
        c.addView(Ui.text(this,g!=null?g:(t.subtitle==null?"":t.subtitle),13,"#B3B3B3",false));
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1);
        lp.leftMargin=Ui.dp(this,12); row.addView(c,lp);
        TextView btn=Ui.text(this,action,24,"#1ED760",true);
        btn.setPadding(Ui.dp(this,14),Ui.dp(this,8),Ui.dp(this,8),Ui.dp(this,8)); btn.setClickable(true);
        btn.setOnClickListener(v->click.run()); row.addView(btn);
        return row;
    }
}
