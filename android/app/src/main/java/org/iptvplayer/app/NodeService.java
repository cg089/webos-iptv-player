package org.iptvplayer.app;

import android.content.Context;
import android.content.res.AssetManager;
import android.util.Log;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Entpackt den Node-Dienst aus den Assets und startet ihn einmal je Prozess. */
final class NodeService {
    static {
        System.loadLibrary("c++_shared");
        System.loadLibrary("node");
        System.loadLibrary("nodebridge");
    }

    private static boolean started;

    private static native int startNode(String[] args, String dataDir, String tmpDir);

    static synchronized void start(Context context) {
        if (started) return;
        started = true;
        final Context app = context.getApplicationContext();
        new Thread(null, () -> {
            try {
                // Code bei jedem Start neu entpacken; die Daten liegen getrennt und ueberstehen Updates
                File code = new File(app.getFilesDir(), "service");
                copyAssets(app.getAssets(), "service", code);
                File data = new File(app.getFilesDir(), "data");
                data.mkdirs();
                int rc = startNode(new String[]{"node", new File(code, "server.js").getAbsolutePath()},
                        data.getAbsolutePath(), app.getCacheDir().getAbsolutePath());
                Log.e("iptv-node", "Node beendet, Code " + rc);
            } catch (IOException e) {
                Log.e("iptv-node", "Dienst konnte nicht entpackt werden", e);
            }
        }, "node", 4 * 1024 * 1024).start();
    }

    private static void copyAssets(AssetManager am, String path, File target) throws IOException {
        String[] children = am.list(path);
        if (children != null && children.length > 0) {
            if (!target.isDirectory() && !target.mkdirs()) throw new IOException("mkdir " + target);
            for (String c : children) copyAssets(am, path + "/" + c, new File(target, c));
            return;
        }
        try (InputStream in = am.open(path); OutputStream out = new FileOutputStream(target)) {
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        }
    }
}
