package codeworld.android;

import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;
import codeworld.gdx.FileExport;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * Android file export (spec 9.6 S21): workshop files go to Downloads via MediaStore
 * (API 29+) or the app's external files with a share sheet below that. File names keep
 * the {@code P01_} prefix so several puzzles never collide.
 */
public final class AndroidFileExport implements FileExport {

    private final Context context;

    public AndroidFileExport(Context context) {
        this.context = context.getApplicationContext();
    }

    @Override
    public void saveText(String relativePath, String content) {
        String name = relativePath.replace('/', '_');
        byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
        if (Build.VERSION.SDK_INT >= 29) {
            ContentValues values = new ContentValues();
            values.put(MediaStore.Downloads.DISPLAY_NAME, name);
            values.put(MediaStore.Downloads.MIME_TYPE, "text/plain");
            values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/Stepholm");
            ContentResolver resolver = context.getContentResolver();
            Uri uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
            if (uri == null) {
                throw new IllegalStateException("Downloads insert failed for " + name);
            }
            try (OutputStream out = resolver.openOutputStream(uri)) {
                if (out == null) {
                    throw new IllegalStateException("Cannot open " + uri);
                }
                out.write(bytes);
            } catch (IOException e) {
                throw new IllegalStateException("Cannot write " + name, e);
            }
            return;
        }
        File dir = new File(context.getExternalFilesDir(null), "Stepholm/puzzles");
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new IllegalStateException("Cannot create " + dir);
        }
        File target = new File(dir, name);
        try (FileOutputStream out = new FileOutputStream(target)) {
            out.write(bytes);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot write " + target, e);
        }
        Intent share = new Intent(Intent.ACTION_SEND);
        share.setType("text/plain");
        share.putExtra(Intent.EXTRA_STREAM, Uri.fromFile(target));
        share.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        context.startActivity(Intent.createChooser(share, name));
    }
}
