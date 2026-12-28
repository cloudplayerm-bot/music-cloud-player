package com.easyconsultoria.musiccloudplayer;
import android.os.Handler;
import android.os.Looper;
import android.widget.TextView;

/** Mascara o e-mail da conta conectada: ex***@exemplo.com.
 *  Toque no texto revela o e-mail completo por 4 segundos e volta a mascarar. */
public class EmailMask {
    public static String mask(String email) {
        if (email == null) return "";
        String e = email.trim();
        int at = e.indexOf('@');
        if (at <= 0) return e.isEmpty() ? "" : e.substring(0, Math.min(2, e.length())) + "***";
        String local = e.substring(0, at);
        String domain = e.substring(at);
        if (local.length() >= 5)
            return local.substring(0, 2) + "***" + local.substring(local.length() - 2) + domain;
        return local.substring(0, 1) + "***" + domain;
    }

    /** Mostra prefix + e-mail mascarado (ou fallback sem e-mail). Toque revela por 4s. */
    public static void bind(TextView tv, String prefix, String email, String fallback) {
        if (tv == null) return;
        if (email == null || email.trim().isEmpty()) {
            tv.setText(fallback);
            tv.setOnClickListener(null);
            tv.setClickable(false);
            return;
        }
        final String full = email.trim();
        final String maskedText = prefix + mask(full) + "  👁";
        final String fullText = prefix + full + "  👁";
        final Handler handler = new Handler(Looper.getMainLooper());
        final boolean[] revealed = {false};
        final Runnable hide = () -> { revealed[0] = false; tv.setText(maskedText); };
        handler.removeCallbacksAndMessages(null);
        tv.setText(maskedText);
        tv.setContentDescription("E-mail da conta oculto. Toque para mostrar por alguns segundos.");
        tv.setOnClickListener(v -> {
            handler.removeCallbacks(hide);
            if (revealed[0]) {
                hide.run();
            } else {
                revealed[0] = true;
                tv.setText(fullText);
                handler.postDelayed(hide, 4000);
            }
        });
    }
}
