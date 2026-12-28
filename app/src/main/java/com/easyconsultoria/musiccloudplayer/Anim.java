package com.easyconsultoria.musiccloudplayer;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
public class Anim {
    public static boolean enabled=true;
    public static void applySetting(android.content.Context c){enabled=ProfileStore.animations(c);}
    public static void stagger(View... views){ if(!enabled) return;
        for(int i=0;i<views.length;i++){
            View v=views[i]; if(v==null) continue;
            v.setAlpha(0f); v.setTranslationY(52f); v.setScaleX(0.97f); v.setScaleY(0.97f);
            v.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
                .setStartDelay(80L*i).setDuration(520)
                .setInterpolator(new DecelerateInterpolator()).start();
        }
    }
    public static void press(View v,Runnable action){ if(!enabled){ if(action!=null) action.run(); return; }
        v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(90)
            .withEndAction(()->{
                v.animate().scaleX(1f).scaleY(1f).setDuration(220)
                    .setInterpolator(new OvershootInterpolator(2.2f)).start();
                if(action!=null) action.run();
            }).start();
    }
    public static void pop(View v){ if(!enabled) return;
        v.animate().scaleX(1.35f).scaleY(1.35f).setDuration(130)
            .withEndAction(()->v.animate().scaleX(1f).scaleY(1f).setDuration(240)
                .setInterpolator(new OvershootInterpolator(3f)).start()).start();
    }
    public static void slideUpIn(View v){ if(!enabled){v.setVisibility(View.VISIBLE);return;}
        v.setVisibility(View.VISIBLE);
        v.setTranslationY(240f); v.setAlpha(0f);
        v.animate().translationY(0f).alpha(1f).setDuration(460)
            .setInterpolator(new DecelerateInterpolator()).start();
    }
    public static void slideDownOut(View v){
        v.animate().translationY(260f).alpha(0f).setDuration(320)
            .withEndAction(()->{v.setVisibility(View.GONE);v.setTranslationY(0f);v.setAlpha(1f);}).start();
    }
}
