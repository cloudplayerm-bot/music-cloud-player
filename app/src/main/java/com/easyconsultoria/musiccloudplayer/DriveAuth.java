package com.easyconsultoria.musiccloudplayer;
import android.content.Context;
import com.google.android.gms.auth.api.identity.*;
import com.google.android.gms.common.api.Scope;
import java.util.Collections;
import java.util.function.Consumer;
/** Login nativo Google (AuthorizationClient): sem navegador, sem colar token. */
public class DriveAuth {
    public static final String SCOPE="https://www.googleapis.com/auth/drive.readonly";
    public static AuthorizationRequest request(){
        return AuthorizationRequest.builder()
            .setRequestedScopes(Collections.singletonList(new Scope(SCOPE)))
            .build();
    }
    public static AuthorizationClient client(Context c){ return Identity.getAuthorizationClient(c); }
    /** Reautorização silenciosa: só entrega token se já autorizado, sem abrir tela. */
    public static void silent(Context c, Consumer<String> ok, Runnable fail){
        try{
            client(c).authorize(request())
                .addOnSuccessListener(r->{
                    String t=r.getAccessToken();
                    if(t!=null&&!t.isEmpty()&&!r.hasResolution()) ok.accept(t); else fail.run();
                })
                .addOnFailureListener(e->fail.run());
        }catch(Exception e){ fail.run(); }
    }
    public static void save(Context c,String token){
        c.getSharedPreferences("cloud_prefs",Context.MODE_PRIVATE).edit().putString("drive_token",token).apply();
        new Thread(()->{
            try{
                String[] a=DriveApi.about(token);
                if(a!=null) c.getSharedPreferences("cloud_prefs",Context.MODE_PRIVATE).edit()
                    .putString("account_name",a[0]).putString("account_email",a[1]).apply();
            }catch(Exception ignored){}
        }).start();
    }
    public static String token(Context c){
        return c.getSharedPreferences("cloud_prefs",Context.MODE_PRIVATE).getString("drive_token",null);
    }
    public static boolean connected(Context c){String t=token(c);return t!=null&&!t.isEmpty();}
    public static void clear(Context c){
        c.getSharedPreferences("cloud_prefs",Context.MODE_PRIVATE).edit()
            .remove("drive_token").remove("account_name").remove("account_email").apply();
    }
    /** Desconecta e limpa a sessão Google para permitir trocar de conta. */
    public static void disconnect(Context c,Runnable done){
        clear(c);
        try{
            com.google.android.gms.auth.api.signin.GoogleSignInOptions opts=
                new com.google.android.gms.auth.api.signin.GoogleSignInOptions.Builder(
                    com.google.android.gms.auth.api.signin.GoogleSignInOptions.DEFAULT_SIGN_IN).build();
            com.google.android.gms.auth.api.signin.GoogleSignIn.getClient(c,opts)
                .signOut().addOnCompleteListener(t->{ if(done!=null) done.run(); });
        }catch(Exception e){ if(done!=null) done.run(); }
    }
}
