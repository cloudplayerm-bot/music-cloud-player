package com.easyconsultoria.musiccloudplayer;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Verificação de atualização via GitHub Releases (sem token embutido).
 *
 * Consulta a release mais recente do repositório. Se o repositório estiver
 * privado (404 sem token) ou houver qualquer erro de rede, a checagem
 * automática falha em silêncio e a manual mostra uma mensagem clara.
 */
public final class UpdateChecker {
    private static final String LATEST_RELEASE_URL =
            "https://api.github.com/repos/cloudplayerm-bot/music-cloud-player/releases/latest";
    private static final String PREFS = "update_prefs";
    private static final String KEY_LAST_AUTO_CHECK = "last_auto_check_ms";
    private static final String KEY_PENDING_APK = "pending_apk_path";
    private static final String KEY_PENDING_SINCE = "pending_apk_since_ms";
    private static final long AUTO_CHECK_INTERVAL_MS = 24L * 60L * 60L * 1000L;
    private static final long PENDING_INSTALL_WINDOW_MS = 60L * 60L * 1000L;

    private static final String MSG_ERROR =
            "Não consegui verificar agora. Confira a internet e tente de novo.";
    private static final String MSG_UP_TO_DATE =
            "Você já está na versão mais recente.";

    private UpdateChecker() {}

    /** Checagem automática ao abrir o app: no máximo 1x/dia, falha em silêncio. */
    public static void checkAuto(Activity activity) {
        SharedPreferences prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long now = System.currentTimeMillis();
        long last = prefs.getLong(KEY_LAST_AUTO_CHECK, 0L);
        if (now - last < AUTO_CHECK_INTERVAL_MS) return;
        prefs.edit().putLong(KEY_LAST_AUTO_CHECK, now).apply();
        check(activity, false);
    }

    /** Checagem manual pelo botão "Verificar atualização". */
    public static void checkManual(Activity activity) {
        check(activity, true);
    }

    private static void check(Activity activity, boolean manual) {
        AlertDialog progress = null;
        if (manual) {
            progress = new AlertDialog.Builder(activity)
                    .setTitle("Verificar atualização")
                    .setMessage("Procurando a versão mais recente…")
                    .setCancelable(false)
                    .show();
        }
        final AlertDialog progressDialog = progress;
        new Thread(() -> {
            Release release = null;
            boolean failed = false;
            try {
                release = fetchLatestRelease();
            } catch (Exception e) {
                failed = true;
            }
            final Release result = release;
            final boolean error = failed;
            activity.runOnUiThread(() -> {
                if (progressDialog != null && progressDialog.isShowing()) progressDialog.dismiss();
                if (activity.isFinishing() || activity.isDestroyed()) return;
                if (error || result == null) {
                    if (manual) showMessage(activity, "Verificar atualização", MSG_ERROR);
                    return;
                }
                String current = currentVersionName(activity);
                if (compareVersions(result.version, current) > 0 && result.apkUrl != null) {
                    showUpdateDialog(activity, result);
                } else if (compareVersions(result.version, current) > 0) {
                    // Release nova sem APK anexado: nada para instalar.
                    if (manual) showMessage(activity, "Verificar atualização", MSG_ERROR);
                } else if (manual) {
                    showMessage(activity, "Verificar atualização", MSG_UP_TO_DATE);
                }
            });
        }).start();
    }

    private static class Release {
        String version;
        String notes;
        String apkUrl;
        String apkName;
    }

