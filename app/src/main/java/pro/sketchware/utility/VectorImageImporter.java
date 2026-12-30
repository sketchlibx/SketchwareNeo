package pro.sketchware.utility;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.util.Locale;

public class VectorImageImporter {

    private static final int TARGET_SIZE = 512;

    private VectorImageImporter() {
    }

    public static boolean isVector(String path) {
        String lower = path.toLowerCase(Locale.ROOT);
        return lower.endsWith(".svg") || lower.endsWith(".xml");
    }

    public static String asRaster(Context context, String path) {
        if (!isVector(path)) return path;
        File source = new File(path);
        Drawable drawable = DrawablePreview.create(context, source);
        if (drawable == null) return null;

        int width = drawable.getIntrinsicWidth() > 0 ? drawable.getIntrinsicWidth() : TARGET_SIZE;
        int height = drawable.getIntrinsicHeight() > 0 ? drawable.getIntrinsicHeight() : TARGET_SIZE;
        float scale = (float) TARGET_SIZE / Math.max(width, height);
        Bitmap bitmap = Bitmap.createBitmap(Math.max(1, Math.round(width * scale)),
                Math.max(1, Math.round(height * scale)), Bitmap.Config.ARGB_8888);
        drawable.setBounds(0, 0, bitmap.getWidth(), bitmap.getHeight());
        drawable.draw(new Canvas(bitmap));

        File folder = new File(context.getCacheDir(), "vector_images");
        if (!folder.isDirectory() && !folder.mkdirs()) return null;
        String name = source.getName().substring(0, source.getName().lastIndexOf('.'));
        File output = new File(folder, name + ".png");
        try (OutputStream stream = new FileOutputStream(output)) {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream);
            return output.getAbsolutePath();
        } catch (Exception e) {
            return null;
        }
    }
}
