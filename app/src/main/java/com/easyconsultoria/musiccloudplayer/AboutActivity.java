package com.easyconsultoria.musiccloudplayer;
import android.content.pm.PackageInfo;
import android.os.Bundle;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
public class AboutActivity extends AppCompatActivity {
    @Override protected void onCreate(Bundle s){
        super.onCreate(s); Anim.applySetting(this); setContentView(R.layout.activity_about);
        MiniPlayer.attach(this);
        findViewById(R.id.btnBack).setOnClickListener(v->finish());
        String version="2.9"; int code=20;
        try{
            PackageInfo pi=getPackageManager().getPackageInfo(getPackageName(),0);
            version=pi.versionName; code=(int)pi.getLongVersionCode();
        }catch(Exception ignored){}
        ((TextView)findViewById(R.id.txtVersion)).setText("Versão "+version+" ("+code+")");
        String email=ProfileStore.accountEmail(this);
        EmailMask.bind((TextView)findViewById(R.id.txtAboutAccount),"Conta: ",email,
            "Conta: "+(DriveAuth.connected(this)?"Google Drive conectado":"não conectada"));
        ((TextView)findViewById(R.id.txtPackage)).setText(getPackageName());
        findViewById(R.id.btnCheckUpdate).setOnClickListener(v->UpdateChecker.checkManual(this));
        Anim.stagger(findViewById(R.id.aboutHead));
    }
    @Override protected void onResume(){super.onResume();UpdateChecker.resumePendingInstall(this);}
}
