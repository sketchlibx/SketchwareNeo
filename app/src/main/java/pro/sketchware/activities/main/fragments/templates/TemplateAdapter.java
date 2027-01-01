package pro.sketchware.activities.main.fragments.templates;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import neo.sketchware.templates.DownloadedTemplates;
import pro.sketchware.R;
import pro.sketchware.utility.SketchwareUtil;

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
        holder.version.setText(item.version.isBlank() ? "" : "v" + item.version);

        int downloads = item.downloads >= 0 ? View.VISIBLE : View.GONE;
        holder.downloadsIcon.setVisibility(downloads);
        holder.downloadCount.setVisibility(downloads);
        holder.downloadCount.setText(formatCount(item.downloads));

        int screens = item.screenCount >= 0 ? View.VISIBLE : View.GONE;
        holder.metadataIcon.setVisibility(screens);
        holder.metadata.setVisibility(screens);
        holder.metadata.setText(item.screenCount + (item.screenCount == 1 ? " Screen" : " Screens"));

        String iconUrl = item.iconUrl.isBlank() ? item.previewImageUrl : item.iconUrl;
        if (!iconUrl.isBlank()) {
            Glide.with(holder.icon).load(iconUrl).centerCrop().override(220, 220)
                    .placeholder(R.drawable.ic_template_placeholder)
                    .error(R.drawable.ic_template_placeholder)
                    .into(holder.icon);
        } else {
            Glide.with(holder.icon).clear(holder.icon);
            holder.icon.setImageResource(R.drawable.ic_template_placeholder);
        }

        holder.itemView.setOnClickListener(v -> { if (click != null) click.onClick(item); });
        holder.more.setOnClickListener(v -> showOptions(v, item));
    }

    private void showOptions(View anchor, TemplateCatalogItem item) {
        Context context = anchor.getContext().getApplicationContext();
        PopupMenu menu = new PopupMenu(anchor.getContext(), anchor);
        menu.getMenu().add(Menu.NONE, 1, Menu.NONE, "View details");
        if (DownloadedTemplates.find(context, item.id) != null) {
            menu.getMenu().add(Menu.NONE, 2, Menu.NONE, "Delete download");
        }
        menu.setOnMenuItemClickListener(menuItem -> {
            if (menuItem.getItemId() == 1) {
                if (click != null) click.onClick(item);
            } else if (DownloadedTemplates.delete(context, item.id)) {
                SketchwareUtil.toast("Downloaded template deleted");
            } else {
                SketchwareUtil.toast("The downloaded template could not be deleted.");
            }
            return true;
        });
        menu.show();
    }

    @Override public int getItemCount() { return items.size(); }

    private static String formatCount(long count) {
        if (count >= 1_000_000) return String.format(Locale.ROOT, "%.1fM", count / 1_000_000d);
        if (count >= 1_000) return String.format(Locale.ROOT, "%.1fK", count / 1_000d);
        return Long.toString(count);
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ImageView icon;
        final ImageView downloadsIcon;
        final ImageView metadataIcon;
        final ImageView more;
        final TextView title;
        final TextView description;
        final TextView category;
        final TextView version;
        final TextView downloadCount;
        final TextView metadata;

        Holder(View itemView) {
            super(itemView);
            icon = itemView.findViewById(R.id.template_icon);
            downloadsIcon = itemView.findViewById(R.id.template_download_icon);
            metadataIcon = itemView.findViewById(R.id.template_metadata_icon);
            more = itemView.findViewById(R.id.template_more);
            title = itemView.findViewById(R.id.template_title);
            description = itemView.findViewById(R.id.template_description);
            category = itemView.findViewById(R.id.template_category);
            version = itemView.findViewById(R.id.template_version);
            downloadCount = itemView.findViewById(R.id.template_download_count);
            metadata = itemView.findViewById(R.id.template_metadata);
        }
    }
}
