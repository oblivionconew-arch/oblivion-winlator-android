package com.winlator.cmod;

import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Intent;
import android.os.Environment;
import android.util.Log;

import com.winlator.cmod.container.Container;
import com.winlator.cmod.container.ContainerManager;
import com.winlator.cmod.contents.ContentProfile;
import com.winlator.cmod.contents.ContentsManager;
import com.winlator.cmod.core.DefaultVersion;
import com.winlator.cmod.core.FileUtils;
import com.winlator.cmod.core.WineInfo;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

public final class OblivionBootstrapManager {
    private static final String TAG = "OblivionBootstrap";
    private static final String CONTAINER_NAME = "Oblivion-CO 7032";
    private static final String CLIENT_ZIP_URL = "https://stream.oblivionco.com.br/downloads/oblivion_client_7032_android.zip";
    private static volatile boolean sLaunched = false;

    private OblivionBootstrapManager() {}

    public static void ensureAndLaunch(final MainActivity activity) {
        if (sLaunched || activity == null || activity.isFinishing()) return;
        sLaunched = true;

        final File clientDir = new File(activity.getFilesDir(), "OblivionCO");
        final File exeFile = new File(clientDir, "Oblivion.exe");

        if (exeFile.isFile()) {
            ensureContainerAndStart(activity, clientDir, null);
            return;
        }

        final ProgressDialog dlg = new ProgressDialog(activity);
        dlg.setTitle("Oblivion-CO 7032");
        dlg.setMessage("Preparando download do cliente oficial (486 MB)...");
        dlg.setCancelable(false);
        dlg.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
        dlg.setMax(100);
        dlg.setProgress(0);
        dlg.show();

        Executors.newSingleThreadExecutor().execute(() -> {
            File tmpZip = new File(activity.getCacheDir(), "oblivion_client_7032.zip");
            try {
                // 1. Download cliente zip
                downloadFile(CLIENT_ZIP_URL, tmpZip, (pct, mbDone, mbTotal) ->
                        activity.runOnUiThread(() -> {
                            dlg.setProgress(pct);
                            dlg.setMessage("Baixando Oblivion-CO 7032 (" + mbDone + " / " + mbTotal + " MB)...");
                        }));

                // 2. Extrair cliente
                activity.runOnUiThread(() -> {
                    dlg.setIndeterminate(true);
                    dlg.setMessage("Extraindo arquivos do jogo (aguarde)...");
                });
                if (!clientDir.exists()) clientDir.mkdirs();
                unzipFile(tmpZip, clientDir);
                // Remove zip temporario
                //noinspection ResultOfMethodCallIgnored
                tmpZip.delete();

                activity.runOnUiThread(() -> {
                    dlg.setMessage("Configurando ambiente grafico DirectX 8...");
                    ensureContainerAndStart(activity, clientDir, dlg);
                });
            } catch (Exception ex) {
                Log.e(TAG, "Erro no download/extracao do cliente", ex);
                //noinspection ResultOfMethodCallIgnored
                tmpZip.delete();
                sLaunched = false;
                activity.runOnUiThread(() -> {
                    try { dlg.dismiss(); } catch (Exception ignored) {}
                    new AlertDialog.Builder(activity)
                            .setTitle("Oblivion-CO 7032")
                            .setMessage("Nao foi possivel baixar o cliente do jogo:\n" + ex.getMessage() + "\n\nVerifique sua internet e tente novamente.")
                            .setPositiveButton("Tentar Novamente", (d, w) -> ensureAndLaunch(activity))
                            .setNegativeButton("Fechar", null)
                            .show();
                });
            }
        });
    }

