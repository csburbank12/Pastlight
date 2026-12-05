package com.chrisburbank.pastlight;

import android.content.ClipData;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.provider.MediaStore;
import android.util.Base64;
import androidx.core.content.FileProvider;
import com.getcapacitor.JSObject;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;

/**
 * Native features the game asks for from JavaScript with Capacitor.nativePromise('Pastlight', method, options).
 * Same name and methods as the iPhone plugin, so www/index.html works on both.
 */
@CapacitorPlugin(name = "Pastlight")
public class PastlightPlugin extends Plugin {

    /** A short vibration. style: light, soft, selection, medium, rigid, heavy, success, warning, error. */
    @PluginMethod
    public void haptic(PluginCall call) {
        String style = call.getString("style", "light");
        try {
            Vibrator vibrator = vibrator();
            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= 29) {
                    int effect;
                    switch (style) {
                        case "heavy":
                        case "error":
                            effect = VibrationEffect.EFFECT_HEAVY_CLICK;
                            break;
                        case "medium":
                        case "rigid":
                            effect = VibrationEffect.EFFECT_CLICK;
                            break;
                        case "success":
                        case "warning":
                            effect = VibrationEffect.EFFECT_DOUBLE_CLICK;
                            break;
                        default:
                            effect = VibrationEffect.EFFECT_TICK;
                    }
                    vibrator.vibrate(VibrationEffect.createPredefined(effect));
                } else {
                    long ms = ("heavy".equals(style) || "error".equals(style)) ? 30 : ("light".equals(style) || "soft".equals(style) || "selection".equals(style)) ? 8 : 18;
                    vibrator.vibrate(VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE));
                }
            }
        } catch (Exception ignored) {
            // Vibration is a nice extra; never fail the game over it.
        }
        call.resolve();
    }

    /** Opens Android's share menu with text and, optionally, a print (a data: URL of a JPEG). */
    @PluginMethod
    public void share(PluginCall call) {
        String text = call.getString("text", "");
        String image = call.getString("image", "");
        try {
            Intent send = new Intent(Intent.ACTION_SEND);
            if (image != null && !image.isEmpty()) {
                File dir = new File(getContext().getCacheDir(), "prints");
                if (!dir.exists() && !dir.mkdirs()) throw new Exception("Could not make a folder for the print");
                File file = new File(dir, "pastlight-print.jpg");
                try (FileOutputStream out = new FileOutputStream(file)) {
                    out.write(decode(image));
                }
                Uri uri = FileProvider.getUriForFile(getContext(), getContext().getPackageName() + ".fileprovider", file);
                send.setType("image/jpeg");
                send.putExtra(Intent.EXTRA_STREAM, uri);
                send.setClipData(ClipData.newRawUri("Pastlight print", uri));
                send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } else {
                send.setType("text/plain");
            }
            if (text != null && !text.isEmpty()) send.putExtra(Intent.EXTRA_TEXT, text);
            Intent chooser = Intent.createChooser(send, null);
            getActivity().runOnUiThread(() -> getActivity().startActivity(chooser));
            JSObject result = new JSObject();
            result.put("completed", true);
            call.resolve(result);
        } catch (Exception e) {
            call.reject("Could not open the share menu", e);
        }
    }

    /** Saves a print to the phone's photos, in a Pastlight album. Android 10 and later; older phones get the share menu instead. */
    @PluginMethod
    public void saveImage(PluginCall call) {
        String image = call.getString("image", "");
        if (image == null || image.isEmpty()) {
            call.reject("No image to save");
            return;
        }
        if (Build.VERSION.SDK_INT < 29) {
            call.reject("Saving to photos needs Android 10 or later");
            return;
        }
        ContentResolver resolver = getContext().getContentResolver();
        Uri item = null;
        try {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME, "Pastlight-" + System.currentTimeMillis() + ".jpg");
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            values.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/Pastlight");
            values.put(MediaStore.Images.Media.IS_PENDING, 1);
            item = resolver.insert(MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY), values);
            if (item == null) throw new Exception("Photos did not accept the print");
            try (OutputStream out = resolver.openOutputStream(item)) {
                if (out == null) throw new Exception("Photos did not accept the print");
                out.write(decode(image));
            }
            values.clear();
            values.put(MediaStore.Images.Media.IS_PENDING, 0);
            resolver.update(item, values, null, null);
            JSObject result = new JSObject();
            result.put("saved", true);
            call.resolve(result);
        } catch (Exception e) {
            if (item != null) {
                try {
                    resolver.delete(item, null, null);
                } catch (Exception ignored) {
                    // nothing more to clean up
                }
            }
            call.reject("Could not save the print", e);
        }
    }

    /** Sends the app to the background, like pressing Home. Used when Back is pressed on the main menu. */
    @PluginMethod
    public void minimize(PluginCall call) {
        getActivity().runOnUiThread(() -> getActivity().moveTaskToBack(true));
        call.resolve();
    }

    private Vibrator vibrator() {
        Context context = getContext();
        if (Build.VERSION.SDK_INT >= 31) {
            VibratorManager manager = (VibratorManager) context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
            return manager != null ? manager.getDefaultVibrator() : null;
        }
        return (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
    }

    private static byte[] decode(String data) {
        int comma = data.indexOf(',');
        return Base64.decode(comma >= 0 ? data.substring(comma + 1) : data, Base64.DEFAULT);
    }
}
