package pro.sketchware.activities.about.adapters;

import static pro.sketchware.utility.UI.advancedCorners;
import static pro.sketchware.utility.UI.animateLayoutChanges;
import static pro.sketchware.utility.UI.shadAnim;

import android.annotation.SuppressLint;
import android.text.util.Linkify;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import pro.sketchware.R;
import pro.sketchware.activities.about.models.ReleaseChangelog;
import pro.sketchware.databinding.AboutChangelogBinding;
import pro.sketchware.utility.ThemeUtils;

public class ChangeLogAdapter extends RecyclerView.Adapter<ChangeLogAdapter.ViewHolder> {

    private final List<ReleaseChangelog.Release> changelog;
    private final Set<Integer> showingAdditionalInfoPositions = new HashSet<>();

    public ChangeLogAdapter(List<ReleaseChangelog.Release> data) {
        changelog = data;
    }

    @Override
    @NonNull
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        AboutChangelogBinding binding = AboutChangelogBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false);
        return new ViewHolder(binding);
    }

    @SuppressLint("SetTextI18n")
    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        ReleaseChangelog.Release release = changelog.get(position);
        holder.binding.tvTitle.setText("Sketchware Neo " + (release.version == null ? "" : release.version));
        holder.binding.tvTitle.setVisibility(View.VISIBLE);
        holder.binding.tvVariant.setVisibility(View.VISIBLE);
        holder.binding.tvVariant.setText(release.isBeta ? "Beta release" : "Official release");

        if (release.releaseDate > 0) {
            String date = new SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(new Date(release.releaseDate));
            holder.binding.tvReleaseNote.setText("Released on: " + date + "  ·  Code " + release.versionCode);
            holder.binding.tvReleaseNote.setVisibility(View.VISIBLE);
        } else {
            holder.binding.tvReleaseNote.setText("Version code " + release.versionCode);
            holder.binding.tvReleaseNote.setVisibility(View.VISIBLE);
        }

        StringBuilder highlights = new StringBuilder();
        if (release.highlights != null) {
            for (String highlight : release.highlights) {
                if (highlight == null || highlight.trim().isEmpty()) continue;
                if (highlights.length() > 0) highlights.append('\n');
                highlights.append("•  ").append(highlight.trim());
            }
        }
        holder.binding.tvSubTitle.setText(highlights.length() == 0 ? "No highlights were provided for this release." : highlights.toString());
        Linkify.addLinks(holder.binding.tvSubTitle, Linkify.WEB_URLS);

        boolean showingAdditionalInfo = showingAdditionalInfoPositions.contains(position);
        holder.binding.viewAdditionalInfo.setVisibility(showingAdditionalInfo ? View.VISIBLE : View.GONE);
        holder.binding.icArrow.setRotation(showingAdditionalInfo ? 0 : 180);
        holder.binding.icArrow.setOnClickListener(v -> holder.binding.logBackground.performClick());
        holder.binding.logBackground.setOnClickListener(v -> {
            if (showingAdditionalInfoPositions.contains(position)) {
                shadAnim(holder.binding.icArrow, "rotation", 180, 220);
                holder.binding.viewAdditionalInfo.setVisibility(View.GONE);
                showingAdditionalInfoPositions.remove(position);
            } else {
                shadAnim(holder.binding.icArrow, "rotation", 0, 220);
                holder.binding.viewAdditionalInfo.setVisibility(View.VISIBLE);
                showingAdditionalInfoPositions.add(position);
            }
            animateLayoutChanges(holder.binding.logBackground);
        });

        if (position == 0) {
            advancedCorners(holder.binding.viewLeftline, ThemeUtils.getColor(holder.itemView.getContext(), R.attr.colorPrimary));
        } else {
            holder.binding.viewLeftline.setBackground(null);
        }
    }

    @Override
    public int getItemCount() {
        return changelog == null ? 0 : changelog.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        public final AboutChangelogBinding binding;

        public ViewHolder(@NonNull AboutChangelogBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }
    }
}
