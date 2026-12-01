package pro.sketchware.activities.main.fragments.templates;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import pro.sketchware.R;

final class TemplateAdapter extends RecyclerView.Adapter<TemplateAdapter.Holder> {
    interface OnTemplateClick { void onClick(TemplateCatalogItem item); }
    private final List<TemplateCatalogItem> items = new ArrayList<>();
    private final OnTemplateClick click;

    TemplateAdapter(OnTemplateClick click) { this.click = click; }

    void submit(List<TemplateCatalogItem> values) {
        items.clear();
        if (values != null) items.addAll(values);
        notifyDataSetChanged();
    }

    void append(List<TemplateCatalogItem> values) {
        if (values == null || values.isEmpty()) return;
        int start = items.size();
        items.addAll(values);
        notifyItemRangeInserted(start, values.size());
    }

    TemplateCatalogItem getItem(int position) { return position >= 0 && position < items.size() ? items.get(position) : null; }

    @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_template, parent, false);
        return new Holder(view);
    }

    @Override public void onBindViewHolder(@NonNull Holder holder, int position) {
        TemplateCatalogItem item = items.get(position);
        holder.title.setText(item.title);
        holder.description.setText(item.description.isBlank() ? "No description provided." : item.description);
        holder.category.setText(item.category);
        holder.developer.setText(item.developer.isBlank() ? "Independent developer" : "By " + item.developer);
        holder.version.setText(item.version.isBlank() ? "" : "v" + item.version);
        holder.version.setVisibility(item.version.isBlank() ? View.GONE : View.VISIBLE);
        holder.featured.setVisibility(item.featured ? View.VISIBLE : View.GONE);
        boolean official = false;
        for (String tag : item.tags) if ("official".equalsIgnoreCase(tag.trim())) { official = true; break; }
        holder.official.setVisibility(official ? View.VISIBLE : View.GONE);
        StringBuilder metadata = new StringBuilder();
        if (item.screenCount >= 0) metadata.append(item.screenCount).append(item.screenCount == 1 ? " screen" : " screens");
        if (item.downloads >= 0) {
            if (metadata.length() > 0) metadata.append("  ·  ");
            metadata.append(formatCount(item.downloads)).append(" downloads");
        }
        holder.metadata.setText(metadata.toString());
        holder.metadata.setVisibility(metadata.length() == 0 ? View.GONE : View.VISIBLE);
        String iconUrl = item.iconUrl.isBlank() ? item.previewImageUrl : item.iconUrl;
        if (!iconUrl.isBlank()) {
            Glide.with(holder.icon).load(iconUrl).centerCrop().override(160, 160)
                    .placeholder(R.drawable.ic_mtrl_dashboard).error(R.drawable.ic_mtrl_dashboard).into(holder.icon);
        } else {
            Glide.with(holder.icon).clear(holder.icon);
            holder.icon.setImageResource(R.drawable.ic_mtrl_dashboard);
        }
        String screenshotUrl = item.screenshots.isEmpty() ? "" : item.screenshots.get(0);
        if (!screenshotUrl.isBlank()) {
            holder.preview.setVisibility(View.VISIBLE);
            Glide.with(holder.preview).load(screenshotUrl).centerCrop().override(120, 220)
                    .placeholder(R.drawable.ic_mtrl_preview).error(R.drawable.ic_mtrl_preview).into(holder.preview);
        } else {
            holder.preview.setVisibility(View.INVISIBLE);
            Glide.with(holder.preview).clear(holder.preview);
        }
        holder.itemView.setOnClickListener(v -> { if (click != null) click.onClick(item); });
    }

    @Override public int getItemCount() { return items.size(); }

    private static String formatCount(long count) {
        if (count >= 1_000_000) return String.format(Locale.ROOT, "%.1fM", count / 1_000_000d);
        if (count >= 1_000) return String.format(Locale.ROOT, "%.1fK", count / 1_000d);
        return Long.toString(count);
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ImageView icon;
        final ImageView preview;
        final TextView title;
        final TextView description;
        final TextView metadata;
        final com.google.android.material.chip.Chip category;
        final TextView developer;
        final TextView version;
        final TextView featured;
        final TextView official;
        Holder(View itemView) {
            super(itemView);
            icon = itemView.findViewById(R.id.template_icon);
            preview = itemView.findViewById(R.id.template_preview);
            title = itemView.findViewById(R.id.template_title);
            description = itemView.findViewById(R.id.template_description);
            metadata = itemView.findViewById(R.id.template_metadata);
            category = itemView.findViewById(R.id.template_category);
            developer = itemView.findViewById(R.id.template_developer);
            version = itemView.findViewById(R.id.template_version);
            featured = itemView.findViewById(R.id.template_featured);
            official = itemView.findViewById(R.id.template_official);
        }
    }
}
