package com.easyconsultoria.musiccloudplayer;
import android.app.Activity;
import android.content.Intent;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.view.*;
import android.widget.*;
import androidx.appcompat.app.AppCompatActivity;
import java.util.*;
/** Componentes do redesenho v2.8: barra inferior, chips e cards. */
public class Ui {
    public static int dp(Activity a,int v){return Math.round(v*a.getResources().getDisplayMetrics().density);}
    public static GradientDrawable round(String color,int radiusDp,Activity a){
        GradientDrawable d=new GradientDrawable(); d.setColor(Color.parseColor(color));
        d.setCornerRadius(dp(a,radiusDp)); return d;
    }
    public static TextView text(Activity a,String s,int sp,String color,boolean bold){
        TextView t=new TextView(a); t.setText(s); t.setTextSize(sp);
        t.setTextColor(Color.parseColor(color)); if(bold)t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }
    public static TextView chip(Activity a,String label,boolean active){
        TextView t=text(a,label,14,active?"#000000":"#FFFFFF",active);
        t.setBackground(round(active?"#1ED760":"#2A2A2A",20,a));
        t.setPadding(dp(a,16),dp(a,8),dp(a,16),dp(a,8)); t.setClickable(true);
        return t;
    }
    public static final String[] GENRE_COLORS={"#E13300","#7358FF","#1E3264","#E8115B","#148A08","#BC5900","#777777","#2D46B9","#8D67AB","#E1118B","#503750","#0D73EC"};
    public static String genreColor(String g){
        if(g==null)return "#535353";
        String n=GenreStore.norm(g);
        if(n.contains("forro"))return "#E13300";
        if(n.contains("sertanejo"))return "#BC5900";
        if(n.contains("rock"))return "#7358FF";
        if(n.contains("rap")||n.contains("hip"))return "#503750";
        if(n.contains("gospel"))return "#148A08";
        if(n.contains("mpb"))return "#1E3264";
        if(n.contains("pagode")||n.contains("samba"))return "#E8115B";
        if(n.contains("pop"))return "#E1118B";
        return GENRE_COLORS[Math.abs(g.hashCode())%GENRE_COLORS.length];
    }
    /** Barra inferior fixa: Início, Buscar, Sua Biblioteca, Criar. */
    public static void bottomNav(AppCompatActivity a,String active){
        View root=a.findViewById(android.R.id.content);
        if(!(root instanceof ViewGroup))return;
        ViewGroup content=(ViewGroup)root;
        if(content.getChildCount()==0)return;
        View page=content.getChildAt(0);
        if(!(page instanceof FrameLayout))return;
        FrameLayout frame=(FrameLayout)page;
        if(frame.findViewById(R.id.bottomNav)!=null)return;
        LinearLayout nav=new LinearLayout(a); nav.setId(R.id.bottomNav);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setBackgroundColor(Color.parseColor("#0A0A0A")); nav.setElevation(dp(a,16));
        String[] labels={"Início","Buscar","Sua Biblioteca","Criar"};
        int[] icons={R.drawable.ic_home,R.drawable.ic_search_white,R.drawable.ic_library,R.drawable.ic_plus};
        for(int idx=0;idx<labels.length;idx++){
            String[] it={"",labels[idx]};
            boolean on=it[1].equals(active);
            LinearLayout col=new LinearLayout(a); col.setOrientation(LinearLayout.VERTICAL);
            col.setGravity(Gravity.CENTER); col.setClickable(true); col.setPadding(0,dp(a,7),0,dp(a,7));
            ImageView icon=new ImageView(a); icon.setImageResource(icons[idx]);
            icon.setColorFilter(Color.parseColor(on?"#FFFFFF":"#B3B3B3"));
            TextView label=text(a,it[1],11,on?"#FFFFFF":"#B3B3B3",on); label.setGravity(Gravity.CENTER);
            col.addView(icon,new LinearLayout.LayoutParams(dp(a,26),dp(a,26))); col.addView(label);
            final String dest=it[1];
            col.setOnClickListener(v->{
                if(dest.equals(active))return;
                Class<?> cls="Início".equals(dest)?MainActivity.class:
                    "Buscar".equals(dest)?SearchActivity.class:
                    "Sua Biblioteca".equals(dest)?LibraryActivity.class:CreateActivity.class;
                Intent i=new Intent(a,cls);
                i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP);
                a.startActivity(i); a.overridePendingTransition(R.anim.fade_in,R.anim.fade_in);
            });
            nav.addView(col,new LinearLayout.LayoutParams(0,LinearLayout.LayoutParams.WRAP_CONTENT,1));
        }
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,FrameLayout.LayoutParams.WRAP_CONTENT,Gravity.BOTTOM);
        frame.addView(nav,lp);
        // miniplayer cinza arredondado logo acima da barra
        View mini=frame.findViewById(R.id.miniPlayer);
        if(mini!=null&&mini.getLayoutParams() instanceof FrameLayout.LayoutParams){
            FrameLayout.LayoutParams mp=(FrameLayout.LayoutParams)mini.getLayoutParams();
            mp.bottomMargin=dp(a,76); mp.leftMargin=dp(a,8); mp.rightMargin=dp(a,8);
            mini.setLayoutParams(mp);
        }
    }
    public static void openFolder(Activity a,Track t){
        String token=a.getSharedPreferences("cloud_prefs",Activity.MODE_PRIVATE).getString("drive_token",null);
        if(token==null||token.isEmpty()){
            Intent ci=new Intent(a,CloudLoginActivity.class); ci.putExtra("CLOUD","GOOGLE"); a.startActivity(ci); return;
        }
        Intent i=new Intent(a,PlayerActivity.class);
        i.putExtra("MODE","DRIVE"); i.putExtra("TOKEN",token);
        i.putExtra("FOLDER_ID",t.id); i.putExtra("FOLDER_NAME",t.name);
        a.startActivity(i); a.overridePendingTransition(R.anim.slide_in_right,R.anim.slide_out_left);
    }
    public static List<Track> favorites(Activity a){
        List<Track> out=new ArrayList<>();
        try{
            org.json.JSONArray arr=new org.json.JSONArray(
                a.getSharedPreferences("favorites",Activity.MODE_PRIVATE).getString("items","[]"));
            for(int i=0;i<arr.length();i++){
                org.json.JSONObject o=arr.optJSONObject(i); if(o==null)continue;
                Track t=new Track(o.optString("id"),o.optString("name"),o.optString("subtitle"),o.optString("uri"));
                t.folder=o.optBoolean("folder");
                if(t.folder||t.isPlayableAudio())out.add(t);
            }
        }catch(Exception ignored){}
        return out;
    }
}
