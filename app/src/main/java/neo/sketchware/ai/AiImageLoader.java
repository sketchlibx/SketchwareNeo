package neo.sketchware.ai;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.net.Uri;
import android.util.Base64;

import androidx.exifinterface.media.ExifInterface;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

/** Decodes a picked image, applies EXIF rotation, downscales it and encodes it as JPEG for AI requests. */
public final class AiImageLoader {
    public static final int MAX_IMAGES = 4;
    private static final int MAX_SIDE = 1280;
    private static final int MAX_BYTES = 3 * 1024 * 1024;

    private AiImageLoader() {}

    public static boolean isSupportedImage(String name, String mimeType) {
        if (mimeType != null && mimeType.startsWith("image/")) {
            return !"image/svg+xml".equals(mimeType) && !"image/gif".equals(mimeType);
        }
        String lower = name == null ? "" : name.toLowerCase(java.util.Locale.ROOT);
        return lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".webp");
    }

    public static AiImageAttachment load(Context context, Uri uri, String displayName) throws IOException {
        ContentResolver resolver = context.getContentResolver();
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = resolver.openInputStream(uri)) {
            if (in == null) throw new IOException("The image could not be opened.");
            BitmapFactory.decodeStream(in, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw new IOException("The selected file is not a readable image.");

        int sample = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2;
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        Bitmap decoded;
        try (InputStream in = resolver.openInputStream(uri)) {
            if (in == null) throw new IOException("The image could not be opened.");
            decoded = BitmapFactory.decodeStream(in, null, options);
        }
        if (decoded == null) throw new IOException("The selected file is not a readable image.");

        Bitmap oriented = applyOrientation(resolver, uri, decoded);
        Bitmap scaled = scaleDown(oriented);
        Bitmap flat = Bitmap.createBitmap(scaled.getWidth(), scaled.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(flat);
        canvas.drawColor(Color.WHITE);
        canvas.drawBitmap(scaled, 0, 0, null);

        byte[] bytes = null;
        for (int quality : new int[]{85, 70, 55}) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            flat.compress(Bitmap.CompressFormat.JPEG, quality, out);
            bytes = out.toByteArray();
            if (bytes.length <= MAX_BYTES) break;
        }
        if (decoded != oriented) decoded.recycle();
        if (oriented != scaled) oriented.recycle();
        scaled.recycle();
        flat.recycle();
        if (bytes == null || bytes.length > MAX_BYTES) throw new IOException("The image is too large to send.");
        return new AiImageAttachment(displayName, "image/jpeg", Base64.encodeToString(bytes, Base64.NO_WRAP));
    }

    private static Bitmap applyOrientation(ContentResolver resolver, Uri uri, Bitmap source) {
        int orientation = ExifInterface.ORIENTATION_NORMAL;
        try (InputStream in = resolver.openInputStream(uri)) {
            if (in != null) {
                orientation = new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            }
        } catch (IOException ignored) {
        }
        Matrix matrix = new Matrix();
        switch (orientation) {
            case ExifInterface.ORIENTATION_ROTATE_90: matrix.postRotate(90); break;
            case ExifInterface.ORIENTATION_ROTATE_180: matrix.postRotate(180); break;
            case ExifInterface.ORIENTATION_ROTATE_270: matrix.postRotate(270); break;
            case ExifInterface.ORIENTATION_FLIP_HORIZONTAL: matrix.postScale(-1, 1); break;
            case ExifInterface.ORIENTATION_FLIP_VERTICAL: matrix.postScale(1, -1); break;
            default: return source;
        }
        return Bitmap.createBitmap(source, 0, 0, source.getWidth(), source.getHeight(), matrix, true);
    }

    private static Bitmap scaleDown(Bitmap source) {
        int longest = Math.max(source.getWidth(), source.getHeight());
        if (longest <= MAX_SIDE) return source;
        float ratio = MAX_SIDE / (float) longest;
        return Bitmap.createScaledBitmap(source, Math.max(1, Math.round(source.getWidth() * ratio)),
                Math.max(1, Math.round(source.getHeight() * ratio)), true);
    }
}
