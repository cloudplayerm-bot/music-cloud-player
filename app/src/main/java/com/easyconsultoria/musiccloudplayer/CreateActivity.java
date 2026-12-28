package com.easyconsultoria.musiccloudplayer;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import java.util.*;
/** Criar: playlist local e gênero novo. */
public class CreateActivity extends AppCompatActivity {
    private LinearLayout listBox;
    @Override protected void onCreate(Bundle s){
        super.onCreate(s); Anim.applySetting(this); setContentView(R.layout.activity_simple);
        FrameLayout root=findViewById(R.id.rootFrame);
        ScrollView scroll=new ScrollView(this); scroll.setFillViewport(true);
        LinearLayout col=new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(Ui.dp(this,16),Ui.dp(this,18),Ui.dp(this,16),Ui.dp(this,190));
        scroll.addView(col); root.addView(scroll,0);
        col.addView(Ui.text(this,"Criar",28,"#FFFFFF",true));
        TextView sub=Ui.text(this,"Playlists e gêneros seus, salvos no aparelho",14,"#B3B3B3",false);
        sub.setPadding(0,Ui.dp(this,4),0,Ui.dp(this,20)); col.addView(sub);
        col.addView(option("♪","#1E3264","Playlist","Monte uma lista com músicas das pastas, favoritas e baixadas",
            this::createPlaylist));
        col.addView(option("♫","#E13300","Gênero","Crie um gênero novo para organizar suas pastas e músicas",
            this::createGenre));
        TextView mine=Ui.text(this,"Suas playlists",20,"#FFFFFF",true);
        mine.setPadding(0,Ui.dp(this,26),0,Ui.dp(this,8)); col.addView(mine);
        listBox=new LinearLayout(this); listBox.setOrientation(LinearLayout.VERTICAL); col.addView(listBox);
        MiniPlayer.attach(this); Ui.bottomNav(this,"Criar");
    }
    @Override protected void onResume(){super.onResume();render();}
    private View option(String glyph,String color,String name,String desc,Runnable click){
        LinearLayout row=new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.round("#1A1A1A",10,this));
        row.setPadding(Ui.dp(this,16),Ui.dp(this,16),Ui.dp(this,16),Ui.dp(this,16));
        row.setClickable(true);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin=Ui.dp(this,12); row.setLayoutParams(lp);
        TextView cover=Ui.text(this,glyph,26,"#FFFFFF",true); cover.setGravity(Gravity.CENTER);
        cover.setBackground(Ui.round(color,6,this));
        row.addView(cover,new LinearLayout.LayoutParams(Ui.dp(this,58),Ui.dp(this,58)));
        LinearLayout col=new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
        col.addView(Ui.text(this,name,18,"#FFFFFF",true));
        col.addView(Ui.text(this,desc,13,"#B3B3B3",false));
        LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1);
        cp.leftMargin=Ui.dp(this,14); row.addView(col,cp);
        row.addView(Ui.text(this,"+",26,"#1ED760",true));
        row.setOnClickListener(v->Anim.press(v,click));
        return row;
    }
    private void render(){
        if(listBox==null)return; listBox.removeAllViews();
        List<PlaylistStore.Playlist> ps=PlaylistStore.list(this);
        if(ps.isEmpty()){
            TextView e=Ui.text(this,"Nenhuma playlist ainda. Crie a primeira acima.",15,"#B3B3B3",false);
            e.setPadding(0,Ui.dp(this,10),0,0); listBox.addView(e); return;
        }
        for(PlaylistStore.Playlist p:ps){
            LinearLayout row=new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0,Ui.dp(this,8),0,Ui.dp(this,8)); row.setClickable(true);
            TextView cover=Ui.text(this,"♪",24,"#FFFFFF",true); cover.setGravity(Gravity.CENTER);
            cover.setBackground(Ui.round("#1E3264",4,this));
            row.addView(cover,new LinearLayout.LayoutParams(Ui.dp(this,56),Ui.dp(this,56)));
            LinearLayout col=new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
            col.addView(Ui.text(this,p.name,17,"#FFFFFF",false));
            col.addView(Ui.text(this,"Playlist • "+p.tracks.size()+" música(s)",13,"#B3B3B3",false));
            LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1);
            cp.leftMargin=Ui.dp(this,14); row.addView(col,cp);
            row.setOnClickListener(v->{
                Intent i=new Intent(this,PlaylistEditActivity.class); i.putExtra("PLAYLIST_ID",p.id);
                startActivity(i);
            });
            listBox.addView(row);
        }
    }
    private void createPlaylist(){
        EditText input=new EditText(this); input.setHint("Nome da playlist");
        input.setTextColor(0xFFFFFFFF); input.setHintTextColor(0xFFB3B3B3);
        new AlertDialog.Builder(this).setTitle("Nova playlist").setView(input)
            .setPositiveButton("Criar",(d,w)->{
                String name=input.getText().toString().trim();
                if(name.isEmpty()){Toast.makeText(this,"Dê um nome para a playlist",Toast.LENGTH_SHORT).show();return;}
                PlaylistStore.Playlist p=PlaylistStore.create(this,name);
                Intent i=new Intent(this,PlaylistEditActivity.class); i.putExtra("PLAYLIST_ID",p.id);
                startActivity(i);
            }).setNegativeButton("Cancelar",null).show();
    }
    private void createGenre(){
        EditText input=new EditText(this); input.setHint("Nome do gênero, ex.: Vaquejada");
        input.setTextColor(0xFFFFFFFF); input.setHintTextColor(0xFFB3B3B3);
        new AlertDialog.Builder(this).setTitle("Novo gênero").setView(input)
            .setPositiveButton("Criar",(d,w)->{
                String g=GenreStore.addCustomGenre(this,input.getText().toString());
                if(g==null){Toast.makeText(this,"Dê um nome para o gênero",Toast.LENGTH_SHORT).show();return;}
                Toast.makeText(this,"♪ Gênero criado: "+g+"\nUse o botão de gênero numa pasta ou música para aplicar.",
                    Toast.LENGTH_LONG).show();
            }).setNegativeButton("Cancelar",null).show();
    }
}
