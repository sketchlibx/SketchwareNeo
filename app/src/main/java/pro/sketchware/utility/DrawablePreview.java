package pro.sketchware.utility;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.RectF;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.util.Xml;
import android.widget.ImageView;

import com.bobur.androidsvg.SVG;

import org.xmlpull.v1.XmlPullParser;

import java.io.File;
import java.io.FileInputStream;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.regex.Matcher;

import a.a.a.wB;
import mod.bobur.VectorDrawableParser;
import pro.sketchware.R;
import pro.sketchware.activities.resourceseditor.components.utils.ColorsEditorManager;

public final class DrawablePreview {

    private static final int BITMAP_SIZE = 128;

    private static final Set<String> KNOWN_SHAPE_ROOT_TAGS = new HashSet<>(Arrays.asList(
            "shape", "selector", "layer-list", "ripple", "inset", "clip",
            "animated-selector", "level-list", "rotate", "scale", "animated-rotate"
    ));

    private DrawablePreview() {
    }

    public static File findDrawable(String scId, String name) {
        File resources = new File(FileUtil.getExternalStorageDir() + "/.sketchware/data/" + scId + "/files/resource");
        File[] folders = resources.listFiles(folder -> folder.isDirectory() && folder.getName().startsWith("drawable"));
        if (folders == null) return null;
        Arrays.sort(folders, (first, second) -> first.getName().compareTo(second.getName()));
        for (File folder : folders) {
            for (String extension : new String[]{".xml", ".svg", ".png", ".jpg", ".jpeg", ".webp", ".gif"}) {
                File file = new File(folder, name + extension);
                if (file.isFile()) return file;
            }
        }
        return null;
    }

    public static Drawable create(Context context, File file) {
        try {
            String content = FileUtil.readFile(file.getAbsolutePath());
            float density = context.getResources().getDisplayMetrics().density;
            if (content.contains("<vector")) {
                int width = sizeOf(content, "android:width", density);
                int height = sizeOf(content, "android:height", density);
                return toDrawable(context, SVG.getFromString(new VectorDrawableParser(content).toSvg()), width, height);
            }
            if (content.contains("<svg")) {
                SVG svg = SVG.getFromString(content);
                float width = svg.getDocumentWidth() > 0 ? svg.getDocumentWidth() : 48;
                float height = svg.getDocumentHeight() > 0 ? svg.getDocumentHeight() : 48;
                return toDrawable(context, svg, Math.round(width * density), Math.round(height * density));
            }
            return inflateShapeDrawable(context, file);
        } catch (Exception e) {
            return null;
        }
    }

    private static int sizeOf(String xml, String attribute, float density) {
        Matcher matcher = Pattern.compile(attribute + "\\s*=\\s*\"([0-9.]+)").matcher(xml);
        float dp = matcher.find() ? Float.parseFloat(matcher.group(1)) : 24f;
        return Math.max(1, Math.min(2048, Math.round(dp * density)));
    }

    private static Drawable toDrawable(Context context, SVG svg, int width, int height) {
        Bitmap bitmap = Bitmap.createBitmap(Math.min(2048, width), Math.min(2048, height), Bitmap.Config.ARGB_8888);
        new Canvas(bitmap).drawPicture(svg.renderToPicture(),
                new RectF(0, 0, bitmap.getWidth(), bitmap.getHeight()));
        return new BitmapDrawable(context.getResources(), bitmap);
    }

