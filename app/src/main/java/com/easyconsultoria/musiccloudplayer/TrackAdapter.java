package com.easyconsultoria.musiccloudplayer;
import android.graphics.*;
import android.graphics.Color;
import android.view.*;
import android.widget.*;
import androidx.recyclerview.widget.RecyclerView;
import java.util.*;
public class TrackAdapter extends RecyclerView.Adapter<TrackAdapter.Holder> {
    public interface Listener{void onClick(Track t); void onDownload(Track t); void onFavorite(Track t); void onGenre(Track t);}
    private final List<Track> all=new ArrayList<>(), shown=new ArrayList<>();
    private final Listener listener; private String playingId=null, filter="";
    public boolean showDownload=false;
    public final Set<String> favoriteIds=new HashSet<>();
    public void setFavoriteIds(Collection<String> ids){favoriteIds.clear();favoriteIds.addAll(ids);notifyDataSetChanged();}
    private final Map<String,Integer> downloadState=new HashMap<>(); //0 none 1 downloading 2 done
    private final Map<String,Integer> downloadProgress=new HashMap<>();
    private Bitmap folderCover=null;
    private final Map<String,Bitmap> trackCovers=new HashMap<>();
    public void setFolderCover(Bitmap b){folderCover=b;notifyDataSetChanged();}
    public void setTrackCover(String id,Bitmap b){ if(b!=null){trackCovers.put(id,b);notifyDataSetChanged();} }
    public void setDownloadState(String id,int state,int progress){
        downloadState.put(id,state); downloadProgress.put(id,progress); notifyDataSetChanged();
    }
    private final int[] albums={R.drawable.bg_album_1,R.drawable.bg_album_2,R.drawable.bg_album_3,R.drawable.bg_album_4,R.drawable.bg_album_5,R.drawable.bg_album_6};
    public TrackAdapter(Listener l){listener=l;}
    public void setTracks(List<Track> t){all.clear();all.addAll(t);applyFilter();}
    public void setFilter(String f){filter=f==null?"":f.toLowerCase(Locale.ROOT).trim();applyFilter();}
    private void applyFilter(){
        shown.clear();
        for(Track t:all) if(filter.isEmpty()||t.displayName().toLowerCase(Locale.ROOT).contains(filter)) shown.add(t);
        notifyDataSetChanged();
    }
    public int shownCount(){return shown.size();}
    public void setPlayingId(String id){playingId=id;notifyDataSetChanged();}
    @Override public Holder onCreateViewHolder(ViewGroup p,int v){
        View view=LayoutInflater.from(p.getContext()).inflate(R.layout.item_track,p,false);
        return new Holder(view);
    }
    @Override public void onBindViewHolder(Holder h,int pos){
        Track t=shown.get(pos);
        h.title.setText(t.displayName()); h.subtitle.setText(t.subtitle);
        boolean hasGenre=t.genre!=null&&!t.genre.isEmpty();
        h.genre.setText(hasGenre?"♪ "+t.genre+"  ✎":"+ Definir gênero");
        h.genre.setTextColor(hasGenre?Color.parseColor("#1ED760"):Color.BLACK);
        float density=h.itemView.getResources().getDisplayMetrics().density;
        android.graphics.drawable.GradientDrawable chip=new android.graphics.drawable.GradientDrawable();
        chip.setCornerRadius(20*density);
        chip.setColor(hasGenre?Color.parseColor("#1A2E22"):Color.parseColor("#1ED760"));
        if(hasGenre) chip.setStroke((int)(1*density),Color.parseColor("#1ED760"));
        h.genre.setBackground(chip);
        h.genre.setPadding((int)(10*density),(int)(4*density),(int)(10*density),(int)(4*density));
        h.genre.setOnClickListener(v->listener.onGenre(t));
        h.thumb.setBackgroundResource(t.folder?R.drawable.bg_album_3:albums[Math.abs(t.id.hashCode())%albums.length]);
        h.icon.setImageResource(t.folder?R.drawable.ic_folder:R.drawable.ic_music);
        Bitmap cover=trackCovers.get(t.id);
        if(cover==null&&!t.folder) cover=folderCover;
        if(cover!=null){ h.coverImg.setImageBitmap(cover); h.coverImg.setVisibility(View.VISIBLE); h.icon.setVisibility(View.GONE); }
        else { h.coverImg.setImageBitmap(null); h.coverImg.setVisibility(View.GONE); h.icon.setVisibility(View.VISIBLE); }
        h.thumb.setClipToOutline(true);
        boolean playing=t.id.equals(playingId);
        h.title.setTextColor(playing?Color.parseColor("#1ED760"):Color.WHITE);
        h.playing.setVisibility(playing?View.VISIBLE:View.GONE);
        int ds=downloadState.getOrDefault(t.id,0);
        h.download.setVisibility(showDownload?View.VISIBLE:View.GONE);
        if(ds==2){h.download.setText("✓");h.download.setTextColor(Color.parseColor("#1ED760"));}
        else if(ds==1){int pr=downloadProgress.getOrDefault(t.id,0);h.download.setText(pr>0?pr+"%":"…");h.download.setTextColor(Color.parseColor("#1ED760"));h.download.setTextSize(13);}
        else{h.download.setText("⬇");h.download.setTextColor(Color.parseColor("#B3B3B3"));h.download.setTextSize(20);}
        if(ds!=1) h.download.setTextSize(ds==2?20:20);
        boolean fav=favoriteIds.contains(t.id);
        h.favorite.setText(fav?"♥":"♡");
        h.favorite.setTextColor(fav?Color.parseColor("#1ED760"):Color.parseColor("#B3B3B3"));
        h.favorite.setOnClickListener(v->{
Anim.pop(v);
            listener.onFavorite(t);
        });
        h.download.setOnClickListener(v->listener.onDownload(t));
        h.itemView.setOnClickListener(v->{
            v.animate().scaleX(0.98f).scaleY(0.98f).setDuration(90).withEndAction(()->
                v.animate().scaleX(1f).scaleY(1f).setDuration(140).start()).start();
            listener.onClick(t);
        });
        h.itemView.setOnLongClickListener(v->{listener.onGenre(t);return true;});
    }
    @Override public int getItemCount(){return shown.size();}
    static class Holder extends RecyclerView.ViewHolder{
        TextView title,subtitle,playing,download,favorite,genre; View thumb; ImageView icon,coverImg;
        Holder(View v){super(v);title=v.findViewById(R.id.txtTrackTitle);subtitle=v.findViewById(R.id.txtTrackSubtitle);
            playing=v.findViewById(R.id.txtPlaying);thumb=v.findViewById(R.id.albumThumb);icon=v.findViewById(R.id.imgThumbIcon);coverImg=v.findViewById(R.id.imgCover);download=v.findViewById(R.id.btnDownload);favorite=v.findViewById(R.id.btnFavorite);genre=v.findViewById(R.id.txtGenre);}
    }
}
