package pro.sketchware.activities.main.fragments.templates;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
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
import android.view.Menu;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.transition.AutoTransition;
import androidx.transition.TransitionManager;

import com.besome.sketch.editor.manage.view.ScreenPackageManager;
import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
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
import pro.sketchware.databinding.ActivityTemplateDetailsBinding;
import pro.sketchware.activities.main.fragments.projects_store.ImageViewerActivity;
import pro.sketchware.utility.SketchwareUtil;
import pro.sketchware.utility.ThemeUtils;

public final class TemplateDetailsActivity extends BaseAppCompatActivity {
    public static final String EXTRA_TEMPLATE_JSON = "template_json";
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private ActivityTemplateDetailsBinding binding;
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
        binding = ActivityTemplateDetailsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        useButton = binding.useButton;
        deleteButton = binding.deleteButton;
        status = binding.status;
        downloadProgress = binding.downloadProgress;
        cancelDownloadButton = binding.cancelButton;
        downloadProgressRow = binding.progressRow;
        screensInfo = binding.screensText;
        relatedContainer = binding.relatedContainer;

        setupToolbar();
        bindOverview();
        bindSections();
        bindGallery();
        bindResources();

        useButton.setOnClickListener(v -> downloadTemplate(downloadedPackage != null));
        deleteButton.setOnClickListener(v -> confirmDeleteDownloadedTemplate());
        cancelDownloadButton.setOnClickListener(v -> {
            if (downloadCancelled != null) {
                downloadCancelled.set(true);
                cancelDownloadButton.setEnabled(false);
                status.setText("Cancelling download…");
            }
        });

