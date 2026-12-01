package mod.hey.studios.code;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.View;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import a.a.a.wq;

public final class LinePreview {
    private static final Pattern HEX = Pattern.compile("#([0-9A-Fa-f]{8}|[0-9A-Fa-f]{6}|[0-9A-Fa-f]{3,4})(?![0-9A-Za-z])");
    private static final Pattern ZERO_X = Pattern.compile("0[xX]([0-9A-Fa-f]{8})(?![0-9A-Za-z])");
    private static final Pattern COLOR_RESOURCE = Pattern.compile("(?:@color/|R\\.color\\.)([A-Za-z0-9_]+)");
    private static final Pattern IMAGE_RESOURCE = Pattern.compile("(?:@drawable/|@mipmap/|R\\.drawable\\.|R\\.mipmap\\.)([A-Za-z0-9_]+)");

    private LinePreview() {
    }

    public static Drawable resolve(Context context, String scId, String line) {
        if (line == null || line.isEmpty()) return null;
        Matcher matcher = HEX.matcher(line);
        if (matcher.find()) return swatch(context, parseHex(matcher.group(1)));
        matcher = ZERO_X.matcher(line);
        if (matcher.find()) return swatch(context, (int) Long.parseLong(matcher.group(1), 16));
        matcher = COLOR_RESOURCE.matcher(line);
        if (matcher.find()) {
            Integer color = findProjectColor(scId, matcher.group(1));
            if (color != null) return swatch(context, color);
        }
        matcher = IMAGE_RESOURCE.matcher(line);
        if (matcher.find()) return thumbnail(context, matcher.group(1));
        return null;
    }

    public static void apply(View target, Drawable drawable) {
        if (target == null) return;
        if (drawable == null) {
            target.setVisibility(View.GONE);
            return;
        }
        target.setBackground(drawable);
        target.setVisibility(View.VISIBLE);
    }

    private static int parseHex(String value) {
        if (value.length() == 3 || value.length() == 4) {
            StringBuilder expanded = new StringBuilder();
            for (char c : value.toCharArray()) expanded.append(c).append(c);
            value = expanded.toString();
        }
        long parsed = Long.parseLong(value, 16);
        return value.length() == 8 ? (int) parsed : (int) (0xFF000000L | parsed);
    }

    private static Drawable swatch(Context context, int color) {
        float density = context.getResources().getDisplayMetrics().density;
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(4 * density);
        drawable.setStroke(Math.max(1, Math.round(density)), 0x40808080);
        return drawable;
    }

    private static Integer findProjectColor(String scId, String name) {
        try {
            File colors = new File(wq.b(scId), "files/resource/values/colors.xml");
            if (!colors.isFile() || colors.length() > 512 * 1024) return null;
            String xml = new String(Files.readAllBytes(colors.toPath()), StandardCharsets.UTF_8);
            Matcher matcher = Pattern.compile("<color\\s+name=\"" + Pattern.quote(name) + "\"[^>]*>\\s*(#[0-9A-Fa-f]{3,8})\\s*<").matcher(xml);
            if (matcher.find()) return parseHex(matcher.group(1).substring(1));
        } catch (Exception ignored) {
        }
        return null;
    }

    private static Drawable thumbnail(Context context, String name) {
        try {
            File directory = new File(wq.g());
            File[] files = directory.listFiles();
            if (files == null) return null;
            File match = null;
            for (File file : files) {
                String base = file.getName();
                int dot = base.indexOf('.');
                if (dot > 0) base = base.substring(0, dot);
                if (base.equals(name)) {
                    match = file;
                    break;
                }
            }
            if (match == null) return null;
            BitmapFactory.Options bounds = new BitmapFactory.Options();
            bounds.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(match.getAbsolutePath(), bounds);
            int largest = Math.max(bounds.outWidth, bounds.outHeight);
            if (largest <= 0) return null;
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inSampleSize = Math.max(1, largest / 96);
            Bitmap bitmap = BitmapFactory.decodeFile(match.getAbsolutePath(), options);
            if (bitmap == null) return null;
            return new BitmapDrawable(context.getResources(), bitmap);
        } catch (Exception | OutOfMemoryError ignored) {
            return null;
        }
    }
}