    private static void ensureContainerAndStart(final MainActivity activity, final File clientDir, final ProgressDialog dlg) {
        final ContainerManager cm = new ContainerManager(activity);
        List<Container> containers = cm.getContainers();
        Container existing = null;
        for (Container c : containers) {
            if (CONTAINER_NAME.equals(c.getName())) {
                existing = c;
                break;
            }
        }

        if (existing != null) {
            launchGame(activity, existing, dlg);
            return;
        }

        try {
            ContentsManager contentsManager = new ContentsManager(activity);
            contentsManager.syncContents();

            String selectedWine = WineInfo.MAIN_WINE_VERSION.identifier();
            List<ContentProfile> wineProfiles = contentsManager.getProfiles(ContentProfile.ContentType.CONTENT_TYPE_WINE);
            if (wineProfiles != null && !wineProfiles.isEmpty()) {
                selectedWine = ContentsManager.getEntryName(wineProfiles.get(0));
            } else {
                List<ContentProfile> protonProfiles = contentsManager.getProfiles(ContentProfile.ContentType.CONTENT_TYPE_PROTON);
                if (protonProfiles != null && !protonProfiles.isEmpty()) {
                    selectedWine = ContentsManager.getEntryName(protonProfiles.get(0));
                }
            }
            Log.i(TAG, "Creating container with wineVersion=" + selectedWine);

            JSONObject data = new JSONObject();
            data.put("name", CONTAINER_NAME);
            data.put("screenSize", "1024x768");
            data.put("envVars", Container.DEFAULT_ENV_VARS);
            data.put("graphicsDriver", Container.DEFAULT_GRAPHICS_DRIVER);
            data.put("graphicsDriverConfig", Container.DEFAULT_GRAPHICSDRIVERCONFIG);
            data.put("dxwrapper", "wined3d");
            data.put("ddrawrapper", "wined3d");
            data.put("dxwrapperConfig", Container.DEFAULT_DXWRAPPERCONFIG);
            data.put("audioDriver", Container.DEFAULT_AUDIO_DRIVER);
            data.put("emulator", Container.DEFAULT_EMULATOR);
            data.put("wincomponents", Container.DEFAULT_WINCOMPONENTS);
            data.put("wineVersion", selectedWine);
            data.put("box64Version", DefaultVersion.BOX64);
            data.put("box64Preset", "COMPATIBILITY");
            data.put("fexcoreVersion", DefaultVersion.FEXCORE);
            data.put("wow64Mode", true);
            data.put("fullscreenStretched", true);
            data.put("startupSelection", Container.STARTUP_SELECTION_ESSENTIAL);
            String downloadsPath = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).getAbsolutePath();
            data.put("drives", "D:" + downloadsPath + "E:" + clientDir.getAbsolutePath());

            cm.createContainerAsync(data, contentsManager, container -> {
                if (container != null) {
                    launchGame(activity, container, dlg);
                } else {
                    sLaunched = false;
                    if (dlg != null) {
                        try { dlg.dismiss(); } catch (Exception ignored) {}
                    }
                    new AlertDialog.Builder(activity)
                            .setTitle("Oblivion-CO 7032")
                            .setMessage("Falha ao criar o ambiente do jogo. Reinicie o aplicativo.")
                            .setPositiveButton("OK", null)
                            .show();
                }
            });
        } catch (Exception ex) {
            Log.e(TAG, "Erro ao criar container", ex);
            sLaunched = false;
            if (dlg != null) {
                try { dlg.dismiss(); } catch (Exception ignored) {}
            }
        }
    }

    private static void launchGame(final MainActivity activity, final Container container, final ProgressDialog dlg) {
        try {
            File desktopDir = container.getDesktopDir();
            if (!desktopDir.exists()) desktopDir.mkdirs();

            File shortcutFile = new File(desktopDir, "Oblivion-CO 7032.desktop");
            String content =
                    "[Desktop Entry]\n" +
                    "Name=Oblivion-CO 7032\n" +
                    "Exec=env WINEPREFIX=\"/home/xuser/.wine\" wine \"E:\\\\Oblivion.exe\"\n" +
                    "Type=Application\n" +
                    "StartupNotify=true\n" +
                    "Path=E:\\\\\n" +
                    "\n[Extra Data]\n" +
                    "controlsProfile=Oblivion-CO 7032 (Conquer)\n";
            FileUtils.writeString(shortcutFile, content);

            if (dlg != null) {
                try { dlg.dismiss(); } catch (Exception ignored) {}
            }

            Intent intent = new Intent(activity, XServerDisplayActivity.class);
            intent.setAction(Intent.ACTION_VIEW);
            intent.putExtra("container_id", container.id);
            intent.putExtra("shortcut_path", shortcutFile.getPath());
            activity.startActivity(intent);
        } catch (Exception ex) {
            Log.e(TAG, "Erro ao iniciar Oblivion.exe", ex);
            sLaunched = false;
            if (dlg != null) {
                try { dlg.dismiss(); } catch (Exception ignored) {}
            }
        }
    }

    private interface DownloadProgress {
        void onProgress(int pct, long mbDone, long mbTotal);
    }

    private static void downloadFile(String urlStr, File dest, DownloadProgress cb) throws Exception {
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(60000);
        conn.setInstanceFollowRedirects(true);
        int code = conn.getResponseCode();
        if (code < 200 || code >= 300) {
            throw new Exception("HTTP " + code);
        }
        long total = conn.getContentLengthLong();
        if (total <= 0) total = 508940023L;

        try (InputStream in = new BufferedInputStream(conn.getInputStream(), 65536);
             FileOutputStream out = new FileOutputStream(dest)) {
            byte[] buf = new byte[65536];
            long done = 0;
            int lastPct = -1;
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
                done += n;
                int pct = (int) Math.min(100, (done * 100L) / total);
                if (pct != lastPct) {
                    lastPct = pct;
                    cb.onProgress(pct, done / (1024L * 1024L), total / (1024L * 1024L));
                }
            }
        } finally {
            conn.disconnect();
        }
    }

    private static void unzipFile(File zipFile, File targetDir) throws Exception {
        String canonicalDest = targetDir.getCanonicalPath() + File.separator;
        try (ZipInputStream zis = new ZipInputStream(new BufferedInputStream(new FileInputStream(zipFile), 65536))) {
            byte[] buf = new byte[65536];
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                File outFile = new File(targetDir, entry.getName());
                if (!outFile.getCanonicalPath().startsWith(canonicalDest)) {
                    throw new SecurityException("Zip slip bloqueado: " + entry.getName());
                }
                if (entry.isDirectory()) {
                    outFile.mkdirs();
                } else {
                    File parent = outFile.getParentFile();
                    if (parent != null && !parent.exists()) parent.mkdirs();
                    try (FileOutputStream fos = new FileOutputStream(outFile)) {
                        int len;
                        while ((len = zis.read(buf)) > 0) {
                            fos.write(buf, 0, len);
                        }
                    }
                }
                zis.closeEntry();
            }
        }
    }
}
