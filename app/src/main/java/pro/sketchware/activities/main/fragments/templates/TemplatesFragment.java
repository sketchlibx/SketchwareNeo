package pro.sketchware.activities.main.fragments.templates;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.PopupMenu;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.ConcatAdapter;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;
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
    private static final int PAGE_SIZE = 12;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final List<TemplateCatalogItem> allItems = new ArrayList<>();
    private final List<TemplateCatalogItem> filteredItems = new ArrayList<>();
    private View root;
    private ChipGroup categories;
    private RecyclerView list;
    private TextView state;
    private TextView resultCount;
    private ProgressBar loadingIndicator;
    private MaterialButton retry;
    private EditText searchInput;
    private TemplateAdapter adapter;
    private String selectedCategory = "All";
    private String sortMode = "Featured";
    private int displayedCount;
    private boolean loading;
    private int loadGeneration;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setEnterTransition(new MaterialFadeThrough());
        setReturnTransition(new MaterialFadeThrough());
        setExitTransition(new MaterialFadeThrough());
        setReenterTransition(new MaterialFadeThrough());
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        root = inflater.inflate(R.layout.fragment_templates, container, false);
        list = (RecyclerView) root;
        GridLayoutManager layoutManager = new GridLayoutManager(requireContext(), 2);
        layoutManager.setSpanSizeLookup(new GridLayoutManager.SpanSizeLookup() {
            @Override
            public int getSpanSize(int position) {
                return position == 0 ? 2 : 1;
            }
        });
        list.setLayoutManager(layoutManager);
        list.setItemAnimator(null);
        list.setNestedScrollingEnabled(true);
        list.setItemViewCacheSize(8);

        View header = inflater.inflate(R.layout.item_templates_header, list, false);
        categories = header.findViewById(R.id.templates_categories);
        state = header.findViewById(R.id.templates_state);
        resultCount = header.findViewById(R.id.templates_result_count);
        loadingIndicator = header.findViewById(R.id.templates_loading);
        retry = header.findViewById(R.id.templates_retry);
        searchInput = header.findViewById(R.id.templates_search);
        adapter = new TemplateAdapter(this::openDetails);
        list.setAdapter(new ConcatAdapter(new HeaderAdapter(header), adapter));

        header.findViewById(R.id.templates_sort).setOnClickListener(this::showSortMenu);
        header.findViewById(R.id.templates_refresh).setOnClickListener(v -> loadCatalog(true));
        retry.setOnClickListener(v -> loadCatalog(true));
        searchInput.setHint("Search");
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { applyFilters(); }
            @Override public void afterTextChanged(Editable s) { }
        });
        categories.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.isEmpty()) return;
            View checked = group.findViewById(checkedIds.get(0));
            if (checked instanceof Chip) selectedCategory = String.valueOf(checked.getTag());
            updateCategoryChipStyles();
            applyFilters();
        });
        list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView recyclerView, int dx, int dy) {
                if (dy <= 0 || !(recyclerView.getLayoutManager() instanceof GridLayoutManager)) return;
                GridLayoutManager manager = (GridLayoutManager) recyclerView.getLayoutManager();
                if (manager.findLastVisibleItemPosition() >= manager.getItemCount() - 5) loadNextPage();
            }
        });
        loadCatalog(false);
        return root;
    }

    @Override
    public void onDestroyView() {
        loadGeneration++;
        loading = false;
        root = null;
        categories = null;
        list = null;
        state = null;
        resultCount = null;
        loadingIndicator = null;
        retry = null;
        searchInput = null;
        adapter = null;
        filteredItems.clear();
        super.onDestroyView();
    }

    @Override
    public void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }

    private static final class HeaderAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
        private final View headerView;

        HeaderAdapter(View headerView) {
            this.headerView = headerView;
        }

        @NonNull
        @Override
        public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new RecyclerView.ViewHolder(headerView) { };
        }

        @Override public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) { }
        @Override public int getItemCount() { return 1; }
    }

    private void loadCatalog(boolean forceRefresh) {
        if (!isAdded() || root == null || loading) return;
        loading = true;
        int generation = ++loadGeneration;
        Context appContext = requireContext().getApplicationContext();
        state.setVisibility(View.VISIBLE);
        state.setText(forceRefresh ? "Refreshing templates…" : "Loading templates…");
        retry.setVisibility(View.GONE);
        loadingIndicator.setVisibility(View.VISIBLE);
        executor.execute(() -> {
            TemplateCatalogRepository.CatalogResult result = null;
            String failure = null;
            try {
                result = TemplateCatalogRepository.fetchCatalogResult(appContext, forceRefresh);
            } catch (Exception error) {
                failure = safeMessage(error);
            }
            TemplateCatalogRepository.CatalogResult loaded = result;
            String errorText = failure;
            mainHandler.post(() -> {
                if (!isAdded() || root == null || generation != loadGeneration) return;
                loading = false;
                loadingIndicator.setVisibility(View.GONE);
                if (errorText != null) {
                    allItems.clear();
                    adapter.submit(List.of());
                    rebuildCategories();
                    applyFilters();
                    state.setText("Templates are unavailable. Check your connection and try again.\n\n" + errorText);
                    state.setVisibility(View.VISIBLE);
                    retry.setVisibility(View.VISIBLE);
                    return;
                }
                allItems.clear();
                if (loaded != null) allItems.addAll(loaded.items);
                rebuildCategories();
                applyFilters();
                if (loaded != null && loaded.staleCache) {
                    Snackbar.make(root, "Showing saved templates. Refresh failed: " + loaded.refreshError,
                            Snackbar.LENGTH_LONG).show();
                }
                if (allItems.isEmpty()) {
                    state.setText("No templates have been published yet.");
                    state.setVisibility(View.VISIBLE);
                    retry.setVisibility(View.VISIBLE);
                }
            });
        });
    }

    private void rebuildCategories() {
        if (categories == null) return;
        categories.removeAllViews();
        LinkedHashSet<String> values = new LinkedHashSet<>();
        values.add("All");
        for (TemplateCatalogItem item : allItems) {
            if (item.category != null && !item.category.isBlank()) values.add(item.category);
        }
        if (!values.contains(selectedCategory)) selectedCategory = "All";
        for (String value : values) {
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
        int checkedBg = MaterialColors.getColor(categories, R.attr.colorSecondaryContainer);
        int checkedText = MaterialColors.getColor(categories, R.attr.colorOnSecondaryContainer);
        int normalBg = MaterialColors.getColor(categories, R.attr.colorSurfaceContainerHigh);
        int normalText = MaterialColors.getColor(categories, R.attr.colorOnSurfaceVariant);
        int outline = MaterialColors.getColor(categories, R.attr.colorOutlineVariant);
        for (int i = 0; i < categories.getChildCount(); i++) {
            View child = categories.getChildAt(i);
            if (!(child instanceof Chip)) continue;
            Chip chip = (Chip) child;
            boolean checked = chip.isChecked();
            chip.setChipBackgroundColor(ColorStateList.valueOf(checked ? checkedBg : normalBg));
            chip.setTextColor(checked ? checkedText : normalText);
            chip.setCheckedIconTint(ColorStateList.valueOf(checkedText));
            chip.setChipStrokeWidth(checked ? 0f : dp(1));
            chip.setChipStrokeColor(ColorStateList.valueOf(outline));
        }
    }

    private void applyFilters() {
        if (adapter == null || state == null || root == null) return;
        ArrayList<TemplateCatalogItem> visible = new ArrayList<>();
        String query = searchInput == null || searchInput.getText() == null
                ? "" : searchInput.getText().toString().trim().toLowerCase(Locale.ROOT);
        for (TemplateCatalogItem item : allItems) {
            if (!"All".equals(selectedCategory) && !selectedCategory.equals(item.category)) continue;
            String searchable = (item.title + " " + item.developer + " " + item.description + " "
                    + item.category + " " + String.join(" ", item.tags) + " "
                    + String.join(" ", item.features)).toLowerCase(Locale.ROOT);
            if (query.isEmpty() || searchable.contains(query)) visible.add(item);
        }
        Comparator<TemplateCatalogItem> byName = Comparator.comparing(
                value -> value.title == null ? "" : value.title.toLowerCase(Locale.ROOT));
        switch (sortMode) {
            case "Name A–Z":
                visible.sort(byName);
                break;
            case "Recently updated":
                visible.sort(Comparator.comparingLong((TemplateCatalogItem value) ->
                        value.updatedAtMillis() < 0 ? Long.MIN_VALUE : value.updatedAtMillis()).reversed().thenComparing(byName));
                break;
            case "Most downloaded":
                visible.sort(Comparator.comparingLong((TemplateCatalogItem value) ->
                        value.downloads < 0 ? Long.MIN_VALUE : value.downloads).reversed().thenComparing(byName));
                break;
            default:
                visible.sort(Comparator.comparing((TemplateCatalogItem value) -> !value.featured).thenComparing(byName));
                break;
        }
        filteredItems.clear();
        filteredItems.addAll(visible);
        displayedCount = Math.min(PAGE_SIZE, filteredItems.size());
        adapter.submit(filteredItems.subList(0, displayedCount));
        resultCount.setText(filteredItems.size() + (filteredItems.size() == 1 ? " template" : " templates"));
        state.setText(allItems.isEmpty() ? "No templates are available."
                : (query.isEmpty() ? "No templates in this category." : "No templates match your search."));
        state.setVisibility(visible.isEmpty() ? View.VISIBLE : View.GONE);
        retry.setVisibility(allItems.isEmpty() ? View.VISIBLE : View.GONE);
        list.scrollToPosition(0);
    }

    private void loadNextPage() {
        if (adapter == null || displayedCount >= filteredItems.size()) return;
        int next = Math.min(displayedCount + PAGE_SIZE, filteredItems.size());
        adapter.append(filteredItems.subList(displayedCount, next));
        displayedCount = next;
    }

    private void showSortMenu(View anchor) {
        PopupMenu menu = new PopupMenu(requireContext(), anchor);
        String[] choices = {"Featured", "Recently updated", "Most downloaded", "Name A–Z"};
        for (int i = 0; i < choices.length; i++) menu.getMenu().add(0, i, i, choices[i]);
        menu.setOnMenuItemClickListener(item -> {
            sortMode = choices[item.getItemId()];
            if (anchor instanceof TextView) ((TextView) anchor).setText(sortMode);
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
        } catch (Exception error) {
            new MaterialAlertDialogBuilder(requireContext()).setTitle("Template details")
                    .setMessage("Could not open this template: " + safeMessage(error))
                    .setPositiveButton("OK", null).show();
        }
    }

    private int dp(float value) {
        return Math.round(getResources().getDisplayMetrics().density * value);
    }

    private static String safeMessage(Throwable error) {
        String message = error == null ? null : error.getMessage();
        return message == null || message.isBlank() ? "Unknown error" : message;
    }
}
