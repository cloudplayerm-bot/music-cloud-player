package com.easyconsultoria.musiccloudplayer;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.text.InputType;
import android.util.Patterns;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * Pedido de acesso: quem ainda não é testador liberado informa nome + e-mail e o
 * pedido chega por e-mail ao dono do app (Apps Script), que libera o e-mail no
 * Google Cloud. O último pedido fica salvo para não duplicar sem querer.
 */
public class AccessRequest {
    public static final String ENDPOINT =
        "https://script.google.com/macros/s/AKfycby1_MGiyIvcBYCT4Wzm0nSGwL5AnR6kMYJZE6ozEG-ZJMIBYgG9pj4lMqUgJrl7IaFfgQ/exec";
    private static final long DUPLICATE_WINDOW_MS = 12L * 60 * 60 * 1000; // 12h

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("access_request", Context.MODE_PRIVATE);
    }
    public static String lastName(Context c) { return prefs(c).getString("last_name", ""); }
    public static String lastEmail(Context c) { return prefs(c).getString("last_email", ""); }
    public static long lastTime(Context c) { return prefs(c).getLong("last_time", 0); }

    private static int dp(Activity a, int v) {
        return Math.round(v * a.getResources().getDisplayMetrics().density);
    }

    public static void showDialog(final Activity act) {
        final int pad = dp(act, 22);
        LinearLayout box = new LinearLayout(act);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, dp(act, 6), pad, 0);

        TextView intro = new TextView(act);
        intro.setText("Informe seu nome e o e-mail da conta Google que você quer usar. "
            + "O pedido chega para liberação e depois é só tentar entrar de novo.");
        intro.setTextColor(Color.parseColor("#B3B3B3"));
        intro.setTextSize(14);
        box.addView(intro);

        final EditText edtName = field(act, "Seu nome", InputType.TYPE_CLASS_TEXT
            | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        final EditText edtEmail = field(act, "E-mail da conta Google", InputType.TYPE_CLASS_TEXT
            | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        box.addView(edtName);
        box.addView(edtEmail);

        // Pré-preenche com o que já se sabe: último pedido, conta conectada ou perfil.
        String preName = firstNonEmpty(lastName(act), ProfileStore.accountName(act), ProfileStore.name(act));
        String preEmail = firstNonEmpty(lastEmail(act), ProfileStore.accountEmail(act));
        if (!preName.isEmpty()) edtName.setText(preName);
        if (!preEmail.isEmpty()) edtEmail.setText(preEmail);

        final LinearLayout sendingRow = new LinearLayout(act);
        sendingRow.setOrientation(LinearLayout.HORIZONTAL);
        sendingRow.setGravity(android.view.Gravity.CENTER_VERTICAL);
        sendingRow.setPadding(0, dp(act, 14), 0, 0);
        sendingRow.setVisibility(View.GONE);
        ProgressBar spin = new ProgressBar(act);
        spin.setLayoutParams(new LinearLayout.LayoutParams(dp(act, 22), dp(act, 22)));
        TextView sendingTxt = new TextView(act);
        sendingTxt.setText("  Enviando pedido…");
        sendingTxt.setTextColor(Color.parseColor("#B3B3B3"));
        sendingTxt.setTextSize(14);
        sendingRow.addView(spin);
        sendingRow.addView(sendingTxt);
        box.addView(sendingRow);

        final TextView status = new TextView(act);
        status.setTextSize(14);
        status.setPadding(0, dp(act, 14), 0, 0);
        status.setVisibility(View.GONE);
        box.addView(status);

        final AlertDialog dialog = new AlertDialog.Builder(act)
            .setTitle("Pedir acesso")
            .setView(box)
            .setPositiveButton("Enviar pedido", null)
            .setNegativeButton("Cancelar", null)
            .create();
        dialog.setOnShowListener(d -> {
            final Button btnSend = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            final Button btnCancel = dialog.getButton(AlertDialog.BUTTON_NEGATIVE);
            btnSend.setTextColor(Color.parseColor("#1ED760"));
            btnSend.setTypeface(Typeface.DEFAULT_BOLD);
            btnCancel.setTextColor(Color.parseColor("#B3B3B3"));
            final boolean[] confirmDuplicate = {false};
            final boolean[] sent = {false};

            // Aviso de pedido recente com o mesmo e-mail já na abertura.
            long last = lastTime(act);
            if (last > 0 && System.currentTimeMillis() - last < DUPLICATE_WINDOW_MS
                    && !lastEmail(act).isEmpty()) {
                String when = new SimpleDateFormat("dd/MM 'às' HH:mm", Locale.getDefault())
                    .format(new Date(last));
                showStatus(status, "Você já pediu acesso com " + EmailMask.mask(lastEmail(act)) + " em " + when
                    + ". Se ainda não liberou, aguarde um pouco e tente entrar de novo. "
                    + "Para mandar outro pedido, toque em Enviar mesmo assim.", "#FFC107");
                confirmDuplicate[0] = true;
                btnSend.setText("Enviar mesmo assim");
            }

            btnSend.setOnClickListener(v -> {
                if (sent[0]) { dialog.dismiss(); return; }
                final String nome = edtName.getText().toString().trim();
                final String email = edtEmail.getText().toString().trim().toLowerCase(Locale.ROOT);
                if (nome.isEmpty()) {
                    edtName.setError("Informe seu nome");
                    edtName.requestFocus();
                    return;
                }
                if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                    edtEmail.setError("E-mail inválido");
                    edtEmail.requestFocus();
                    return;
                }
                long lt = lastTime(act);
                if (!confirmDuplicate[0] && email.equalsIgnoreCase(lastEmail(act))
                        && lt > 0 && System.currentTimeMillis() - lt < DUPLICATE_WINDOW_MS) {
                    String when = new SimpleDateFormat("dd/MM 'às' HH:mm", Locale.getDefault())
                        .format(new Date(lt));
                    showStatus(status, "Você já pediu acesso com este e-mail em " + when
                        + ". Toque em Enviar mesmo assim só se quiser mandar de novo.", "#FFC107");
                    confirmDuplicate[0] = true;
                    btnSend.setText("Enviar mesmo assim");
                    return;
                }
                // Enviando…
                status.setVisibility(View.GONE);
                sendingRow.setVisibility(View.VISIBLE);
                btnSend.setEnabled(false);
                btnCancel.setEnabled(false);
                edtName.setEnabled(false);
                edtEmail.setEnabled(false);
                new Thread(() -> {
                    boolean ok = send(nome, email);
                    act.runOnUiThread(() -> {
                        if (act.isFinishing() || act.isDestroyed()) return;
                        sendingRow.setVisibility(View.GONE);
                        btnCancel.setEnabled(true);
                        if (ok) {
                            sent[0] = true;
                            prefs(act).edit().putString("last_name", nome)
                                .putString("last_email", email)
                                .putLong("last_time", System.currentTimeMillis()).apply();
                            showStatus(status, "✓ Pedido enviado! Você será liberado em breve, "
                                + "tente entrar de novo depois.", "#1ED760");
                            btnSend.setEnabled(true);
                            btnSend.setText("Fechar");
                            btnCancel.setVisibility(View.GONE);
                            Toast.makeText(act, "Pedido de acesso enviado!", Toast.LENGTH_LONG).show();
                        } else {
                            edtName.setEnabled(true);
                            edtEmail.setEnabled(true);
                            showStatus(status, "Não consegui enviar o pedido. Confira a internet "
                                + "e toque em Tentar de novo.", "#FF5252");
                            btnSend.setEnabled(true);
                            btnSend.setText("Tentar de novo");
                        }
                    });
                }).start();
            });
        });
        dialog.show();
    }

    private static EditText field(Activity act, String hint, int inputType) {
        EditText e = new EditText(act);
        e.setHint(hint);
        e.setHintTextColor(Color.parseColor("#727272"));
        e.setTextColor(Color.WHITE);
        e.setTextSize(15);
        e.setInputType(inputType);
        e.setBackgroundResource(R.drawable.bg_input);
        e.setPadding(dp(act, 16), dp(act, 14), dp(act, 16), dp(act, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(act, 12);
        e.setLayoutParams(lp);
        e.setSingleLine(true);
        return e;
    }

    private static void showStatus(TextView status, String msg, String color) {
        status.setText(msg);
        status.setTextColor(Color.parseColor(color));
        status.setVisibility(View.VISIBLE);
    }

    private static String firstNonEmpty(String... values) {
        for (String v : values) if (v != null && !v.trim().isEmpty()) return v.trim();
        return "";
    }

    /** POST nome+email ao endpoint, seguindo o redirect do Apps Script na mão. */
    static boolean send(String nome, String email) {
        String body;
        try {
            body = "nome=" + URLEncoder.encode(nome, "UTF-8")
                + "&email=" + URLEncoder.encode(email, "UTF-8");
        } catch (Exception e) { return false; }
        String url = ENDPOINT;
        boolean post = true;
        for (int hop = 0; hop < 6; hop++) {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(url).openConnection();
                conn.setInstanceFollowRedirects(false);
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(20000);
                conn.setRequestProperty("User-Agent", "MusicCloudPlayer");
                if (post) {
                    conn.setRequestMethod("POST");
                    conn.setDoOutput(true);
                    conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
                    byte[] data = body.getBytes(StandardCharsets.UTF_8);
                    conn.setFixedLengthStreamingMode(data.length);
                    try (OutputStream out = conn.getOutputStream()) { out.write(data); }
                } else {
                    conn.setRequestMethod("GET");
                }
                int code = conn.getResponseCode();
                if (code == 301 || code == 302 || code == 303) {
                    String loc = conn.getHeaderField("Location");
                    if (loc == null || loc.isEmpty()) return false;
                    url = loc;
                    post = false; // redirect do Apps Script: segue como GET
                    continue;
                }
                if (code == 307 || code == 308) {
                    String loc = conn.getHeaderField("Location");
                    if (loc == null || loc.isEmpty()) return false;
                    url = loc;
                    post = true;
                    continue;
                }
                if (code < 200 || code >= 300) return false;
                String resp = readAll(conn.getInputStream());
                return resp.replace(" ", "").contains("\"ok\":true");
            } catch (Exception e) {
                return false;
            } finally {
                if (conn != null) conn.disconnect();
            }
        }
        return false;
    }

    private static String readAll(InputStream in) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) sb.append(line);
        }
        return sb.toString();
    }
}
