package pro.sketchware.activities.main.fragments.templates;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.graphics.drawable.DrawableCompat;

import com.besome.sketch.editor.manage.view.ScreenPackageManager;
import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONObject;

import java.io.File;
import java.io.InterruptedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

import neo.sketchware.marketplace.MarketplaceDateFormatter;
import neo.sketchware.templates.DownloadedTemplates;
import pro.sketchware.R;
import pro.sketchware.activities.main.fragments.projects_store.ImageViewerActivity;
import pro.sketchware.utility.SketchwareUtil;
import pro.sketchware.utility.ThemeUtils;

public final class TemplateDetailsActivity extends BaseAppCompatActivity {
    public static final String EXTRA_TEMPLATE_JSON = "template_json";
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private TemplateCatalogItem item;
    private MaterialButton useButton;
    private MaterialButton deleteButton;
    private TextView status;
    private ProgressBar downloadProgress;
    private MaterialButton cancelDownloadButton;
    private LinearLayout downloadProgressRow;
    private TextView screensInfo;
    private LinearLayout relatedContainer;
    private File downloadedPackage;
    private AtomicBoolean downloadCancelled;
    private boolean busy;

    @Override public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        String json = getIntent().getStringExtra(EXTRA_TEMPLATE_JSON);
        try {
            if (json == null || json.length() > 64 * 1024) throw new IllegalArgumentException("Template details are missing or too large.");
            item = TemplateCatalogItem.fromJson(new JSONObject(json));
        } catch (Exception error) {
            new MaterialAlertDialogBuilder(this).setTitle("Template details unavailable")
                    .setMessage("The template metadata could not be validated: " + safeMessage(error))
                    .setPositiveButton("Close", (dialog, which) -> finish()).show();
            return;
        }
        buildUi();
    }

    private void buildUi() {
        ArrayList<Runnable> deferredImageLoads = new ArrayList<>();
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(0, 0, 0, dp(24));
        MaterialToolbar toolbar = new MaterialToolbar(this);
        toolbar.setTitle("Template details");
        toolbar.setNavigationIcon(R.drawable.ic_mtrl_arrow_back);
        Drawable navigationIcon = toolbar.getNavigationIcon();
        if (navigationIcon != null) {
            DrawableCompat.setTint(DrawableCompat.wrap(navigationIcon.mutate()),
                    ThemeUtils.getColor(this, R.attr.colorOnSurface));
        }
        toolbar.setNavigationOnClickListener(v -> finish());
        root.addView(toolbar, new LinearLayout.LayoutParams(-1, dp(56)));

        MaterialCardView detailsCard = new MaterialCardView(this);
        detailsCard.setRadius(dp(24));
        detailsCard.setCardElevation(0f);
        detailsCard.setStrokeWidth(0);
        detailsCard.setCardBackgroundColor(MaterialColors.getColor(
                toolbar, R.attr.colorSurfaceContainerLow));
        LinearLayout.LayoutParams detailsParams = new LinearLayout.LayoutParams(-1, -2);
        detailsParams.setMargins(dp(16), dp(12), dp(16), dp(12));
        root.addView(detailsCard, detailsParams);
        LinearLayout titleArea = new LinearLayout(this);
        titleArea.setOrientation(LinearLayout.HORIZONTAL);
        titleArea.setGravity(Gravity.CENTER_VERTICAL);
        titleArea.setPadding(dp(20), dp(18), dp(20), dp(18));
        detailsCard.addView(titleArea);
        MaterialCardView iconCard = new MaterialCardView(this);
        iconCard.setRadius(dp(18));
        iconCard.setCardElevation(0f);
        iconCard.setStrokeWidth(dp(1));
        iconCard.setStrokeColor(MaterialColors.getColor(iconCard, R.attr.colorOutlineVariant));
        iconCard.setCardBackgroundColor(MaterialColors.getColor(iconCard, R.attr.colorSurfaceContainerHigh));
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(64), dp(64));
        iconParams.setMarginEnd(dp(16));
        titleArea.addView(iconCard, iconParams);
        ImageView appIcon = new ImageView(this);
        appIcon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        appIcon.setContentDescription("Template icon");
        appIcon.setImageResource(R.drawable.ic_mtrl_dashboard);
        iconCard.addView(appIcon, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout titleColumn = new LinearLayout(this);
        titleColumn.setOrientation(LinearLayout.VERTICAL);
        titleColumn.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1f));
        titleArea.addView(titleColumn);
        TextView title = text(item.title, 22, R.attr.colorOnSurface, true);
        titleColumn.addView(title);
        String subtitle = item.category;
        if (!item.developer.isBlank()) subtitle += "  ·  by " + item.developer;
        TextView developer = text(subtitle, 14, R.attr.colorOnSurfaceVariant, false);
        developer.setPadding(0, dp(4), 0, 0);
        titleColumn.addView(developer);
        String iconUrl = item.iconUrl.isBlank() ? item.previewImageUrl : item.iconUrl;
        if (!iconUrl.isBlank()) {
            Glide.with(this).load(iconUrl).centerCrop()
                    .placeholder(R.drawable.ic_mtrl_dashboard).error(R.drawable.ic_mtrl_dashboard).into(appIcon);
        }

        StringBuilder metadata = new StringBuilder();
        if (!item.version.isBlank()) metadata.append("Version ").append(item.version);
        if (item.screenCount >= 0) { if (metadata.length() > 0) metadata.append("  ·  "); metadata.append(item.screenCount).append(item.screenCount == 1 ? " screen" : " screens"); }
        if (item.downloads >= 0) { if (metadata.length() > 0) metadata.append("  ·  "); metadata.append(formatCount(item.downloads)).append(" downloads"); }
        String updatedAt = MarketplaceDateFormatter.format(item.updatedAt);
        if (!updatedAt.isBlank()) { if (metadata.length() > 0) metadata.append("  ·  "); metadata.append("Updated ").append(updatedAt); }
        if (metadata.length() > 0) titleColumn.addView(text(metadata.toString(), 12, R.attr.colorOnSurfaceVariant, false));

        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        actionRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams actionRowParams = new LinearLayout.LayoutParams(-1, -2);
        actionRowParams.setMargins(dp(16), 0, dp(16), dp(8));
        root.addView(actionRow, actionRowParams);

        useButton = new MaterialButton(this);
        useButton.setText("Download");
        useButton.setIconResource(R.drawable.ic_mtrl_download);
        useButton.setOnClickListener(v -> downloadTemplate(downloadedPackage != null));
        actionRow.addView(useButton, new LinearLayout.LayoutParams(0, dp(48), 1f));

        deleteButton = new MaterialButton(this);
        deleteButton.setText("Delete");
        deleteButton.setIconResource(R.drawable.ic_mtrl_delete);
        deleteButton.setVisibility(View.GONE);
        LinearLayout.LayoutParams deleteParams = new LinearLayout.LayoutParams(-2, dp(48));
        deleteParams.setMarginStart(dp(8));
        actionRow.addView(deleteButton, deleteParams);
        deleteButton.setOnClickListener(v -> confirmDeleteDownloadedTemplate());

        downloadProgressRow = new LinearLayout(this);
        downloadProgressRow.setOrientation(LinearLayout.HORIZONTAL);
        downloadProgressRow.setGravity(Gravity.CENTER_VERTICAL);
        downloadProgressRow.setPadding(dp(16), 0, dp(16), dp(8));
        downloadProgressRow.setVisibility(View.GONE);
        root.addView(downloadProgressRow, new LinearLayout.LayoutParams(-1, -2));
        downloadProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        downloadProgress.setIndeterminate(true);
        downloadProgressRow.addView(downloadProgress, new LinearLayout.LayoutParams(0, dp(5), 1f));
        cancelDownloadButton = new MaterialButton(this);
        cancelDownloadButton.setText("");
        cancelDownloadButton.setIconResource(R.drawable.ic_mtrl_cancel);
        cancelDownloadButton.setIconTint(ColorStateList.valueOf(
                ThemeUtils.getColor(this, R.attr.colorOnSurface)));
        cancelDownloadButton.setBackgroundTintList(ColorStateList.valueOf(
                MaterialColors.getColor(root, R.attr.colorSurfaceContainerHigh)));
        cancelDownloadButton.setCornerRadius(dp(24));
        cancelDownloadButton.setInsetTop(0);
        cancelDownloadButton.setInsetBottom(0);
        cancelDownloadButton.setContentDescription("Cancel template download");
        cancelDownloadButton.setPadding(0, 0, 0, 0);
        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(dp(44), dp(44));
        cancelParams.setMarginStart(dp(8));
        downloadProgressRow.addView(cancelDownloadButton, cancelParams);
        cancelDownloadButton.setOnClickListener(v -> {
            if (downloadCancelled != null) {
                downloadCancelled.set(true);
                cancelDownloadButton.setEnabled(false);
                status.setText("Cancelling download…");
            }
        });

        status = text("Download this template to keep it available offline.", 13, R.attr.colorOnSurfaceVariant, false);
        status.setPadding(dp(20), dp(4), dp(20), dp(12));
        root.addView(status);

        if (!item.description.isBlank()) addExpandableSection(root, "About this template", item.description);
        if (!item.features.isEmpty()) addSection(root, "What's included", "•  " + String.join("\n•  ", item.features));
        if (!item.tags.isEmpty()) addSection(root, "Tags", String.join("  ·  ", item.tags));
        StringBuilder packageInfo = new StringBuilder("File type  ·  .swnscreen\nPackage format  ·  SketchwareNeoScreenPackage\nSchema  ·  1 or 2 (validated on download)");
        if (!item.version.isBlank()) packageInfo.append("\nRelease  ·  ").append(item.version);
        if (!item.minHostVersion.isBlank()) packageInfo.append("\nMinimum host version  ·  ").append(item.minHostVersion);
        addSection(root, "Package information", packageInfo.toString());
        String screenLabel = item.screenCount >= 0
                ? item.screenCount + (item.screenCount == 1 ? " screen included" : " screens included")
                : "Screen information will be shown after package verification.";
        screensInfo = addSection(root, "Included screens", screenLabel);

        List<String> screenshotUrls = getScreenshotUrls();
        if (!screenshotUrls.isEmpty()) {
            addHeading(root, "Preview gallery");
            HorizontalScrollView galleryScroll = new HorizontalScrollView(this);
            galleryScroll.setHorizontalScrollBarEnabled(false);
            LinearLayout gallery = new LinearLayout(this);
            gallery.setOrientation(LinearLayout.HORIZONTAL);
            gallery.setPadding(dp(12), dp(4), dp(12), dp(4));
            galleryScroll.addView(gallery);
            for (int i = 0; i < screenshotUrls.size(); i++) {
                final int imageIndex = i;
                String url = screenshotUrls.get(i);
                FrameLayout screenshotFrame = new FrameLayout(this);
                screenshotFrame.setBackgroundColor(MaterialColors.getColor(
                        screenshotFrame, R.attr.colorSurfaceContainerHigh));
                ImageView image = new ImageView(this);
                image.setScaleType(ImageView.ScaleType.FIT_CENTER);
                image.setAdjustViewBounds(false);
                image.setContentDescription("Template screenshot " + (i + 1) + ". Double tap to open full screen.");
                screenshotFrame.addView(image, new FrameLayout.LayoutParams(-1, -1));
                ProgressBar progress = new ProgressBar(this);
                FrameLayout.LayoutParams progressParams = new FrameLayout.LayoutParams(
                        dp(32), dp(32), Gravity.CENTER);
                screenshotFrame.addView(progress, progressParams);
                TextView failed = text("Preview unavailable", 12,
                        R.attr.colorOnSurfaceVariant, false);
                failed.setGravity(Gravity.CENTER);
                failed.setVisibility(View.GONE);
                failed.setPadding(dp(12), dp(8), dp(12), dp(8));
                screenshotFrame.addView(failed, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(144), dp(256));
                params.setMargins(dp(4), 0, dp(8), 0);
                gallery.addView(screenshotFrame, params);
                deferredImageLoads.add(() -> loadImage(url, image, progress, failed));
                image.setOnClickListener(v -> openScreenshotViewer(imageIndex));
            }
            root.addView(galleryScroll);
        } else {
            addSection(root, "Screenshots", "No screenshots available.");
        }

        if (!item.changelogUrl.isBlank() || !item.documentationUrl.isBlank() || !item.sourceCodeUrl.isBlank()) {
            addHeading(root, "Release and resources");
            if (!item.changelogUrl.isBlank()) addLink(root, "Changelog", item.changelogUrl);
            if (!item.documentationUrl.isBlank()) addLink(root, "Documentation", item.documentationUrl);
            if (!item.sourceCodeUrl.isBlank()) addLink(root, "Source / project page", item.sourceCodeUrl);
        }
        relatedContainer = new LinearLayout(this);
        relatedContainer.setOrientation(LinearLayout.VERTICAL);
        root.addView(relatedContainer);
        scroll.addView(root);
        setContentView(scroll);
        scroll.post(() -> {
            if (isFinishing() || isDestroyed()) return;
            for (Runnable imageLoad : deferredImageLoads) imageLoad.run();
        });
        refreshDownloadState();
        loadRelatedTemplates();
    }

    private void loadRelatedTemplates() {
        if (item == null || relatedContainer == null) return;
        executor.execute(() -> {
            List<TemplateCatalogItem> matches = new ArrayList<>();
            try {
                for (TemplateCatalogItem candidate : TemplateCatalogRepository.fetchCatalog(getApplicationContext())) {
                    if (candidate.id.equals(item.id)) continue;
                    if (candidate.category.equalsIgnoreCase(item.category)) matches.add(candidate);
                    if (matches.size() >= 4) break;
                }
            } catch (Exception ignored) {
            }
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed() || relatedContainer == null || matches.isEmpty()) return;
                addHeadingToContainer(relatedContainer, "Related templates");
                for (TemplateCatalogItem candidate : matches) {
                    MaterialCardView card = new MaterialCardView(this);
                    card.setRadius(dp(18));
                    card.setCardElevation(0f);
                    card.setStrokeWidth(dp(1));
                    card.setStrokeColor(MaterialColors.getColor(card, R.attr.colorOutlineVariant));
                    card.setCardBackgroundColor(MaterialColors.getColor(card, R.attr.colorSurfaceContainerLow));
                    LinearLayout row = new LinearLayout(this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(dp(12), dp(10), dp(12), dp(10));
                    ImageView icon = new ImageView(this);
                    icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    icon.setImageResource(R.drawable.ic_mtrl_dashboard);
                    LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(48), dp(48));
                    iconParams.setMarginEnd(dp(12));
                    row.addView(icon, iconParams);
                    String iconUrl = candidate.iconUrl.isBlank() ? candidate.previewImageUrl : candidate.iconUrl;
                    if (!iconUrl.isBlank()) Glide.with(this).load(iconUrl).centerCrop().placeholder(R.drawable.ic_mtrl_dashboard).error(R.drawable.ic_mtrl_dashboard).into(icon);
                    LinearLayout column = new LinearLayout(this);
                    column.setOrientation(LinearLayout.VERTICAL);
                    column.addView(text(candidate.title, 15, R.attr.colorOnSurface, true));
                    String subtitle = candidate.developer.isBlank() ? candidate.category : candidate.developer + " · " + candidate.category;
                    column.addView(text(subtitle, 12, R.attr.colorOnSurfaceVariant, false));
                    row.addView(column, new LinearLayout.LayoutParams(0, -2, 1f));
                    card.addView(row);
                    LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
                    params.setMargins(dp(16), dp(3), dp(16), dp(5));
                    relatedContainer.addView(card, params);
                    card.setOnClickListener(v -> {
                        try {
                            Intent intent = new Intent(this, TemplateDetailsActivity.class);
                            intent.putExtra(EXTRA_TEMPLATE_JSON, candidate.toJson().toString());
                            startActivity(intent);
                        } catch (Exception ignored) {
                        }
                    });
                }
            });
        });
    }

    private void addHeadingToContainer(LinearLayout container, String label) {
        TextView heading = text(label, 18, R.attr.colorOnSurface, true);
        heading.setPadding(dp(20), dp(16), dp(20), dp(8));
        container.addView(heading);
    }

    private void refreshDownloadState() {
        downloadedPackage = DownloadedTemplates.find(getApplicationContext(), item.id);
        boolean downloaded = downloadedPackage != null && downloadedPackage.isFile();
        if (useButton != null) {
            useButton.setText(downloaded ? "Re-download" : "Download");
            useButton.setIconResource(downloaded ? R.drawable.ic_mtrl_refresh : R.drawable.ic_mtrl_download);
            useButton.setVisibility(busy ? View.GONE : View.VISIBLE);
            useButton.setEnabled(!busy);
        }
        if (deleteButton != null) deleteButton.setVisibility(downloaded && !busy ? View.VISIBLE : View.GONE);
        if (downloadProgressRow != null) downloadProgressRow.setVisibility(busy ? View.VISIBLE : View.GONE);
        if (downloaded && status != null && !busy) {
            status.setText("Saved offline · " + formatBytes(downloadedPackage.length()) + ". You can delete it or download the latest version again.");
        } else if (!downloaded && status != null && !busy) {
            status.setText("Download this template to keep it available offline.");
        }
    }

    private void confirmDeleteDownloadedTemplate() {
        if (busy || downloadedPackage == null) return;
        new MaterialAlertDialogBuilder(this)
                .setTitle("Delete downloaded template?")
                .setMessage("This removes the offline package from this device. You can download it again later.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Delete", (dialog, which) -> {
                    if (DownloadedTemplates.delete(getApplicationContext(), item.id)) {
                        downloadedPackage = null;
                        refreshDownloadState();
                        SketchwareUtil.toast("Downloaded template deleted");
                    } else {
                        new MaterialAlertDialogBuilder(this).setMessage("The downloaded template could not be deleted.")
                                .setPositiveButton("OK", null).show();
                    }
                }).show();
    }

    private void downloadTemplate(boolean forceDownload) {
        if (busy || item == null) return;
        busy = true;
        downloadCancelled = new AtomicBoolean(false);
        useButton.setVisibility(View.GONE);
        deleteButton.setVisibility(View.GONE);
        downloadProgressRow.setVisibility(View.VISIBLE);
        cancelDownloadButton.setEnabled(true);
        downloadProgress.setIndeterminate(true);
        status.setText(forceDownload ? "Downloading the latest version…" : "Downloading and verifying template…");
        TemplateCatalogItem selected = item;
        AtomicBoolean cancellation = downloadCancelled;
        executor.execute(() -> {
            File packageFile = null;
            String failure = null;
            ScreenPackageManager.PackageContent packageContent = null;
            try {
                packageFile = TemplateCatalogRepository.downloadAndVerify(getApplicationContext(), selected,
                        new TemplateCatalogRepository.DownloadProgressListener() {
                            @Override public void onProgress(long downloaded, long total) {
                                runOnUiThread(() -> {
                                    if (isFinishing() || isDestroyed() || downloadProgress == null || cancellation.get()) return;
                                    if (total > 0) {
                                        downloadProgress.setIndeterminate(false);
                                        downloadProgress.setMax(1000);
                                        downloadProgress.setProgress((int) Math.min(1000, downloaded * 1000 / total));
                                        status.setText("Downloading " + formatBytes(downloaded) + " of " + formatBytes(total) + "…");
                                    } else {
                                        downloadProgress.setIndeterminate(true);
                                        status.setText("Downloading " + formatBytes(downloaded) + "…");
                                    }
                                });
                            }

                            @Override public boolean isCancelled() {
                                return cancellation.get();
                            }
                        }, forceDownload);
                if (cancellation.get()) throw new InterruptedIOException("Template download cancelled.");
                packageContent = ScreenPackageManager.readPackage(packageFile);
            } catch (Exception error) {
                failure = safeMessage(error);
            }
            ScreenPackageManager.PackageContent verifiedContent = packageContent;
            File result = packageFile;
            String message = failure;
            boolean wasCancelled = cancellation.get();
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                busy = false;
                downloadCancelled = null;
                cancelDownloadButton.setEnabled(true);
                downloadProgressRow.setVisibility(View.GONE);
                downloadProgress.setIndeterminate(true);
                if (wasCancelled) {
                    refreshDownloadState();
                    status.setText(downloadedPackage == null ? "Download cancelled." :
                            "The new download was cancelled. Your previous downloaded copy is still available.");
                    return;
                }
                if (message != null || result == null || verifiedContent == null) {
                    refreshDownloadState();
                    status.setText("The template could not be verified. No new package was saved.");
                    new MaterialAlertDialogBuilder(this).setTitle("Template download failed")
                            .setMessage(message == null ? "Unknown download error" : message)
                            .setPositiveButton("OK", null).show();
                    return;
                }
                downloadedPackage = result;
                List<ScreenPackageManager.ScreenDescriptor> descriptors = verifiedContent.getDescriptors();
                StringBuilder screenNames = new StringBuilder();
                for (ScreenPackageManager.ScreenDescriptor descriptor : descriptors) {
                    if (screenNames.length() > 0) screenNames.append("\n");
                    screenNames.append("•  ").append(descriptor.originalName).append("  ·  ").append(descriptor.typeLabel);
                }
                if (screensInfo != null) screensInfo.setText(screenNames.length() == 0
                        ? "No screen details were returned by this package." : screenNames.toString());
                status.setText("Saved offline · " + formatBytes(result.length()) + " · " + descriptors.size()
                        + (descriptors.size() == 1 ? " screen" : " screens")
                        + (verifiedContent.getJavaSourceCount() > 0 ? " · " + verifiedContent.getJavaSourceCount() + " Java files" : ""));
                refreshDownloadState();
                SketchwareUtil.toast("Template downloaded successfully");
            });
        });
    }

    private void addExpandableSection(LinearLayout root, String heading, String body) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(24));
        card.setCardElevation(0f);
        card.setStrokeWidth(0);
        card.setCardBackgroundColor(MaterialColors.getColor(root, R.attr.colorSurfaceContainerLow));
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(dp(16), dp(12), dp(16), dp(14));
        column.addView(text(heading, 17, R.attr.colorOnSurface, true));
        TextView content = text(body, 14, R.attr.colorOnSurfaceVariant, false);
        content.setPadding(0, dp(8), 0, 0);
        content.setHighlightColor(Color.TRANSPARENT);
        content.setMovementMethod(LinkMovementMethod.getInstance());
        content.setMaxLines(4);
        column.addView(content);
        card.addView(column);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(dp(16), dp(4), dp(16), dp(4));
        root.addView(card, params);
        content.post(() -> applyDescriptionState(content, body, false));
    }

    private void applyDescriptionState(TextView target, String description, boolean expanded) {
        if (target.getWidth() <= 0) return;
        if (expanded) {
            target.setMaxLines(Integer.MAX_VALUE);
            target.setText(withInlineAction(description + " Show less", "Show less", () -> applyDescriptionState(target, description, false)));
            return;
        }
        TextPaint paint = target.getPaint();
        StaticLayout full = StaticLayout.Builder.obtain(description, 0, description.length(), paint, target.getWidth())
                .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(target.getIncludeFontPadding()).build();
        if (full.getLineCount() <= 4) {
            target.setMaxLines(Integer.MAX_VALUE);
            target.setText(description);
            return;
        }
        int end = full.getLineEnd(3);
        String prefix = description.substring(0, Math.min(end, description.length())).trim();
        String suffix = "… Show more";
        while (!prefix.isEmpty()) {
            String candidate = prefix + suffix;
            StaticLayout layout = StaticLayout.Builder.obtain(candidate, 0, candidate.length(), paint, target.getWidth())
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(target.getIncludeFontPadding()).build();
            if (layout.getLineCount() <= 4) break;
            int trimAt = prefix.lastIndexOf(' ');
            prefix = trimAt > 0 ? prefix.substring(0, trimAt).trim() : prefix.substring(0, Math.max(0, prefix.length() - 1)).trim();
        }
        target.setMaxLines(4);
        target.setText(withInlineAction(prefix + suffix, "Show more", () -> applyDescriptionState(target, description, true)));
    }

    private CharSequence withInlineAction(String value, String action, Runnable click) {
        SpannableStringBuilder span = new SpannableStringBuilder(value);
        int start = value.lastIndexOf(action);
        if (start >= 0) {
            span.setSpan(new ClickableSpan() {
                @Override public void onClick(@NonNull View widget) { click.run(); }
                @Override public void updateDrawState(TextPaint drawState) {
                    drawState.setColor(ThemeUtils.getColor(TemplateDetailsActivity.this, R.attr.colorPrimary));
                    drawState.setUnderlineText(false);
                    drawState.setFakeBoldText(true);
                }
            }, start, start + action.length(), SpannableStringBuilder.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return span;
    }

    private List<String> getScreenshotUrls() {
        return new ArrayList<>(item.screenshots);
    }

    private void openScreenshotViewer(int index) {
        ArrayList<String> images = new ArrayList<>(getScreenshotUrls());
        Intent intent = new Intent(this, ImageViewerActivity.class);
        intent.putStringArrayListExtra(ImageViewerActivity.EXTRA_IMAGES, images);
        intent.putExtra(ImageViewerActivity.EXTRA_START_INDEX, index);
        startActivity(intent);
    }

    private String formatBytes(long value) {
        if (value < 1024) return value + " B";
        if (value < 1024 * 1024) return String.format(Locale.ROOT, "%.1f KB", value / 1024d);
        return String.format(Locale.ROOT, "%.1f MB", value / (1024d * 1024d));
    }

    private TextView addSection(LinearLayout root, String heading, String body) {
        MaterialCardView card = new MaterialCardView(this);
        card.setRadius(dp(24));
        card.setCardElevation(0f);
        card.setStrokeWidth(0);
        card.setCardBackgroundColor(MaterialColors.getColor(
                root, R.attr.colorSurfaceContainerLow));
        LinearLayout column = new LinearLayout(this); column.setOrientation(LinearLayout.VERTICAL); column.setPadding(dp(16), dp(12), dp(16), dp(14));
        column.addView(text(heading, 17, R.attr.colorOnSurface, true));
        TextView content = text(body, 14, R.attr.colorOnSurfaceVariant, false);
        content.setPadding(0, dp(8), 0, 0);
        column.addView(content);
        card.addView(column);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.setMargins(dp(16), dp(4), dp(16), dp(4));
        root.addView(card, params);
        return content;
    }

    private void addHeading(LinearLayout root, String label) {
        TextView heading = text(label, 18, R.attr.colorOnSurface, true);
        heading.setPadding(dp(20), dp(16), dp(20), dp(8));
        root.addView(heading);
    }

    private void addLink(LinearLayout root, String label, String address) {
        MaterialButton link = new MaterialButton(this);
        link.setText(label);
        link.setIconResource(R.drawable.ic_mtrl_open_in_new);
        link.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
        link.setOnClickListener(v -> {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(address))); }
            catch (Exception error) { new MaterialAlertDialogBuilder(this).setMessage("No app could open this link.").setPositiveButton("OK", null).show(); }
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(48));
        params.setMargins(dp(16), dp(2), dp(16), dp(4));
        root.addView(link, params);
    }

    private void loadImage(String url, ImageView image, ProgressBar progress, TextView failed) {
        if (url == null || url.isBlank()) {
            progress.setVisibility(View.GONE);
            failed.setVisibility(View.VISIBLE);
            return;
        }
        Glide.with(TemplateDetailsActivity.this).load(url)
                .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
                .fitCenter()
                .dontAnimate()
                .placeholder(R.drawable.ic_mtrl_preview)
                .error(R.drawable.ic_mtrl_preview)
                .listener(new RequestListener<Drawable>() {
                    @Override
                    public boolean onLoadFailed(@Nullable GlideException error, Object model,
                                                Target<Drawable> target, boolean firstResource) {
                        progress.setVisibility(View.GONE);
                        failed.setVisibility(View.VISIBLE);
                        return false;
                    }

                    @Override
                    public boolean onResourceReady(Drawable resource, Object model,
                                                   Target<Drawable> target, DataSource dataSource,
                                                   boolean firstResource) {
                        progress.setVisibility(View.GONE);
                        failed.setVisibility(View.GONE);
                        return false;
                    }
                })
                .into(image);
    }

    private TextView text(String value, int size, int attrColor, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value); view.setTextSize(size);
        view.setTextColor(MaterialColors.getColor(view, attrColor));
        if (bold) view.setTypeface(view.getTypeface(), Typeface.BOLD);
        return view;
    }

    private int dp(float value) { return Math.round(getResources().getDisplayMetrics().density * value); }
    private static String formatCount(long count) {
        if (count >= 1_000_000) return String.format(Locale.ROOT, "%.1fM", count / 1_000_000d);
        if (count >= 1_000) return String.format(Locale.ROOT, "%.1fK", count / 1_000d);
        return Long.toString(count);
    }
    private static String safeMessage(Throwable error) {
        String value = error == null ? null : error.getMessage();
        return value == null || value.isBlank() ? "Unknown error" : value;
    }
    @Override public void onDestroy() {
        if (downloadCancelled != null) downloadCancelled.set(true);
        executor.shutdownNow();
        relatedContainer = null;
        super.onDestroy();
    }
}
