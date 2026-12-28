package com.easyconsultoria.musiccloudplayer;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import java.io.File;
import java.util.Locale;
public class SettingsActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle s){
        super.onCreate(s); Anim.applySetting(this); setContentView(R.layout.activity_settings);
        MiniPlayer.attach(this);
        findViewById(R.id.btnBack).setOnClickListener(v->finish());
        findViewById(R.id.btnDriveConnect).setOnClickListener(v->connect(false));
        findViewById(R.id.btnDriveSwitch).setOnClickListener(v->
            DriveAuth.disconnect(this,()->runOnUiThread(()->connect(true))));
        findViewById(R.id.btnDriveDisconnect).setOnClickListener(v->
            new AlertDialog.Builder(this)
                .setTitle("Desconectar Google Drive?")
                .setMessage("Você continua ouvindo as músicas baixadas e os favoritos salvos. Para voltar às pastas da nuvem, conecte de novo.")
                .setPositiveButton("Desconectar",(d,w)->DriveAuth.disconnect(this,()->runOnUiThread(()->{
                    refresh(); Toast.makeText(this,"Google Drive desconectado",Toast.LENGTH_SHORT).show();
                })))
                .setNegativeButton("Cancelar",null).show());
        findViewById(R.id.btnDropboxSettings).setOnClickListener(v->
            Toast.makeText(this,"Dropbox chega em breve. Por enquanto, Google Drive e Offline.",Toast.LENGTH_LONG).show());
        findViewById(R.id.btnOfflineSettings).setOnClickListener(v->{
            Intent i=new Intent(this,PlayerActivity.class); i.putExtra("MODE","LOCAL");
            startActivity(i); overridePendingTransition(R.anim.slide_in_right,R.anim.slide_out_left);
        });
        Switch swAnim=findViewById(R.id.switchAnimations);
        Switch swWifi=findViewById(R.id.switchWifiOnly);
        Switch swPref=findViewById(R.id.switchPreferDownloaded);
        swAnim.setChecked(ProfileStore.animations(this));
        swWifi.setChecked(ProfileStore.wifiOnlyDownloads(this));
        swPref.setChecked(ProfileStore.preferDownloaded(this));
        swAnim.setOnCheckedChangeListener((b,checked)->{
            ProfileStore.settings(this).edit().putBoolean("animations",checked).apply();
            Anim.applySetting(this);
        });
        swWifi.setOnCheckedChangeListener((b,checked)->
            ProfileStore.settings(this).edit().putBoolean("wifi_only",checked).apply());
        swPref.setOnCheckedChangeListener((b,checked)->
            ProfileStore.settings(this).edit().putBoolean("prefer_downloaded",checked).apply());
        Switch swLyrics=findViewById(R.id.switchAutoLyrics);
        swLyrics.setChecked(ProfileStore.autoLyrics(this));
        swLyrics.setOnCheckedChangeListener((b,checked)->
            ProfileStore.settings(this).edit().putBoolean("auto_lyrics",checked).apply());
        findViewById(R.id.btnClearDownloads).setOnClickListener(v->confirmClear());
        findViewById(R.id.btnCheckUpdate).setOnClickListener(v->UpdateChecker.checkManual(this));
        refresh();
    }
    @Override protected void onResume(){super.onResume();refresh();UpdateChecker.resumePendingInstall(this);}
    private void connect(boolean forcePicker){
        Intent i=new Intent(this,CloudLoginActivity.class);
        i.putExtra("CLOUD","GOOGLE"); i.putExtra("FORCE_PICKER",forcePicker);
        startActivity(i); overridePendingTransition(R.anim.slide_in_right,R.anim.slide_out_left);
    }
    private File cacheDir(){return new File(getExternalFilesDir(null),"music_cache");}
    private long[] downloadsInfo(){
        long count=0,size=0; File[] files=cacheDir().listFiles();
        if(files!=null) for(File f:files){
            String n=f.getName().toLowerCase(Locale.ROOT);
            if(n.endsWith(".mp3")||n.endsWith(".m4a")||n.endsWith(".flac")||n.endsWith(".ogg")||n.endsWith(".wav")||n.endsWith(".aac")||n.endsWith(".opus")){
                count++; size+=f.length();
            }
        }
        return new long[]{count,size};
    }
    private void refresh(){
        String email=ProfileStore.accountEmail(this);
        boolean connected=DriveAuth.connected(this);
        if(connected) EmailMask.bind((TextView)findViewById(R.id.txtDriveStatus),"Conectado • ",email,"Conectado");
        else ((TextView)findViewById(R.id.txtDriveStatus)).setText("Não conectado");
        findViewById(R.id.btnDriveDisconnect).setVisibility(connected?View.VISIBLE:View.GONE);
        ((Button)findViewById(R.id.btnDriveConnect)).setText(connected?"Abrir pastas":"Conectar");
        long[] info=downloadsInfo();
        ((TextView)findViewById(R.id.txtStorage)).setText(
            info[0]+" música(s) baixada(s) • "+DriveApi.formatSize(info[1])+" no aparelho");
    }
    private void confirmClear(){
        long[] info=downloadsInfo();
        if(info[0]==0){Toast.makeText(this,"Nenhuma música baixada",Toast.LENGTH_SHORT).show();return;}
        new AlertDialog.Builder(this)
            .setTitle("Apagar músicas baixadas?")
            .setMessage("Vou apagar "+info[0]+" música(s) ("+DriveApi.formatSize(info[1])+") do aparelho. Elas continuam no seu Google Drive e podem ser baixadas de novo. Favoritos e letras são mantidos.")
            .setPositiveButton("Apagar",(d,w)->{
                File[] files=cacheDir().listFiles(); int deleted=0;
                if(files!=null) for(File f:files){
                    String n=f.getName().toLowerCase(Locale.ROOT);
                    if((n.endsWith(".mp3")||n.endsWith(".m4a")||n.endsWith(".flac")||n.endsWith(".ogg")||n.endsWith(".wav")||n.endsWith(".aac")||n.endsWith(".opus")||n.endsWith(".part"))&&f.delete()) deleted++;
                }
                refresh();
                Toast.makeText(this,deleted+" música(s) apagada(s) do aparelho",Toast.LENGTH_LONG).show();
            })
            .setNegativeButton("Cancelar",null).show();
    }
}
