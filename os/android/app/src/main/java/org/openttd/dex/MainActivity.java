package org.openttd.dex;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.content.res.AssetManager;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.widget.Toast;
import org.libsdl.app.SDLActivity;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;

public class MainActivity extends SDLActivity {
    private static final int IMPORT_SAVES_REQUEST = 20308;
    private boolean importingShortcut;
    private boolean mouseShortcut;
    private boolean mouseSpeedUpShortcut;
    private boolean mouseSpeedDownShortcut;
    private boolean initialMouseCapturePending = true;
    private boolean initialMouseSpeedPending = true;
    private boolean initialMouseCaptureScheduled;
    private int initialMouseCaptureAttempts;

    private static native boolean queueMouseCaptureToggle();
    private static native boolean queueInitialMouseCapture();
    private static native boolean queueMouseSpeed(int halfSteps);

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
            File external = getExternalFilesDir(null);
            if (external == null) throw new IOException("Shared storage is unavailable");
            if (!getPreferences(MODE_PRIVATE).getBoolean("storageMigrated", false)) {
                GameStorage.copyExisting(new File(getFilesDir(), "openttd"), new File(external, "openttd"));
                if (!getPreferences(MODE_PRIVATE).edit().putBoolean("storageMigrated", true).commit()) {
                    throw new IOException("Cannot record storage migration");
                }
            }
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
        /* Physical keyboard only: prevent the IME from intercepting and duplicating keys. */
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM);
        scheduleInitialMouseCapture();
        if (!SDLActivity.mBrokenLibraries && !getPreferences(MODE_PRIVATE).getBoolean("importHintShown", false)) {
            Toast.makeText(this, R.string.import_hint, Toast.LENGTH_LONG).show();
            getPreferences(MODE_PRIVATE).edit().putBoolean("importHintShown", true).apply();
        }
    }

    @Override
    public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus) scheduleInitialMouseCapture();
        else {
            mouseSpeedUpShortcut = false;
            mouseSpeedDownShortcut = false;
        }
    }

    private void scheduleInitialMouseCapture() {
        if (SDLActivity.mBrokenLibraries || (!initialMouseCapturePending && !initialMouseSpeedPending) || initialMouseCaptureScheduled ||
                isFinishing() || isDestroyed() || !hasWindowFocus()) return;
        initialMouseCaptureScheduled = true;
        getWindow().getDecorView().postDelayed(this::attemptInitialMouseCapture, 500);
    }

    private void attemptInitialMouseCapture() {
        initialMouseCaptureScheduled = false;
        if ((!initialMouseCapturePending && !initialMouseSpeedPending) || isFinishing() || isDestroyed() || !hasWindowFocus()) return;
        if (initialMouseCapturePending && SDLActivity.getContentView() != null && SDLActivity.getContentView().hasPointerCapture()) {
            initialMouseCapturePending = false;
        }
        if (++initialMouseCaptureAttempts > 60) {
            initialMouseCapturePending = false;
            initialMouseSpeedPending = false;
            Toast.makeText(this, R.string.mouse_capture_error, Toast.LENGTH_LONG).show();
            return;
        }
        if (initialMouseSpeedPending && queueMouseSpeed(getPreferences(MODE_PRIVATE).getInt("mouseSpeedHalfSteps", 6))) {
            initialMouseSpeedPending = false;
        }
        if (initialMouseCapturePending) queueInitialMouseCapture();
        scheduleInitialMouseCapture();
    }

    private void adjustMouseSpeed(int delta) {
        int speed = getPreferences(MODE_PRIVATE).getInt("mouseSpeedHalfSteps", 6);
        int next = Math.max(1, Math.min(16, speed + delta));
        if (!queueMouseSpeed(next)) {
            Toast.makeText(this, R.string.mouse_speed_error, Toast.LENGTH_LONG).show();
            return;
        }
        initialMouseSpeedPending = false;
        if (!getPreferences(MODE_PRIVATE).edit().putInt("mouseSpeedHalfSteps", next).commit()) {
            Toast.makeText(this, R.string.mouse_speed_save_error, Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, getString(R.string.mouse_speed, next / 2.0f), Toast.LENGTH_SHORT).show();
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        InputDevice device = event.getDevice();
        if (!SDLActivity.mBrokenLibraries && device != null && !device.isVirtual() &&
                device.getKeyboardType() == InputDevice.KEYBOARD_TYPE_ALPHABETIC) {
            if (event.getKeyCode() == KeyEvent.KEYCODE_I) {
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.isCtrlPressed() && event.isShiftPressed() &&
                        !event.isAltPressed() && !event.isMetaPressed()) {
                    if (event.getRepeatCount() == 0) {
                        importingShortcut = true;
                        chooseSaves();
                    }
                    return true;
                }
                if (event.getAction() == KeyEvent.ACTION_UP && importingShortcut) {
                    importingShortcut = false;
                    return true;
                }
            }
            if (event.getKeyCode() == KeyEvent.KEYCODE_M) {
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.isCtrlPressed() && event.isShiftPressed() &&
                        !event.isAltPressed() && !event.isMetaPressed()) {
                    if (event.getRepeatCount() == 0) {
                        mouseShortcut = true;
                        initialMouseCapturePending = false;
                        if (!queueMouseCaptureToggle()) {
                            Toast.makeText(this, R.string.mouse_capture_error, Toast.LENGTH_LONG).show();
                        } else {
                            SDLActivity.getContentView().postDelayed(() -> {
                                if (isFinishing() || isDestroyed() || SDLActivity.getContentView() == null) return;
                                int message = SDLActivity.getContentView().hasPointerCapture()
                                        ? R.string.mouse_capture_active : R.string.mouse_capture_inactive;
                                Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                            }, 500);
                        }
                    }
                    return true;
                }
                if (event.getAction() == KeyEvent.ACTION_UP && mouseShortcut) {
                    mouseShortcut = false;
                    return true;
                }
            }
            if (event.getKeyCode() == KeyEvent.KEYCODE_U || event.getKeyCode() == KeyEvent.KEYCODE_D) {
                boolean up = event.getKeyCode() == KeyEvent.KEYCODE_U;
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.getRepeatCount() > 0 &&
                        (up ? mouseSpeedUpShortcut : mouseSpeedDownShortcut)) return true;
                if (event.getAction() == KeyEvent.ACTION_DOWN && event.isCtrlPressed() && event.isShiftPressed() &&
                        !event.isAltPressed() && !event.isMetaPressed()) {
                    if (event.getRepeatCount() == 0) {
                        if (up) mouseSpeedUpShortcut = true;
                        else mouseSpeedDownShortcut = true;
                        adjustMouseSpeed(up ? 1 : -1);
                    }
                    return true;
                }
                if (event.getAction() == KeyEvent.ACTION_UP && (up ? mouseSpeedUpShortcut : mouseSpeedDownShortcut)) {
                    if (up) mouseSpeedUpShortcut = false;
                    else mouseSpeedDownShortcut = false;
                    return true;
                }
            }
            int keyCode = event.getKeyCode();
            if ((event.getAction() == KeyEvent.ACTION_DOWN || event.getAction() == KeyEvent.ACTION_UP) &&
                    keyCode != KeyEvent.KEYCODE_VOLUME_DOWN && keyCode != KeyEvent.KEYCODE_VOLUME_UP &&
                    keyCode != KeyEvent.KEYCODE_CAMERA && keyCode != KeyEvent.KEYCODE_ZOOM_IN &&
                    keyCode != KeyEvent.KEYCODE_ZOOM_OUT) {
                return SDLActivity.handleKeyEvent(null, keyCode, event, null);
            }
        }
        return super.dispatchKeyEvent(event);
    }

    private void chooseSaves() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        intent.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        try {
            startActivityForResult(Intent.createChooser(intent, getString(R.string.import_choose)), IMPORT_SAVES_REQUEST);
        } catch (ActivityNotFoundException error) {
            Toast.makeText(this, R.string.import_no_picker, Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == IMPORT_SAVES_REQUEST) importingShortcut = false;
        if (requestCode != IMPORT_SAVES_REQUEST || resultCode != Activity.RESULT_OK || data == null) return;

        ArrayList<Uri> selected = new ArrayList<>();
        ClipData clips = data.getClipData();
        if (clips != null) {
            for (int i = 0; i < clips.getItemCount(); i++) selected.add(clips.getItemAt(i).getUri());
        } else if (data.getData() != null) {
            selected.add(data.getData());
        }
        if (selected.isEmpty()) {
            Toast.makeText(this, R.string.import_none_selected, Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, R.string.import_in_progress, Toast.LENGTH_SHORT).show();
        new Thread(() -> importSaves(selected), "save-import").start();
    }

    private void importSaves(ArrayList<Uri> selected) {
        ArrayList<String> imported = new ArrayList<>();
        ArrayList<String> errors = new ArrayList<>();
        File external = getExternalFilesDir(null);
        if (external == null) {
            errors.add(getString(R.string.import_no_storage));
        } else {
            File personal = new File(external, "openttd");
            for (Uri uri : selected) {
                String name = uri.toString();
                try {
                    try (Cursor cursor = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
                        if (cursor == null || !cursor.moveToFirst() || cursor.isNull(0)) throw new IOException("Missing filename");
                        name = cursor.getString(0);
                    }
                    try (InputStream input = getContentResolver().openInputStream(uri)) {
                        if (input == null) throw new IOException("Cannot open file");
                        imported.add(GameFileImporter.importFile(input, name, personal));
                    }
                } catch (IOException | SecurityException | IllegalArgumentException error) {
                    errors.add(name + ": " + error.getMessage());
                }
            }
        }
        runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            String message = getString(R.string.import_result, imported.size());
            if (!imported.isEmpty()) message += "\n\n" + String.join("\n", imported);
            if (!errors.isEmpty()) message += "\n\n" + getString(R.string.import_errors) + "\n" + String.join("\n", errors);
            new AlertDialog.Builder(this).setTitle(R.string.import_title).setMessage(message)
                    .setPositiveButton(android.R.string.ok, null).show();
        });
    }
}
