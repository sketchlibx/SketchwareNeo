package pro.sketchware.activities.main.fragments.templates;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.EditText;
import android.widget.TextView;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.PopupMenu;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.ConcatAdapter;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.transition.MaterialFadeThrough;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import pro.sketchware.R;

public final class TemplatesFragment extends Fragment {
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final List<TemplateCatalogItem> allItems = new ArrayList<>();
    private View root;
    private ChipGroup categories;
    private RecyclerView list;
    private TextView state;
    private android.widget.ProgressBar loadingIndicator;
    private MaterialButton retry;
    private View featuredCard;
    private ImageView featuredImage;
    private TextView featuredTitle;
    private TextView featuredDescription;
    private TextView resultCount;
    private TextView recentHeading;
    private View recentScroll;
    private android.widget.LinearLayout recentList;
    private EditText searchInput;
    private View header;
    private final List<TemplateCatalogItem> filteredItems = new ArrayList<>();
    private int displayedCount;
    private static final int PAGE_SIZE = 12;
    private MaterialButton featuredUse;
    private TemplateAdapter adapter;
    private String selectedCategory = "All";
    private String sortMode = "Featured";
    private boolean loading;
    private int loadGeneration;

    @Override public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setEnterTransition(new MaterialFadeThrough());
        setReturnTransition(new MaterialFadeThrough());
        setExitTransition(new MaterialFadeThrough());
        setReenterTransition(new MaterialFadeThrough());
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_templates, container, false);
        list = (RecyclerView) root;
        header = inflater.inflate(R.layout.item_templates_header, list, false);
        categories = header.findViewById(R.id.templates_categories);
        state = header.findViewById(R.id.templates_state);
        loadingIndicator = header.findViewById(R.id.templates_loading);
        retry = header.findViewById(R.id.templates_retry);
        featuredCard = header.findViewById(R.id.templates_featured_card);
        featuredImage = header.findViewById(R.id.templates_featured_image);
        featuredTitle = header.findViewById(R.id.templates_featured_title);
        featuredDescription = header.findViewById(R.id.templates_featured_description);
        featuredUse = header.findViewById(R.id.templates_featured_use);
        resultCount = header.findViewById(R.id.templates_result_count);
        recentHeading = header.findViewById(R.id.templates_recent_heading);
        recentScroll = header.findViewById(R.id.templates_recent_scroll);
        recentList = header.findViewById(R.id.templates_recent_list);
        searchInput = header.findViewById(R.id.templates_search);
        adapter = new TemplateAdapter(this::openDetails);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setItemAnimator(null);
        list.setNestedScrollingEnabled(true);
        list.setItemViewCacheSize(8);
        list.setAdapter(new ConcatAdapter(new HeaderAdapter(header), adapter));
        header.findViewById(R.id.templates_sort).setOnClickListener(this::showSortMenu);
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { applyFilters(); }
            @Override public void afterTextChanged(Editable s) { }
        });
        list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                if (dy <= 0 || !(recyclerView.getLayoutManager() instanceof LinearLayoutManager)) return;
                LinearLayoutManager manager = (LinearLayoutManager) recyclerView.getLayoutManager();
                if (manager.findLastVisibleItemPosition() >= manager.getItemCount() - 5) loadNextPage();
            }
        });
        header.findViewById(R.id.templates_refresh).setOnClickListener(v -> loadCatalog(true));
        retry.setOnClickListener(v -> loadCatalog(true));
        categories.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            View checked = group.findViewById(checkedIds.get(0));
            if (checked instanceof Chip) selectedCategory = String.valueOf(((Chip) checked).getTag());
            updateCategoryChipStyles();
            applyFilters();
        });
        loadCatalog(false);
        return root;
    }

    @Override public void onDestroyView() {
        loadGeneration++;
        loading = false;
        if (featuredImage != null) Glide.with(featuredImage.getContext().getApplicationContext()).clear(featuredImage);
        root = null; header = null; categories = null; list = null; state = null; loadingIndicator = null; retry = null;
        featuredCard = null; featuredImage = null; featuredTitle = null; featuredDescription = null; featuredUse = null; adapter = null; searchInput = null; resultCount = null; recentHeading = null; recentScroll = null; recentList = null; filteredItems.clear();
        super.onDestroyView();
    }

    @Override public void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    private static final class HeaderAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private final View headerView;
        HeaderAdapter(View headerView) { this.headerView = headerView; }
        @NonNull @Override public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new RecyclerView.ViewHolder(headerView) { };
        }
        @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) { }
        @Override public int getItemCount() { return 1; }
    }

    private void loadCatalog(boolean fromRetry) {
        if (!isAdded() || root == null || loading) return;
        loading = true;
        int generation = ++loadGeneration;
        Context appContext = requireContext().getApplicationContext();
        state.setVisibility(View.VISIBLE);
        state.setText(fromRetry ? "Refreshing templates…" : "Loading templates from template.sketchlib.in…");
        retry.setVisibility(View.GONE);
        if (loadingIndicator != null) loadingIndicator.setVisibility(View.VISIBLE);
        executor.execute(() -> {
            TemplateCatalogRepository.CatalogResult loaded = null;
            String error = null;
            try { loaded = TemplateCatalogRepository.fetchCatalogResult(appContext, fromRetry); }
            catch (Exception exception) { error = safeMessage(exception); }
            TemplateCatalogRepository.CatalogResult result = loaded;
            String failure = error;
            mainHandler.post(() -> {
                if (!isAdded() || root == null || generation != loadGeneration) return;
                loading = false;
                if (loadingIndicator != null) loadingIndicator.setVisibility(View.GONE);
                if (failure != null) {
                    state.setText("Template catalog is unavailable. Check your connection and try again.\n\n" + failure);
                    state.setVisibility(View.VISIBLE);
                    retry.setVisibility(View.VISIBLE);
                    allItems.clear(); adapter.submit(List.of()); updateFeatured(null); updateRecentlyAdded();
                    rebuildCategories();
                    return;
                }
                allItems.clear();
                if (result != null) allItems.addAll(result.items);
                rebuildCategories();
                updateRecentlyAdded();
                applyFilters();
                if (result != null && result.staleCache && root != null) {
                    Snackbar.make(root, "Showing saved templates. Refresh failed: " + result.refreshError, Snackbar.LENGTH_LONG).show();
                }
                if (allItems.isEmpty()) {
                    state.setText("No templates have been published to the catalog yet.");
                    state.setVisibility(View.VISIBLE);
                    retry.setVisibility(View.VISIBLE);
                }
            });
        });
    }

    private void rebuildCategories() {
        if (categories == null) return;
        categories.removeAllViews();
        LinkedHashSet<String> distinct = new LinkedHashSet<>();
        distinct.add("All");
        for (TemplateCatalogItem item : allItems) if (!item.category.isBlank()) distinct.add(item.category);
        if (!distinct.contains(selectedCategory)) selectedCategory = "All";
        for (String value : distinct) {
            Chip chip = new Chip(requireContext());
            chip.setText(value);
            chip.setTag(value);
            chip.setCheckable(true);
            chip.setClickable(true);
            chip.setCheckedIconVisible(true);
            chip.setEnsureMinTouchTargetSize(false);
            chip.setChipCornerRadius(dp(18));
            chip.setId(View.generateViewId());
            categories.addView(chip);
            if (value.equals(selectedCategory)) categories.check(chip.getId());
        }
        updateCategoryChipStyles();
    }

    private void updateCategoryChipStyles() {
        if (categories == null) return;
        int checkedBg = com.google.android.material.color.MaterialColors.getColor(categories, R.attr.colorSecondaryContainer);
        int checkedText = com.google.android.material.color.MaterialColors.getColor(categories, R.attr.colorOnSecondaryContainer);
        int normalBg = com.google.android.material.color.MaterialColors.getColor(categories, R.attr.colorSurfaceContainerHigh);
        int normalText = com.google.android.material.color.MaterialColors.getColor(categories, R.attr.colorOnSurfaceVariant);
        for (int i = 0; i < categories.getChildCount(); i++) {
            View child = categories.getChildAt(i);
            if (child instanceof Chip) {
                Chip chip = (Chip) child;
                chip.setChipBackgroundColor(android.content.res.ColorStateList.valueOf(chip.isChecked() ? checkedBg : normalBg));
                chip.setTextColor(chip.isChecked() ? checkedText : normalText);
                chip.setChipStrokeWidth(chip.isChecked() ? 0f : dp(1));
                chip.setChipStrokeColor(android.content.res.ColorStateList.valueOf(
                        com.google.android.material.color.MaterialColors.getColor(categories, R.attr.colorOutlineVariant)));
            }
        }
    }

    private void applyFilters() {
        if (adapter == null || state == null || root == null) return;
        ArrayList<TemplateCatalogItem> visible = new ArrayList<>();
        String query = searchInput == null || searchInput.getText() == null ? "" : searchInput.getText().toString().trim().toLowerCase(Locale.ROOT);
        for (TemplateCatalogItem item : allItems) {
            if (!"All".equals(selectedCategory) && !selectedCategory.equals(item.category)) continue;
            String searchable = (item.title + " " + item.developer + " " + item.description + " "
                    + item.category + " " + String.join(" ", item.tags) + " " + String.join(" ", item.features)).toLowerCase(Locale.ROOT);
            if (!query.isEmpty() && !searchable.contains(query)) continue;
            visible.add(item);
        }
        Comparator<TemplateCatalogItem> nameComparator = Comparator.comparing(item -> item.title.toLowerCase(Locale.ROOT));
        switch (sortMode) {
            case "Name A–Z": visible.sort(nameComparator); break;
            case "Recently updated": visible.sort(Comparator.comparingLong((TemplateCatalogItem item) -> item.updatedAtMillis() < 0 ? Long.MIN_VALUE : item.updatedAtMillis()).reversed().thenComparing(nameComparator)); break;
            case "Most downloaded": visible.sort(Comparator.comparingLong((TemplateCatalogItem item) -> item.downloads < 0 ? Long.MIN_VALUE : item.downloads).reversed().thenComparing(nameComparator)); break;
            default:
                visible.sort(Comparator.comparing((TemplateCatalogItem item) -> !item.featured).thenComparing(nameComparator));
                break;
        }
        filteredItems.clear();
        filteredItems.addAll(visible);
        displayedCount = Math.min(PAGE_SIZE, filteredItems.size());
        adapter.submit(filteredItems.subList(0, displayedCount));
        if (resultCount != null) resultCount.setText(filteredItems.size() + (filteredItems.size() == 1 ? " template" : " templates"));
        if (visible.isEmpty()) {
            state.setText(allItems.isEmpty() ? "No templates are available." : (query.isEmpty() ? "No templates in this category." : "No templates match your search."));
            state.setVisibility(View.VISIBLE);
        } else state.setVisibility(View.GONE);
        retry.setVisibility(allItems.isEmpty() ? View.VISIBLE : View.GONE);
        TemplateCatalogItem featured = null;
        if ("All".equals(selectedCategory)) {
            for (TemplateCatalogItem item : visible) if (item.featured) { featured = item; break; }
        }
        updateFeatured(featured);
        boolean showDiscovery = query.isEmpty() && "All".equals(selectedCategory);
        boolean hasRecent = recentList != null && recentList.getChildCount() > 0;
        if (recentHeading != null) recentHeading.setVisibility(showDiscovery && hasRecent ? View.VISIBLE : View.GONE);
        if (recentScroll != null) recentScroll.setVisibility(showDiscovery && hasRecent ? View.VISIBLE : View.GONE);
    }

    private void updateRecentlyAdded() {
        if (recentList == null || recentHeading == null || recentScroll == null) return;
        recentList.removeAllViews();
        ArrayList<TemplateCatalogItem> latest = new ArrayList<>(allItems);
        latest.sort(Comparator.comparingLong((TemplateCatalogItem value) -> value.updatedAtMillis() < 0 ? Long.MIN_VALUE : value.updatedAtMillis()).reversed());
        int count = Math.min(4, latest.size());
        recentHeading.setVisibility(count == 0 ? View.GONE : View.VISIBLE);
        recentScroll.setVisibility(count == 0 ? View.GONE : View.VISIBLE);
        for (int i = 0; i < count; i++) {
            TemplateCatalogItem item = latest.get(i);
            com.google.android.material.card.MaterialCardView card = new com.google.android.material.card.MaterialCardView(requireContext());
            card.setRadius(dp(18));
            card.setCardElevation(0f);
            card.setStrokeWidth(dp(1));
            card.setStrokeColor(com.google.android.material.color.MaterialColors.getColor(card, R.attr.colorOutlineVariant));
            card.setCardBackgroundColor(com.google.android.material.color.MaterialColors.getColor(card, R.attr.colorSurfaceContainerLow));
            android.widget.LinearLayout column = new android.widget.LinearLayout(requireContext());
            column.setOrientation(android.widget.LinearLayout.VERTICAL);
            column.setPadding(dp(12), dp(10), dp(12), dp(10));
            ImageView image = new ImageView(requireContext());
            image.setLayoutParams(new android.widget.LinearLayout.LayoutParams(dp(56), dp(56)));
            image.setScaleType(ImageView.ScaleType.CENTER_CROP);
            image.setBackgroundColor(com.google.android.material.color.MaterialColors.getColor(card, R.attr.colorSurfaceContainerHigh));
            image.setImageResource(R.drawable.ic_mtrl_dashboard);
            column.addView(image);
            String iconUrl = item.iconUrl.isBlank() ? item.previewImageUrl : item.iconUrl;
            if (!iconUrl.isBlank()) Glide.with(this).load(iconUrl).centerCrop().override(128, 128).placeholder(R.drawable.ic_mtrl_dashboard).error(R.drawable.ic_mtrl_dashboard).into(image);
            TextView title = new TextView(requireContext());
            title.setText(item.title);
            title.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleSmall);
            title.setTextColor(com.google.android.material.color.MaterialColors.getColor(card, R.attr.colorOnSurface));
            title.setMaxLines(2);
            title.setMaxWidth(dp(150));
            android.widget.LinearLayout.LayoutParams titleParams = new android.widget.LinearLayout.LayoutParams(dp(156), -2);
            titleParams.topMargin = dp(8);
            column.addView(title, titleParams);
            TextView developer = new TextView(requireContext());
            developer.setText(item.developer.isBlank() ? item.category : item.developer);
            developer.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_BodySmall);
            developer.setTextColor(com.google.android.material.color.MaterialColors.getColor(card, R.attr.colorOnSurfaceVariant));
            developer.setMaxLines(1);
            column.addView(developer);
            card.addView(column);
            android.widget.LinearLayout.LayoutParams cardParams = new android.widget.LinearLayout.LayoutParams(dp(184), -2);
            cardParams.setMargins(dp(4), 0, dp(6), 0);
            recentList.addView(card, cardParams);
            card.setOnClickListener(v -> openDetails(item));
        }
    }

    private void loadNextPage() {
        if (adapter == null || displayedCount >= filteredItems.size()) return;
        int next = Math.min(displayedCount + PAGE_SIZE, filteredItems.size());
        adapter.append(filteredItems.subList(displayedCount, next));
        displayedCount = next;
    }

    private int dp(float value) { return Math.round(getResources().getDisplayMetrics().density * value); }

    private void updateFeatured(TemplateCatalogItem item) {
        if (featuredCard == null) return;
        if (item == null) {
            featuredCard.setVisibility(View.GONE);
            if (featuredImage != null) Glide.with(this).clear(featuredImage);
            return;
        }
        featuredCard.setVisibility(View.VISIBLE);
        featuredTitle.setText(item.title);
        featuredDescription.setText(item.description.isBlank() ? "Open this template to inspect included screens and import options." : item.description);
        String screenshotUrl = item.screenshots.isEmpty() ? "" : item.screenshots.get(0);
        if (!screenshotUrl.isBlank()) {
            Glide.with(this).load(screenshotUrl).fitCenter().override(480, 820).placeholder(R.drawable.ic_mtrl_preview).error(R.drawable.ic_mtrl_preview).into(featuredImage);
        } else {
            Glide.with(this).clear(featuredImage);
            featuredImage.setImageResource(R.drawable.ic_mtrl_preview);
        }
        featuredUse.setOnClickListener(v -> openDetails(item));
    }

    private void showSortMenu(View anchor) {
        PopupMenu menu = new PopupMenu(requireContext(), anchor);
        String[] choices = {"Featured", "Recently updated", "Most downloaded", "Name A–Z"};
        for (int i = 0; i < choices.length; i++) menu.getMenu().add(0, i, i, choices[i]);
        menu.setOnMenuItemClickListener(item -> {
            sortMode = choices[item.getItemId()];
            TextView button = anchor instanceof TextView ? (TextView) anchor : null;
            if (button != null) button.setText(sortMode);
            applyFilters();
            return true;
        });
        menu.show();
    }

    private void openDetails(TemplateCatalogItem item) {
        if (!isAdded() || item == null) return;
        try {
            Intent intent = new Intent(requireContext(), TemplateDetailsActivity.class);
            intent.putExtra(TemplateDetailsActivity.EXTRA_TEMPLATE_JSON, item.toJson().toString());
            startActivity(intent);
        } catch (Exception exception) {
            new MaterialAlertDialogBuilder(requireContext()).setTitle("Template details")
                    .setMessage("Could not open this template: " + safeMessage(exception)).setPositiveButton("OK", null).show();
        }
    }

    private static String safeMessage(Throwable exception) {
        String message = exception == null ? null : exception.getMessage();
        return message == null || message.isBlank() ? "Unknown error" : message;
    }
}
