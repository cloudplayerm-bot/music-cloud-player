package com.easyconsultoria.musiccloudplayer;
import android.app.Activity;
import android.content.*;
import android.os.Bundle;
import android.view.View;
import android.widget.*;
import androidx.activity.result.*;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import com.google.android.gms.auth.api.identity.*;
import com.google.android.gms.common.api.ApiException;

/** Login nativo de um toque: escolhe a conta Google no aparelho e autoriza drive.readonly. */
public class CloudLoginActivity extends AppCompatActivity {
    private String cloudType="GOOGLE";
    private Button btnConnect;
    private View btnRequestAccess;
    private boolean busy=false;

    private final ActivityResultLauncher<IntentSenderRequest> authLauncher=
        registerForActivityResult(new ActivityResultContracts.StartIntentSenderForResult(), result->{
            busy=false; setBusyUi(false);
            if(result.getResultCode()!=Activity.RESULT_OK||result.getData()==null){
                Toast.makeText(this,"Login cancelado ou bloqueado",Toast.LENGTH_SHORT).show();
                showAccessHelp(); return;
            }
            try{
                AuthorizationResult r=DriveAuth.client(this).getAuthorizationResultFromIntent(result.getData());
                String token=r.getAccessToken();
                if(token!=null&&!token.isEmpty()) onTokenReceived(token);
                else { Toast.makeText(this,"Não recebi a permissão do Drive. Tente de novo.",Toast.LENGTH_LONG).show(); showAccessHelp(); }
            }catch(ApiException e){
                Toast.makeText(this,"Não foi possível conectar ("+e.getStatusCode()+"). Tente de novo.",Toast.LENGTH_LONG).show();
                showAccessHelp();
            }
        });

    @Override protected void onCreate(Bundle s){
        super.onCreate(s); setContentView(R.layout.activity_cloud_login);
        MiniPlayer.attach(this);
        String extra=getIntent().getStringExtra("CLOUD");
        if(extra!=null) cloudType=extra;
        findViewById(R.id.btnBack).setOnClickListener(v->finish());
        View card=findViewById(R.id.stepsCard);
        card.setAlpha(0f); card.setTranslationY(40f);
        card.animate().alpha(1f).translationY(0f).setDuration(500).setStartDelay(120).start();
        btnConnect=findViewById(R.id.btnConnect);
        if(!"GOOGLE".equals(cloudType)){
            ((TextView)findViewById(R.id.txtTitle)).setText("Dropbox");
            ((TextView)findViewById(R.id.txtSubtitle)).setText("A conexão com o Dropbox chega em breve. Por enquanto, use o Google Drive ou as músicas offline.");
            findViewById(R.id.stepsCard).setVisibility(View.GONE);
            findViewById(R.id.btnRequestAccess).setVisibility(View.GONE);
            btnConnect.setText("Entendi");
            btnConnect.setOnClickListener(v->finish());
            return;
        }
        findViewById(R.id.btnUseSaved).setVisibility(View.GONE);
        btnRequestAccess=findViewById(R.id.btnRequestAccess);
        btnRequestAccess.setOnClickListener(v->AccessRequest.showDialog(this));
        btnConnect.setOnClickListener(v->connect());
        if(getIntent().getBooleanExtra("FORCE_PICKER",false)){
            setBusyUi(false); connect(); return;
        }
        // Se já autorizou antes, entra direto sem mostrar tela nenhuma.
        setBusyUi(true);
        DriveAuth.silent(this, this::onTokenReceived, ()->runOnUiThread(()->setBusyUi(false)));
    }

    private void setBusyUi(boolean b){
        if(btnConnect==null) return;
        btnConnect.setEnabled(!b);
        btnConnect.setText(b?"Conectando…":"Conectar com Google");
    }

    private void connect(){
        if(busy) return; busy=true; setBusyUi(true);
        DriveAuth.client(this).authorize(DriveAuth.request())
            .addOnSuccessListener(r->{
                String token=r.getAccessToken();
                if(token!=null&&!token.isEmpty()&&!r.hasResolution()){
                    busy=false; onTokenReceived(token);
                }else if(r.hasResolution()&&r.getPendingIntent()!=null){
                    try{
                        authLauncher.launch(new IntentSenderRequest.Builder(r.getPendingIntent().getIntentSender()).build());
                    }catch(Exception e){
                        busy=false; setBusyUi(false);
                        Toast.makeText(this,"Não consegui abrir a escolha de conta. Tente de novo.",Toast.LENGTH_LONG).show();
                        showAccessHelp();
                    }
                }else{
                    busy=false; setBusyUi(false);
                    Toast.makeText(this,"Não recebi a permissão do Drive. Tente de novo.",Toast.LENGTH_LONG).show();
                    showAccessHelp();
                }
            })
            .addOnFailureListener(e->{
                busy=false; setBusyUi(false);
                Toast.makeText(this,"Não foi possível conectar. Confira se há uma conta Google no aparelho e tente de novo.",Toast.LENGTH_LONG).show();
                showAccessHelp();
            });
    }

    /** Login falhou/bloqueou (ex.: e-mail ainda não liberado): destaca o Pedir acesso. */
    private void showAccessHelp(){
        View help=findViewById(R.id.txtAccessHelp);
        if(help!=null&&help.getVisibility()!=View.VISIBLE){
            help.setVisibility(View.VISIBLE);
            help.setAlpha(0f); help.animate().alpha(1f).setDuration(350).start();
        }
        if(btnRequestAccess!=null){
            btnRequestAccess.animate().scaleX(1.04f).scaleY(1.04f).setDuration(180)
                .withEndAction(()->btnRequestAccess.animate().scaleX(1f).scaleY(1f).setDuration(180).start())
                .start();
        }
    }

    private void onTokenReceived(String token){
        DriveAuth.save(this,token);
        stopService(new Intent(this,MusicService.class));
        goPlayer(token);
    }
    private void goPlayer(String token){
        Intent i=new Intent(this,PlayerActivity.class);
        i.putExtra("MODE","DRIVE"); i.putExtra("TOKEN",token);
        startActivity(i); overridePendingTransition(R.anim.slide_in_right,R.anim.slide_out_left);
        finish();
    }
}
