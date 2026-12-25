package org.openttd.dex;

import android.content.res.AssetManager;
import android.os.Bundle;
import org.libsdl.app.SDLActivity;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

public class MainActivity extends SDLActivity {
    private void copyAssets(String path, File destination) throws IOException {
        AssetManager assets = getAssets();
        String[] children = assets.list(path);
        if (children == null) throw new IOException("Cannot list asset " + path);
        if (children.length != 0) {
            if (!destination.isDirectory() && !destination.mkdirs()) {
                throw new IOException("Cannot create " + destination);
            }
            for (String child : children) {
                copyAssets(path + "/" + child, new File(destination, child));
            }
            return;
        }
        try (InputStream input = assets.open(path);
             OutputStream output = new FileOutputStream(destination)) {
            byte[] buffer = new byte[16384];
            int count;
            while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
        }
    }

    @Override
    protected void onCreate(Bundle state) {
        try {
            long updated = getPackageManager().getPackageInfo(getPackageName(), 0).lastUpdateTime;
            File bundled = new File(getFilesDir(), "bundled");
            if (!bundled.isDirectory() || getPreferences(MODE_PRIVATE).getLong("assetsUpdate", -1) != updated) {
                copyAssets("bundled", bundled);
                if (!getPreferences(MODE_PRIVATE).edit().putLong("assetsUpdate", updated).commit()) {
                    throw new IOException("Cannot record asset installation");
                }
            }
        } catch (Exception error) {
            throw new IllegalStateException("Cannot install OpenTTD data", error);
        }
        super.onCreate(state);
    }
}
