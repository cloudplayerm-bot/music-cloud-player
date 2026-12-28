package com.easyconsultoria.musiccloudplayer;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import java.io.*;
public class ProfileActivity extends AppCompatActivity {
    private ImageView imgAvatar, imgAvatarIcon;
    private final ActivityResultLauncher<String> pickAvatar=
        registerForActivityResult(new ActivityResultContracts.GetContent(), uri->{
            if(uri==null) return;
            new Thread(()->{
                try{
                    try(InputStream in=getContentResolver().openInputStream(uri);
                        OutputStream out=new FileOutputStream(ProfileStore.avatarFile(this))){
                        byte[] buf=new byte[8192]; int n;
                        while(in!=null&&(n=in.read(buf))!=-1) out.write(buf,0,n);
                    }
                    runOnUiThread(()->{showAvatar();Toast.makeText(this,"Foto atualizada ✓",Toast.LENGTH_SHORT).show();});
                }catch(Exception e){
                    runOnUiThread(()->Toast.makeText(this,"Não consegui usar essa foto",Toast.LENGTH_LONG).show());
                }
            }).start();
        });
    @Override protected void onCreate(Bundle s){
        super.onCreate(s); Anim.applySetting(this); setContentView(R.layout.activity_profile);
        MiniPlayer.attach(this);
        findViewById(R.id.btnBack).setOnClickListener(v->finish());
        imgAvatar=findViewById(R.id.imgAvatar); imgAvatarIcon=findViewById(R.id.imgAvatarIcon);
        View wrap=findViewById(R.id.avatarWrap);
        wrap.setClipToOutline(true);
        wrap.setOnClickListener(v->Anim.press(v,()->pickAvatar.launch("image/*")));
        EditText editName=findViewById(R.id.editName), editBio=findViewById(R.id.editBio);
        editName.setText(ProfileStore.name(this));
        editBio.setText(ProfileStore.bio(this));
        findViewById(R.id.btnSaveProfile).setOnClickListener(v->Anim.press(v,()->{
            ProfileStore.prefs(this).edit()
                .putString("name",editName.getText().toString().trim())
                .putString("bio",editBio.getText().toString().trim()).apply();
            refreshTexts();
            Toast.makeText(this,"Perfil salvo ✓",Toast.LENGTH_SHORT).show();
        }));
        findViewById(R.id.btnSettings).setOnClickListener(v->open(SettingsActivity.class));
        findViewById(R.id.btnAbout).setOnClickListener(v->open(AboutActivity.class));
        Anim.stagger(findViewById(R.id.profileHead),findViewById(R.id.btnSettings),findViewById(R.id.btnAbout));
    }
    @Override protected void onResume(){super.onResume();refreshTexts();showAvatar();}
    private void refreshTexts(){
        ((TextView)findViewById(R.id.txtProfileName)).setText(ProfileStore.displayName(this));
        String email=ProfileStore.accountEmail(this);
        EmailMask.bind((TextView)findViewById(R.id.txtAccountEmail),"",email,
            DriveAuth.connected(this)?"Google Drive conectado":"Conta Google não conectada");
    }
    private void showAvatar(){
        Bitmap bmp=ProfileStore.avatar(this,300);
        if(bmp!=null){imgAvatar.setImageBitmap(bmp);imgAvatar.setVisibility(View.VISIBLE);imgAvatarIcon.setVisibility(View.GONE);}
        else{imgAvatar.setVisibility(View.GONE);imgAvatarIcon.setVisibility(View.VISIBLE);}
    }
    private void open(Class<?> cls){
        startActivity(new android.content.Intent(this,cls));
        overridePendingTransition(R.anim.slide_in_right,R.anim.slide_out_left);
    }
}