        refreshDownloadState();
        loadRelatedTemplates();
        animateEntrance();
    }

    private void setupToolbar() {
        binding.toolbar.setNavigationOnClickListener(v -> finish());
        binding.toolbar.getMenu().add(Menu.NONE, 1, Menu.NONE, "Share");
        binding.toolbar.getMenu().add(Menu.NONE, 2, Menu.NONE, "Copy template ID");
        binding.toolbar.setOnMenuItemClickListener(menuItem -> {
            if (menuItem.getItemId() == 1) {
                Intent share = new Intent(Intent.ACTION_SEND)
                        .setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, item.title + "\n" + item.downloadUrl);
                startActivity(Intent.createChooser(share, "Share template"));
            } else {
                ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                clipboard.setPrimaryClip(ClipData.newPlainText("Template ID", item.id));
                SketchwareUtil.toast("Template ID copied");
            }
            return true;
        });
    }

    private void bindOverview() {
        binding.title.setText(item.title);
        binding.category.setText(item.category);
        binding.creator.setText(item.developer.isBlank() ? "Independent developer" : "By " + item.developer);

        String iconUrl = item.iconUrl.isBlank() ? item.previewImageUrl : item.iconUrl;
        binding.appIcon.setImageResource(R.drawable.ic_template_placeholder);
        if (!iconUrl.isBlank()) {
            Glide.with(this).load(iconUrl).centerCrop()
                    .placeholder(R.drawable.ic_template_placeholder)
                    .error(R.drawable.ic_template_placeholder)
                    .into(binding.appIcon);
        }

        bindStat(binding.statVersion, item.version, "Version");
        bindStat(binding.statScreens, item.screenCount >= 0 ? String.valueOf(item.screenCount) : "", "Screens");
        bindStat(binding.statDownloads, item.downloads >= 0 ? formatCount(item.downloads) : "", "Downloads");
        bindStat(binding.statUpdated, MarketplaceDateFormatter.format(item.updatedAt), "Updated");
    }

    private void bindStat(TextView view, String value, String label) {
        view.setText((value.isBlank() ? "—" : value) + "\n" + label);
    }

    private void bindSections() {
        binding.aboutCard.setVisibility(item.description.isBlank() ? View.GONE : View.VISIBLE);
        binding.aboutText.setHighlightColor(Color.TRANSPARENT);
        binding.aboutText.setMovementMethod(LinkMovementMethod.getInstance());
        binding.aboutText.post(() -> {
            if (binding != null) applyDescriptionState(binding.aboutText, item.description, false);
        });

        StringBuilder included = new StringBuilder();
        if (!item.features.isEmpty()) included.append("•  ").append(String.join("\n•  ", item.features));
        if (!item.tags.isEmpty()) {
            if (included.length() > 0) included.append("\n\n");
            included.append(String.join("  ·  ", item.tags));
        }
        binding.featuresCard.setVisibility(included.length() == 0 ? View.GONE : View.VISIBLE);
        binding.featuresText.setText(included);

        StringBuilder packageInfo = new StringBuilder("File type  ·  .swnscreen\nPackage format  ·  SketchwareNeoScreenPackage\nSchema  ·  1 or 2 (validated on download)");
        if (!item.version.isBlank()) packageInfo.append("\nRelease  ·  ").append(item.version);
        binding.packageText.setText(packageInfo);

        screensInfo.setText(item.screenCount >= 0
                ? item.screenCount + (item.screenCount == 1 ? " screen included" : " screens included")
                : "Screen information will be shown after package verification.");
    }

    private void bindGallery() {
        List<String> screenshotUrls = getScreenshotUrls();
        binding.galleryEmpty.setVisibility(screenshotUrls.isEmpty() ? View.VISIBLE : View.GONE);

        for (int i = 0; i < screenshotUrls.size(); i++) {
            final int imageIndex = i;
            String url = screenshotUrls.get(i);

            MaterialCardView frame = new MaterialCardView(this);
            frame.setRadius(dp(16));
            frame.setCardElevation(0f);
            frame.setStrokeWidth(0);

            ImageView image = new ImageView(this);
            image.setScaleType(ImageView.ScaleType.FIT_CENTER);
            image.setContentDescription("Template screenshot " + (i + 1) + ". Double tap to open full screen.");
            frame.addView(image, new FrameLayout.LayoutParams(-1, -1));

            ProgressBar progress = new ProgressBar(this);
            frame.addView(progress, new FrameLayout.LayoutParams(dp(32), dp(32), Gravity.CENTER));

            TextView failed = text("Preview unavailable", 12, R.attr.colorOnSurfaceVariant, false);
            failed.setGravity(Gravity.CENTER);
            failed.setVisibility(View.GONE);
            frame.addView(failed, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));

            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(144), dp(256));
            params.setMarginEnd(dp(10));
            binding.gallery.addView(frame, params);

            frame.setOnClickListener(v -> openScreenshotViewer(imageIndex));
            binding.gallery.post(() -> {
                if (!isFinishing() && !isDestroyed()) loadImage(url, image, progress, failed);
            });
        }
    }

    private void bindResources() {
        StringBuilder release = new StringBuilder();
        release.append("Release  ·  ").append(item.version.isBlank() ? "Not specified" : item.version);
        String updatedAt = MarketplaceDateFormatter.format(item.updatedAt);
        if (!updatedAt.isBlank()) release.append("\nUpdated  ·  ").append(updatedAt);
        if (!item.minHostVersion.isBlank()) release.append("\nMinimum host version  ·  ").append(item.minHostVersion);
        binding.releaseText.setText(release);

        bindLink(binding.changelogButton, item.changelogUrl);
        bindLink(binding.documentationButton, item.documentationUrl);
        bindLink(binding.sourceButton, item.sourceCodeUrl);
    }

    private void bindLink(MaterialButton button, String address) {
        button.setVisibility(address.isBlank() ? View.GONE : View.VISIBLE);
        button.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(address)));
            } catch (Exception error) {
                new MaterialAlertDialogBuilder(this).setMessage("No app could open this link.")
                        .setPositiveButton("OK", null).show();
            }
        });
    }

    private void animateEntrance() {
        for (int i = 0; i < binding.content.getChildCount(); i++) {
            View child = binding.content.getChildAt(i);
            child.setAlpha(0f);
            child.setTranslationY(dp(32));
            child.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay(Math.min(i, 8) * 45L)
                    .setDuration(320L)
                    .setInterpolator(new DecelerateInterpolator())
                    .start();
        }
    }

    private void animateChanges() {
        if (binding != null) {
            TransitionManager.beginDelayedTransition(binding.content, new AutoTransition().setDuration(220L));
        }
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
                    icon.setImageResource(R.drawable.ic_template_placeholder);
                    LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(48), dp(48));
                    iconParams.setMarginEnd(dp(12));
                    row.addView(icon, iconParams);
                    String iconUrl = candidate.iconUrl.isBlank() ? candidate.previewImageUrl : candidate.iconUrl;
                    if (!iconUrl.isBlank()) Glide.with(this).load(iconUrl).centerCrop().placeholder(R.drawable.ic_template_placeholder).error(R.drawable.ic_template_placeholder).into(icon);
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
        animateChanges();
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
        animateChanges();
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

    private void applyDescriptionState(TextView target, String description, boolean expanded) {
        if (target.getWidth() <= 0) return;
        animateChanges();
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
        binding = null;
        super.onDestroy();
    }
}