    public static boolean load(ImageView imageView, File file) {
        Context context = imageView.getContext();
        imageView.setBackground(null);
        try {
            String content = FileUtil.readFile(file.getAbsolutePath());
            if (content.contains("<vector")) {
                Bitmap bitmap = renderVector(content);
                imageView.setScaleType(ImageView.ScaleType.FIT_CENTER);
                imageView.setImageBitmap(bitmap);
                imageView.setBackgroundColor(backdropFor(context, bitmap));
                return true;
            }
            Drawable shape = inflateShapeDrawable(context, file);
            if (shape == null) return false;
            imageView.setImageDrawable(shape);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static Bitmap renderVector(String content) throws Exception {
        SVG svg = SVG.getFromString(new VectorDrawableParser(content).toSvg());
        Bitmap bitmap = Bitmap.createBitmap(BITMAP_SIZE, BITMAP_SIZE, Bitmap.Config.ARGB_8888);
        new Canvas(bitmap).drawPicture(svg.renderToPicture(), new RectF(0, 0, BITMAP_SIZE, BITMAP_SIZE));
        return bitmap;
    }

    private static int backdropFor(Context context, Bitmap bitmap) {
        double total = 0;
        int count = 0;
        for (int x = 0; x < bitmap.getWidth(); x += 4) {
            for (int y = 0; y < bitmap.getHeight(); y += 4) {
                int pixel = bitmap.getPixel(x, y);
                if (Color.alpha(pixel) < 32) continue;
                total += Color.luminance(pixel);
                count++;
            }
        }
        int surface = ThemeUtils.getColor(context, R.attr.colorSurfaceContainerHighest);
        int inverse = ThemeUtils.getColor(context, R.attr.colorSurfaceInverse);
        if (count == 0) return surface;
        double drawable = total / count;
        boolean surfaceContrasts = Math.abs(drawable - Color.luminance(surface))
                >= Math.abs(drawable - Color.luminance(inverse)) * 0.5;
        return surfaceContrasts ? surface : inverse;
    }

    private static Drawable inflateShapeDrawable(Context context, File file) {
        if (file == null || !file.exists() || file.length() == 0) return null;
        try (FileInputStream inputStream = new FileInputStream(file)) {
            XmlPullParser parser = Xml.newPullParser();
            parser.setInput(inputStream, null);
            int eventType = parser.getEventType();
            while (eventType != XmlPullParser.START_TAG) {
                if (eventType == XmlPullParser.END_DOCUMENT) return null;
                eventType = parser.next();
            }
            try {
                Drawable drawable = Drawable.createFromXml(context.getResources(), parser, context.getTheme());
                if (drawable != null) return drawable;
            } catch (Exception ignored) {
                // Project drawable XML may reference colors that are not compiled into the editor APK.
            }
        } catch (Exception ignored) {
            // Fall back to the lightweight renderer for common project shape XML.
        }
        return buildShapePreviewDrawable(context, file);
    }

    private static Drawable buildShapePreviewDrawable(Context context, File file) {
        if (file == null || !file.exists()) return null;
        ColorsEditorManager colors = new ColorsEditorManager();
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(Color.parseColor("#DCE3F2"));
        try (FileInputStream inputStream = new FileInputStream(file)) {
            XmlPullParser parser = Xml.newPullParser();
            parser.setInput(inputStream, null);
            int eventType = parser.getEventType();
            boolean sawShape = false;
            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG) {
                    String tag = parser.getName();
                    if (KNOWN_SHAPE_ROOT_TAGS.contains(tag)) sawShape = true;
                    if ("shape".equals(tag)) {
                        sawShape = true;
                        String shape = parser.getAttributeValue("http://schemas.android.com/apk/res/android", "shape");
                        if ("oval".equals(shape)) drawable.setShape(GradientDrawable.OVAL);
                        else if ("line".equals(shape)) drawable.setShape(GradientDrawable.LINE);
                        else drawable.setShape(GradientDrawable.RECTANGLE);
                    } else if ("solid".equals(tag)) {
                        Integer color = parseDrawableColor(context, colors, parser.getAttributeValue("http://schemas.android.com/apk/res/android", "color"));
                        if (color != null) drawable.setColor(color);
                    } else if ("corners".equals(tag)) {
                        float radius = parseDrawableDimension(context, parser.getAttributeValue("http://schemas.android.com/apk/res/android", "radius"), 0f);
                        float tl = parseDrawableDimension(context, parser.getAttributeValue("http://schemas.android.com/apk/res/android", "topLeftRadius"), radius);
                        float tr = parseDrawableDimension(context, parser.getAttributeValue("http://schemas.android.com/apk/res/android", "topRightRadius"), radius);
                        float br = parseDrawableDimension(context, parser.getAttributeValue("http://schemas.android.com/apk/res/android", "bottomRightRadius"), radius);
                        float bl = parseDrawableDimension(context, parser.getAttributeValue("http://schemas.android.com/apk/res/android", "bottomLeftRadius"), radius);
                        drawable.setCornerRadii(new float[]{tl, tl, tr, tr, br, br, bl, bl});
                    } else if ("stroke".equals(tag)) {
                        int width = Math.max(1, Math.round(parseDrawableDimension(context,
                                parser.getAttributeValue("http://schemas.android.com/apk/res/android", "width"), 1f)));
                        Integer color = parseDrawableColor(context, colors, parser.getAttributeValue("http://schemas.android.com/apk/res/android", "color"));
                        if (color != null) drawable.setStroke(width, color);
                    } else if ("gradient".equals(tag)) {
                        Integer start = parseDrawableColor(context, colors, parser.getAttributeValue("http://schemas.android.com/apk/res/android", "startColor"));
                        Integer end = parseDrawableColor(context, colors, parser.getAttributeValue("http://schemas.android.com/apk/res/android", "endColor"));
                        String orientation = parser.getAttributeValue("http://schemas.android.com/apk/res/android", "orientation");
                        if (start != null && end != null) {
                            GradientDrawable.Orientation gradientOrientation = "top_bottom".equals(orientation)
                                    ? GradientDrawable.Orientation.TOP_BOTTOM : GradientDrawable.Orientation.LEFT_RIGHT;
                            drawable.setOrientation(gradientOrientation);
                            drawable.setColors(new int[]{start, end});
                        }
                    }
                }
                eventType = parser.next();
            }
            return sawShape ? drawable : null;
        } catch (Exception ignored) {
            return null;
        }
    }

    private static Integer parseDrawableColor(Context context, ColorsEditorManager colors, String value) {
        if (value == null || value.trim().isEmpty()) return null;
        try {
            String color = colors.getColorValue(context, value.trim(), 4);
            if (color == null || colors.defaultHexColor.equals(color)) return null;
            return Color.parseColor(color);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    private static float parseDrawableDimension(Context context, String value, float fallback) {
        if (value == null || value.trim().isEmpty()) return fallback;
        String number = value.trim().replaceAll("(?i)(dp|dip|sp|px)$", "");
        try {
            float parsed = Float.parseFloat(number);
            if (value.endsWith("dp") || value.endsWith("dip")) return wB.a(context, parsed);
            return parsed;
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }
}