    private static Release fetchLatestRelease() throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(LATEST_RELEASE_URL).openConnection();
        conn.setConnectTimeout(10000);
        conn.setReadTimeout(15000);
        conn.setRequestProperty("Accept", "application/vnd.github+json");
        conn.setRequestProperty("User-Agent", "MusicCloudPlayer-Android");
        int code = conn.getResponseCode();
        if (code != HttpURLConnection.HTTP_OK) {
            conn.disconnect();
            throw new IllegalStateException("HTTP " + code);
        }
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(conn.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) sb.append(line);
        } finally {
            conn.disconnect();
        }
        JSONObject json = new JSONObject(sb.toString());
        Release release = new Release();
        release.version = stripLeadingV(json.optString("tag_name", ""));
        release.notes = json.optString("body", "").trim();
        JSONArray assets = json.optJSONArray("assets");
        if (assets != null) {
            for (int i = 0; i < assets.length(); i++) {
                JSONObject asset = assets.optJSONObject(i);
                if (asset == null) continue;
                String name = asset.optString("name", "");
                if (name.toLowerCase(Locale.ROOT).endsWith(".apk")) {
                    release.apkName = name;
                    release.apkUrl = asset.optString("browser_download_url", null);
                    break;
                }
            }
        }
        if (release.version.isEmpty()) throw new IllegalStateException("Release sem tag");
        return release;
    }

    private static String currentVersionName(Activity activity) {
        try {
            PackageInfo pi = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
            if (pi.versionName != null) return stripLeadingV(pi.versionName);
        } catch (Exception ignored) {}
        return "0";
    }

    private static String stripLeadingV(String version) {
        String v = version == null ? "" : version.trim();
        if (v.startsWith("v") || v.startsWith("V")) v = v.substring(1);
        return v;
    }

    /** Compara versões numéricas separadas por ponto (ex.: 2.10 > 2.9). */
    static int compareVersions(String a, String b) {
        String[] pa = a.split("\\.");
        String[] pb = b.split("\\.");
        int len = Math.max(pa.length, pb.length);
        for (int i = 0; i < len; i++) {
            int va = i < pa.length ? parsePart(pa[i]) : 0;
            int vb = i < pb.length ? parsePart(pb[i]) : 0;
            if (va != vb) return Integer.compare(va, vb);
        }
        return 0;
    }

    private static int parsePart(String part) {
        String digits = part.replaceAll("[^0-9].*$", "");
        if (digits.isEmpty()) return 0;
        try {
            return Integer.parseInt(digits);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static void showMessage(Activity activity, String title, String message) {
        new AlertDialog.Builder(activity)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show();
    }

    private static void showUpdateDialog(Activity activity, Release release) {
        String notes = release.notes.isEmpty()
                ? "Uma nova versão do Music Cloud Player está disponível."
                : release.notes;
        new AlertDialog.Builder(activity)
                .setTitle("Nova versão disponível: " + release.version)
                .setMessage(notes)
                .setPositiveButton("Baixar e instalar", (d, w) -> downloadAndInstall(activity, release))
                .setNegativeButton("Depois", null)
                .show();
    }

    private static void downloadAndInstall(Activity activity, Release release) {
        int pad = Ui.dp(activity, 24);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(pad, pad / 2, pad, pad / 2);
        ProgressBar bar = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        bar.setIndeterminate(true);
        TextView label = new TextView(activity);
        label.setText("Baixando a nova versão…");
        label.setPadding(0, Ui.dp(activity, 12), 0, 0);
        box.addView(bar);
        box.addView(label);
        AlertDialog progress = new AlertDialog.Builder(activity)
                .setTitle("Atualizando para a versão " + release.version)
                .setView(box)
                .setCancelable(false)
                .show();

        new Thread(() -> {
            File apk = null;
            boolean ok = false;
            try {
                apk = downloadApk(activity, release, percent -> activity.runOnUiThread(() -> {
                    if (percent >= 0) {
                        bar.setIndeterminate(false);
                        bar.setProgress(percent);
                        label.setText("Baixando a nova versão… " + percent + "%");
                    }
                }));
                ok = apk != null && apk.length() > 0;
            } catch (Exception e) {
                ok = false;
            }
            final File downloaded = apk;
            final boolean success = ok;
            activity.runOnUiThread(() -> {
                if (progress.isShowing()) progress.dismiss();
                if (activity.isFinishing() || activity.isDestroyed()) return;
                if (!success) {
                    showMessage(activity, "Atualização",
                            "Não consegui baixar a atualização agora. Confira a internet e tente de novo.");
                    return;
                }
                installApk(activity, downloaded);
            });
        }).start();
    }

    private interface ProgressListener {
        void onProgress(int percent);
    }

    private static File downloadApk(Activity activity, Release release, ProgressListener listener)
            throws Exception {
        File dir = new File(activity.getCacheDir(), "updates");
        if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("Sem pasta de download");
        String name = release.apkName != null && !release.apkName.isEmpty()
                ? release.apkName : "MusicCloudPlayer-" + release.version + ".apk";
        // Nome do asset vem da release; mantém só o nome do arquivo, sem pastas.
        name = new File(name).getName();
        File target = new File(dir, name);
        File partial = new File(dir, name + ".part");

        HttpURLConnection conn = (HttpURLConnection) new URL(release.apkUrl).openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        conn.setInstanceFollowRedirects(true);
        conn.setRequestProperty("User-Agent", "MusicCloudPlayer-Android");
        int code = conn.getResponseCode();
        if (code != HttpURLConnection.HTTP_OK) {
            conn.disconnect();
            throw new IllegalStateException("HTTP " + code);
        }
        long total = conn.getContentLengthLong();
        long downloaded = 0;
        int lastPercent = -1;
        try (InputStream in = conn.getInputStream();
             FileOutputStream out = new FileOutputStream(partial)) {
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = in.read(buffer)) != -1) {
                out.write(buffer, 0, read);
                downloaded += read;
                if (total > 0) {
                    int percent = (int) (downloaded * 100 / total);
                    if (percent != lastPercent) {
                        lastPercent = percent;
                        listener.onProgress(percent);
                    }
                }
            }
        } finally {
            conn.disconnect();
        }
        if (total > 0 && downloaded != total) {
            partial.delete();
            throw new IllegalStateException("Download incompleto");
        }
        if (target.exists()) target.delete();
        if (!partial.renameTo(target)) {
            partial.delete();
            throw new IllegalStateException("Não foi possível salvar o APK");
        }
        return target;
    }

    private static void installApk(Activity activity, File apk) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && !activity.getPackageManager().canRequestPackageInstalls()) {
            // Guarda o APK baixado para abrir o instalador ao voltar das configurações.
            activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString(KEY_PENDING_APK, apk.getAbsolutePath())
                    .putLong(KEY_PENDING_SINCE, System.currentTimeMillis())
                    .apply();
            new AlertDialog.Builder(activity)
                    .setTitle("Permissão para instalar")
                    .setMessage("A atualização já foi baixada. Para instalar, o Android pede uma "
                            + "permissão: na tela que vai abrir, ative \"Permitir desta fonte\" "
                            + "(instalar apps desconhecidos) para o Music Cloud Player e volte "
                            + "para o app. A instalação continua de onde parou, sem baixar de novo.")
                    .setPositiveButton("Abrir configurações", (d, w) -> {
                        try {
                            Intent intent = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:" + activity.getPackageName()));
                            activity.startActivity(intent);
                        } catch (Exception e) {
                            Toast.makeText(activity,
                                    "Abra Ajustes do Android > Apps > Music Cloud Player > "
                                            + "Instalar apps desconhecidos e permita a instalação.",
                                    Toast.LENGTH_LONG).show();
                        }
                    })
                    .setNegativeButton("Agora não", null)
                    .show();
            return;
        }
        openInstaller(activity, apk);
    }

    /**
     * Ao voltar das configurações com a permissão concedida, abre o instalador
     * com o APK já baixado. Chamado no onResume das telas principais.
     */
    public static void resumePendingInstall(Activity activity) {
        SharedPreferences prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String path = prefs.getString(KEY_PENDING_APK, null);
        if (path == null) return;
        long since = prefs.getLong(KEY_PENDING_SINCE, 0L);
        File apk = new File(path);
        if (System.currentTimeMillis() - since > PENDING_INSTALL_WINDOW_MS || !apk.exists()) {
            prefs.edit().remove(KEY_PENDING_APK).remove(KEY_PENDING_SINCE).apply();
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                && !activity.getPackageManager().canRequestPackageInstalls()) {
            return; // Ainda sem permissão: espera, sem incomodar.
        }
        prefs.edit().remove(KEY_PENDING_APK).remove(KEY_PENDING_SINCE).apply();
        openInstaller(activity, apk);
    }

    private static void openInstaller(Activity activity, File apk) {
        try {
            Uri uri = FileProvider.getUriForFile(activity,
                    activity.getPackageName() + ".fileprovider", apk);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            activity.startActivity(intent);
        } catch (Exception e) {
            showMessage(activity, "Atualização",
                    "Baixei a atualização, mas não consegui abrir o instalador. "
                            + "Tente de novo em Ajustes > Verificar atualização.");
        }
    }
}
