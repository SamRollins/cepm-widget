package com.cepm.balance;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class AppUpdater {

    static final String REPO_SLUG = "SamRollins/cepm-widget";
    private static final String LATEST_RELEASE_URL =
            "https://api.github.com/repos/" + REPO_SLUG + "/releases/latest";
    private static final String RELEASES_URL =
            "https://api.github.com/repos/" + REPO_SLUG + "/releases?per_page=30";
    private static final String USER_AGENT = "cepm-balance-widget-android";
    private static final int CONNECT_TIMEOUT_MS = 12_000;
    private static final int READ_TIMEOUT_MS = 20_000;
    private static final int MAX_REDIRECTS = 5;

    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private AppUpdater() {}

    static final class ReleaseInfo {
        final String tagName;
        final String name;
        final String body;
        final String htmlUrl;
        final String apkName;
        final String apkUrl;
        final long apkSize;

        ReleaseInfo(String tagName, String name, String body, String htmlUrl,
                    String apkName, String apkUrl, long apkSize) {
            this.tagName = tagName;
            this.name = name;
            this.body = body;
            this.htmlUrl = htmlUrl;
            this.apkName = apkName;
            this.apkUrl = apkUrl;
            this.apkSize = apkSize;
        }
    }

    interface CheckCallback {
        void onResult(ReleaseInfo release, boolean updateAvailable);
        void onError(String message);
    }

    interface DownloadCallback {
        void onProgress(int percent, long downloadedBytes, long totalBytes);
        void onComplete(File apkFile);
        void onError(String message);
    }

    static String getInstalledVersionName(Context context) {
        try {
            PackageInfo info = context.getPackageManager()
                    .getPackageInfo(context.getPackageName(), 0);
            return info.versionName != null ? info.versionName : "1.0";
        } catch (Exception e) {
            return "1.0";
        }
    }

    static void checkForUpdate(Context context, CheckCallback callback) {
        String currentVersion = getInstalledVersionName(context);
        // La app estable solo mira versiones estables; una beta instalada también ve betas.
        boolean betaChannel = isBetaVersion(currentVersion);
        EXECUTOR.execute(() -> {
            HttpURLConnection conn = null;
            try {
                conn = openWithRedirects(betaChannel ? RELEASES_URL : LATEST_RELEASE_URL, true);
                int code = conn.getResponseCode();
                if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                    MAIN.post(() -> callback.onError("Aún no hay releases publicadas en GitHub."));
                    return;
                }
                if (code < 200 || code >= 300) {
                    MAIN.post(() -> callback.onError("GitHub respondió con código " + code + "."));
                    return;
                }

                String jsonText = readStream(conn.getInputStream());
                ReleaseInfo info;
                if (betaChannel) {
                    JSONArray releases = new JSONArray(jsonText);
                    ReleaseInfo best = null;
                    for (int i = 0; i < releases.length(); i++) {
                        JSONObject json = releases.optJSONObject(i);
                        if (json == null || json.optBoolean("draft", false)) continue;
                        ReleaseInfo candidate = parseRelease(json);
                        if (candidate.tagName.isEmpty()) continue;
                        if (best == null || isNewerVersion(candidate.tagName, best.tagName)) {
                            best = candidate;
                        }
                    }
                    if (best == null) {
                        MAIN.post(() -> callback.onError("Aún no hay releases publicadas en GitHub."));
                        return;
                    }
                    info = best;
                } else {
                    info = parseRelease(new JSONObject(jsonText));
                }
                boolean available = isNewerVersion(info.tagName, currentVersion);
                MAIN.post(() -> callback.onResult(info, available));
            } catch (Exception e) {
                String msg = e.getMessage() != null && !e.getMessage().isEmpty()
                        ? e.getMessage()
                        : "No se pudo verificar actualizaciones.";
                MAIN.post(() -> callback.onError(msg));
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    private static ReleaseInfo parseRelease(JSONObject json) {
        String tagName = json.optString("tag_name", "").trim();
        String name = json.optString("name", tagName).trim();
        String body = json.optString("body", "").trim();
        String htmlUrl = json.optString("html_url", "");

        String apkName = "";
        String apkUrl = "";
        long apkSize = -1L;

        JSONArray assets = json.optJSONArray("assets");
        if (assets != null) {
            for (int i = 0; i < assets.length(); i++) {
                JSONObject asset = assets.optJSONObject(i);
                if (asset == null) continue;
                String assetName = asset.optString("name", "");
                if (assetName.toLowerCase().endsWith(".apk")) {
                    apkName = assetName;
                    apkUrl = asset.optString("browser_download_url", "");
                    apkSize = asset.optLong("size", -1L);
                    break;
                }
            }
        }

        return new ReleaseInfo(tagName, name, body, htmlUrl, apkName, apkUrl, apkSize);
    }

    /**
     * Convierte las notas de la release (Markdown) en texto limpio para la app.
     */
    static String formatReleaseNotes(String body) {
        if (body == null) return "";
        String normalized = body.replace("\r\n", "\n").replace("\r", "\n");
        StringBuilder out = new StringBuilder();
        for (String line : normalized.split("\n", -1)) {
            String clean = line.trim();
            if (clean.startsWith(">")) {
                clean = clean.substring(1).trim();
            }
            clean = clean.replaceAll("^#{1,6}\\s+", "");
            clean = clean.replaceAll("^[-*+]\\s+", "\u2022 ");
            clean = clean.replace("**", "").replace("__", "").replace("`", "");
            out.append(clean).append('\n');
        }
        return out.toString().replaceAll("\n{3,}", "\n\n").trim();
    }

    static void downloadApk(Context context, ReleaseInfo release, DownloadCallback callback) {
        if (release.apkUrl == null || release.apkUrl.isEmpty()) {
            MAIN.post(() -> callback.onError("La release no incluye un archivo APK."));
            return;
        }
        Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            HttpURLConnection conn = null;
            try {
                File dir = ApkFileProvider.getUpdatesDir(appCtx);
                File[] oldFiles = dir.listFiles();
                if (oldFiles != null) {
                    for (File old : oldFiles) {
                        if (old.isFile()) {
                            //noinspection ResultOfMethodCallIgnored
                            old.delete();
                        }
                    }
                }

                String fileName = sanitizeApkName(release.apkName);
                File outFile = new File(dir, fileName);

                conn = openWithRedirects(release.apkUrl, false);
                int code = conn.getResponseCode();
                if (code < 200 || code >= 300) {
                    MAIN.post(() -> callback.onError("Error al descargar el APK (HTTP " + code + ")."));
                    return;
                }

                long total = conn.getContentLengthLong();
                if (total <= 0) {
                    total = release.apkSize;
                }

                final long totalBytes = total;
                long downloaded = 0L;
                int lastPercent = -1;

                try (InputStream in = new BufferedInputStream(conn.getInputStream());
                     FileOutputStream out = new FileOutputStream(outFile)) {
                    byte[] buffer = new byte[16 * 1024];
                    int read;
                    while ((read = in.read(buffer)) != -1) {
                        out.write(buffer, 0, read);
                        downloaded += read;
                        int percent = totalBytes > 0
                                ? (int) Math.min(100L, (downloaded * 100L) / totalBytes)
                                : -1;
                        if (percent != lastPercent || totalBytes <= 0) {
                            lastPercent = percent;
                            final int p = percent;
                            final long d = downloaded;
                            MAIN.post(() -> callback.onProgress(p, d, totalBytes));
                        }
                    }
                    out.flush();
                }

                if (outFile.length() == 0L) {
                    //noinspection ResultOfMethodCallIgnored
                    outFile.delete();
                    MAIN.post(() -> callback.onError("El archivo descargado está vacío."));
                    return;
                }

                MAIN.post(() -> callback.onComplete(outFile));
            } catch (Exception e) {
                String msg = e.getMessage() != null && !e.getMessage().isEmpty()
                        ? e.getMessage()
                        : "Error durante la descarga del APK.";
                MAIN.post(() -> callback.onError(msg));
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    /**
     * Lanza el instalador del sistema para el APK descargado.
     * @return true si se lanzó el instalador, false si falta el permiso de fuentes desconocidas.
     */
    static boolean installApk(Activity activity, File apkFile) {
        if (!activity.getPackageManager().canRequestPackageInstalls()) {
            Intent settingsIntent = new Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + activity.getPackageName()));
            activity.startActivity(settingsIntent);
            return false;
        }
        Uri apkUri = ApkFileProvider.getUriForFile(apkFile);
        Intent installIntent = new Intent(Intent.ACTION_VIEW);
        installIntent.setDataAndType(apkUri, "application/vnd.android.package-archive");
        installIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        activity.startActivity(installIntent);
        return true;
    }

    static boolean isNewerVersion(String remoteRaw, String localRaw) {
        boolean remoteBeta = isBetaVersion(remoteRaw);
        boolean localBeta = isBetaVersion(localRaw);
        List<Integer> remote = parseVersionParts(remoteRaw);
        List<Integer> local = parseVersionParts(localRaw);
        if (remote.isEmpty() || local.isEmpty()) {
            String r = stripPrefix(remoteRaw);
            String l = stripPrefix(localRaw);
            return !r.isEmpty() && !r.equalsIgnoreCase(l);
        }
        int max = Math.max(remote.size(), local.size());
        for (int i = 0; i < max; i++) {
            int r = i < remote.size() ? remote.get(i) : 0;
            int l = i < local.size() ? local.get(i) : 0;
            if (r != l) {
                return r > l;
            }
        }
        // Mismo número: una versión estable es más nueva que una beta.
        return localBeta && !remoteBeta;
    }

    static boolean isBetaVersion(String raw) {
        return raw != null && raw.toLowerCase(Locale.ROOT).contains("beta");
    }

    private static String stripPrefix(String v) {
        if (v == null) return "";
        String clean = v.trim();
        if (clean.startsWith("v") || clean.startsWith("V")) {
            clean = clean.substring(1);
        }
        return clean.trim();
    }

    private static List<Integer> parseVersionParts(String raw) {
        List<Integer> parts = new ArrayList<>();
        String clean = stripPrefix(raw);
        if (clean.isEmpty()) return parts;
        String[] tokens = clean.split("[^0-9]+");
        for (String token : tokens) {
            if (!token.isEmpty()) {
                try {
                    parts.add(Integer.parseInt(token));
                } catch (NumberFormatException ignored) {
                    return new ArrayList<>();
                }
            }
        }
        return parts;
    }

    private static String sanitizeApkName(String name) {
        if (name == null || name.trim().isEmpty()) {
            return "cepm-balance-update.apk";
        }
        String safe = name.trim().replaceAll("[^a-zA-Z0-9._-]", "_");
        if (!safe.toLowerCase().endsWith(".apk")) {
            safe = safe + ".apk";
        }
        return safe;
    }

    private static HttpURLConnection openWithRedirects(String urlStr, boolean isApi) throws Exception {
        String current = urlStr;
        for (int i = 0; i < MAX_REDIRECTS; i++) {
            URL url = new URL(current);
            HttpURLConnection conn = (HttpURLConnection) url.openConnection();
            conn.setInstanceFollowRedirects(false);
            conn.setConnectTimeout(CONNECT_TIMEOUT_MS);
            conn.setReadTimeout(READ_TIMEOUT_MS);
            conn.setRequestProperty("User-Agent", USER_AGENT);
            if (isApi) {
                conn.setRequestProperty("Accept", "application/vnd.github+json");
            }
            int code = conn.getResponseCode();
            if (code == HttpURLConnection.HTTP_MOVED_PERM
                    || code == HttpURLConnection.HTTP_MOVED_TEMP
                    || code == HttpURLConnection.HTTP_SEE_OTHER
                    || code == 307 || code == 308) {
                String location = conn.getHeaderField("Location");
                conn.disconnect();
                if (location == null || location.isEmpty()) {
                    throw new Exception("Redirección sin destino.");
                }
                current = new URL(url, location).toString();
                isApi = false;
                continue;
            }
            return conn;
        }
        throw new Exception("Demasiadas redirecciones.");
    }

    private static String readStream(InputStream in) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                sb.append(line).append('\n');
            }
        }
        return sb.toString();
    }
}
