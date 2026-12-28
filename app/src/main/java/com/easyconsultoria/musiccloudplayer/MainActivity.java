package com.easyconsultoria.musiccloudplayer;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Bundle;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import java.util.*;
/** Início v2.9: avatar + chips, grade de recentes e seções horizontais. */
public class MainActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle s){
        super.onCreate(s); Anim.applySetting(this); RecentStore.cleanup(this);
        setContentView(R.layout.activity_main);
        MiniPlayer.attach(this); Ui.bottomNav(this,"Início");
        findViewById(R.id.btnProfile).setOnClickListener(v->open(ProfileActivity.class,null,null));
        findViewById(R.id.btnSettings).setOnClickListener(v->open(SettingsActivity.class,null,null));
        findViewById(R.id.chipAll).setOnClickListener(v->render());
        findViewById(R.id.chipMusic).setOnClickListener(v->openLibrary());
        findViewById(R.id.chipPodcasts).setOnClickListener(v->
            Toast.makeText(this,"Podcasts chegam em breve. Por enquanto, suas músicas e pastas.",Toast.LENGTH_LONG).show());
        UpdateChecker.checkAuto(this);
    }
    @Override protected void onResume(){
        super.onResume(); Anim.applySetting(this); UpdateChecker.resumePendingInstall(this);
        int h=Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        String g=h<12?"Bom dia":(h<18?"Boa tarde":"Boa noite");
        String name=ProfileStore.displayName(this);
        if(!"Ouvinte".equals(name))g=g+", "+name.split(" ")[0];
        ((TextView)findViewById(R.id.txtGreeting)).setText(g);
        View wrap=findViewById(R.id.btnProfile); wrap.setClipToOutline(true);
        Bitmap bmp=ProfileStore.avatar(this,160);
        ImageView img=findViewById(R.id.imgHomeAvatar);
        TextView initial=findViewById(R.id.txtHomeInitial);
        initial.setText(name.isEmpty()?"A":name.substring(0,1).toUpperCase(Locale.ROOT));
        if(bmp!=null){img.setImageBitmap(bmp);img.setVisibility(View.VISIBLE);initial.setVisibility(View.GONE);}
        else{img.setVisibility(View.GONE);initial.setVisibility(View.VISIBLE);}
        render();
    }
    private void openLibrary(){
        String token=getSharedPreferences("cloud_prefs",MODE_PRIVATE).getString("drive_token",null);
        if(token!=null&&!token.isEmpty())open(PlayerActivity.class,"MODE","DRIVE");
        else open(CloudLoginActivity.class,"CLOUD","GOOGLE");
    }
    private void open(Class<?> cls,String key,String value){
        Intent i=new Intent(this,cls);
        if(key!=null)i.putExtra(key,value);
        startActivity(i); overridePendingTransition(R.anim.slide_in_right,R.anim.slide_out_left);
    }
    private static class Card{String name,sub,color,glyph;Runnable click;}
    private void render(){
        List<Card> grid=new ArrayList<>();
        for(String[] it:RecentStore.items(this)){
            Card c=new Card();c.name=it[0];c.sub=it[1];c.glyph="♪";c.color="#2A2A2A";
            final String mode=it[2];
            c.click=()->open(PlayerActivity.class,"MODE",mode);grid.add(c);
        }
        for(PlaylistStore.Playlist p:PlaylistStore.list(this)){
            Card c=new Card();c.name=p.name;c.sub="Playlist";c.glyph="♪";c.color="#1E3264";
            c.click=()->{Intent i=new Intent(this,PlaylistEditActivity.class);
                i.putExtra("PLAYLIST_ID",p.id);startActivity(i);};grid.add(c);
        }
        Card fav=new Card();fav.name="Favoritas";fav.sub="";fav.glyph="♥";fav.color="#503750";
        fav.click=()->open(PlayerActivity.class,"MODE","FAVORITES");grid.add(fav);
        Card off=new Card();off.name="Baixadas";off.sub="Offline";off.glyph="↓";off.color="#148A08";
        off.click=()->open(PlayerActivity.class,"MODE","LOCAL");grid.add(off);
        Card mus=new Card();mus.name="Músicas e pastas";mus.sub="";mus.glyph="▸";mus.color="#1E3264";
        mus.click=this::openLibrary;grid.add(mus);
        Card gen=new Card();gen.name="Gêneros";gen.sub="";gen.glyph="♫";gen.color="#E13300";
        gen.click=()->open(GenreActivity.class,null,null);grid.add(gen);
        renderGrid(grid.subList(0,Math.min(8,grid.size())));
        renderRecent();
        renderFolders();
        renderGenres();
    }
    private void renderGrid(List<Card> cards){
        LinearLayout box=findViewById(R.id.gridRecent);box.removeAllViews();
        for(int i=0;i<cards.size();i+=2){
            LinearLayout row=new LinearLayout(this);row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,Ui.dp(this,58));
            rp.bottomMargin=Ui.dp(this,8);row.setLayoutParams(rp);
            row.addView(gridCell(cards.get(i),i%2==0));
            if(i+1<cards.size())row.addView(gridCell(cards.get(i+1),false));
            else{View sp=new View(this);
                sp.setLayoutParams(new LinearLayout.LayoutParams(0,1,1));row.addView(sp);}
            box.addView(row);
        }
    }
    private View gridCell(Card c,boolean first){
        LinearLayout cell=new LinearLayout(this);cell.setGravity(Gravity.CENTER_VERTICAL);
        cell.setBackground(Ui.round("#2A2A2A",6,this));cell.setClickable(true);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.MATCH_PARENT,1);
        if(first)lp.rightMargin=Ui.dp(this,8);cell.setLayoutParams(lp);
        TextView cover=Ui.text(this,c.glyph,22,"#FFFFFF",true);cover.setGravity(Gravity.CENTER);
        cover.setBackground(Ui.round(c.color,4,this));
        cell.addView(cover,new LinearLayout.LayoutParams(Ui.dp(this,58),Ui.dp(this,58)));
        TextView name=Ui.text(this,c.name,13,"#FFFFFF",true);
        name.setMaxLines(2);name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        LinearLayout.LayoutParams np=new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1);
        np.leftMargin=Ui.dp(this,10);np.rightMargin=Ui.dp(this,6);cell.addView(name,np);
        cell.setOnClickListener(v->Anim.press(v,c.click));
        return cell;
    }
    private View bigCard(String name,String sub,String color,String glyph,Runnable click){
        LinearLayout card=new LinearLayout(this);card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(Ui.dp(this,150),LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.rightMargin=Ui.dp(this,14);card.setLayoutParams(lp);
        TextView cover=Ui.text(this,glyph,44,"#FFFFFF",true);cover.setGravity(Gravity.CENTER);
        cover.setBackground(Ui.round(color,8,this));
        card.addView(cover,new LinearLayout.LayoutParams(Ui.dp(this,150),Ui.dp(this,150)));
        TextView n=Ui.text(this,name,15,"#FFFFFF",true);
        n.setSingleLine(true);n.setEllipsize(android.text.TextUtils.TruncateAt.END);
        n.setPadding(0,Ui.dp(this,10),0,0);card.addView(n);
        if(sub!=null&&!sub.isEmpty()){
            TextView st=Ui.text(this,sub,13,"#B3B3B3",false);
            st.setSingleLine(true);st.setEllipsize(android.text.TextUtils.TruncateAt.END);card.addView(st);
        }
        card.setOnClickListener(v->Anim.press(v,click));
        return card;
    }
    private void renderRecent(){
        LinearLayout box=findViewById(R.id.recentList);box.removeAllViews();
        List<String[]> items=RecentStore.items(this);
        findViewById(R.id.txtRecentTitle).setVisibility(items.isEmpty()?View.GONE:View.VISIBLE);
        String[] colors={"#1E3264","#503750","#148A08","#7358FF","#BC5900"};
        int i=0;
        for(String[] it:items){
            final String mode=it[2];
            box.addView(bigCard(it[0],it[1],colors[i++%colors.length],"♪",
                ()->open(PlayerActivity.class,"MODE",mode)));
        }
    }
    private void renderFolders(){
        LinearLayout box=findViewById(R.id.folderList);box.removeAllViews();
        Map<String,Track> folders=new LinkedHashMap<>();
        for(Track t:Ui.favorites(this))if(t.folder)folders.put(t.id,t);
        for(Track t:GenreStore.registry(this))if(t.folder)folders.put(t.id,t);
        if(folders.isEmpty()){
            box.addView(bigCard("Músicas e pastas","Abra suas pastas do Drive","#1E3264","▸",this::openLibrary));
            return;
        }
        for(Track t:folders.values()){
            String g=GenreStore.genre(this,t);
            box.addView(bigCard(t.displayName(),g!=null?"Pasta • "+g:"Pasta",
                Ui.genreColor(g),"▸",()->Ui.openFolder(this,t)));
        }
    }
    private void renderGenres(){
        LinearLayout box=findViewById(R.id.genreList);box.removeAllViews();
        Map<String,Integer> counts=new LinkedHashMap<>();
        for(Track t:GenreStore.registry(this))
            if(t.genre!=null)counts.merge(t.genre,1,Integer::sum);
        List<String> genres=new ArrayList<>(counts.keySet());
        for(String g:new String[]{"Forró","Sertanejo","Rock","Rap / Hip Hop","Gospel","MPB"})
            if(!genres.contains(g))genres.add(g);
        for(String g:genres){
            Integer n=counts.get(g);
            box.addView(bigCard(g,n==null?"Explorar":n+" item(ns)",Ui.genreColor(g),"♫",()->{
                Intent i=new Intent(this,GenreActivity.class);i.putExtra("GENRE",g);startActivity(i);
            }));
        }
    }
}
