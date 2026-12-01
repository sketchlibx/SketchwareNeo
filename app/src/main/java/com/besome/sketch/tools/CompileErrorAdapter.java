package com.besome.sketch.tools;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import pro.sketchware.R;
import pro.sketchware.utility.ThemeUtils;

public class CompileErrorAdapter extends RecyclerView.Adapter<CompileErrorAdapter.Holder> {
    public interface Listener {
        void onOpen(CompileErrorParser.Entry entry);
    }

    private final List<CompileErrorParser.Entry> items = new ArrayList<>();
    private final Listener listener;

    public CompileErrorAdapter(Listener listener) {
        this.listener = listener;
    }

    public void setItems(List<CompileErrorParser.Entry> entries) {
        items.clear();
        if (entries != null) items.addAll(entries);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_compile_error, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        CompileErrorParser.Entry entry = items.get(position);
        Context context = holder.itemView.getContext();
        holder.title.setText((entry.warning ? "Warning " : "Error ") + entry.number);
        holder.line.setVisibility(entry.line > 0 ? View.VISIBLE : View.GONE);
        holder.line.setText("Line " + entry.line);
        boolean night = (context.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        int warningText = night ? 0xFFFFD166 : 0xFF8A5A00;
        int warningPill = night ? 0xFF4A3B12 : 0xFFFFE9B8;
        if (entry.warning) {
            holder.line.setBackgroundTintList(android.content.res.ColorStateList.valueOf(warningPill));
            holder.line.setTextColor(warningText);
            holder.message.setTextColor(warningText);
        } else {
            holder.line.setBackgroundTintList(android.content.res.ColorStateList.valueOf(ThemeUtils.getColor(context, R.attr.colorErrorContainer)));
            holder.line.setTextColor(ThemeUtils.getColor(context, R.attr.colorOnErrorContainer));
            holder.message.setTextColor(ThemeUtils.getColor(context, R.attr.colorError));
        }
        boolean hasFile = !entry.fileName.isEmpty();
        holder.file.setVisibility(hasFile ? View.VISIBLE : View.GONE);
        holder.file.setText(entry.fileName);
        holder.path.setVisibility(hasFile ? View.VISIBLE : View.GONE);
        holder.path.setText(entry.filePath);
        holder.exactLine.setVisibility(entry.errorLine.isEmpty() ? View.GONE : View.VISIBLE);
        holder.exactLine.setText(entry.errorLine);
        holder.message.setText(entry.message.isEmpty() ? entry.rawBlock : entry.message);
        bindCode(context, holder, entry);
        boolean actionable = entry.hasLocation();
        holder.edit.setVisibility(actionable ? View.VISIBLE : View.GONE);
        holder.edit.setText(entry.isXml() ? "Tap to edit layout" : "Tap to edit and fix");
        View.OnClickListener open = v -> {
            if (listener != null && actionable) listener.onOpen(entry);
        };
        holder.edit.setOnClickListener(open);
        holder.card.setOnClickListener(open);
        holder.card.setClickable(actionable);
    }

    private void bindCode(Context context, Holder holder, CompileErrorParser.Entry entry) {
        holder.codeContainer.removeAllViews();
        List<String> lines = entry.snippet;
        int first = entry.snippetFirstLine;
        if (lines.isEmpty() && !entry.errorLine.isEmpty()) {
            lines = new ArrayList<>();
            lines.add(entry.errorLine);
            first = Math.max(entry.line, 1);
        }
        if (lines.isEmpty()) {
            holder.codeScroll.setVisibility(View.GONE);
            return;
        }
        holder.codeScroll.setVisibility(View.VISIBLE);
        float density = context.getResources().getDisplayMetrics().density;
        int surface = ThemeUtils.getColor(context, R.attr.colorSurfaceContainerHighest);
        int highlightDefault = ThemeUtils.getColor(context, R.attr.colorErrorContainer);
        int onSurface = ThemeUtils.getColor(context, R.attr.colorOnSurface);
        int onHighlight = entry.warning ? (warningHighlight(context) == 0xFF4A3B12 ? 0xFFFFD166 : 0xFF8A5A00) : ThemeUtils.getColor(context, R.attr.colorOnErrorContainer);
        int muted = ThemeUtils.getColor(context, R.attr.colorOnSurfaceVariant);
        GradientDrawable background = new GradientDrawable();
        background.setColor(surface);
        background.setCornerRadius(12 * density);
        holder.codeContainer.setBackground(background);
        for (int i = 0; i < lines.size(); i++) {
            int number = first + i;
            boolean problem = number == entry.line;
            int highlight = problem && entry.warning ? warningHighlight(context) : highlightDefault;
            TextView row = new TextView(context);
            row.setTypeface(Typeface.MONOSPACE, problem ? Typeface.BOLD : Typeface.NORMAL);
            row.setTextSize(12);
            row.setSingleLine(true);
            row.setText(String.format(Locale.ROOT, "%4d  %s", number, lines.get(i).replace("\t", "    ")));
            row.setTextColor(problem ? onHighlight : onSurface);
            if (!problem) row.setTextColor(muted);
            row.setPadding((int) (12 * density), (int) (2 * density), (int) (12 * density), (int) (2 * density));
            if (problem) row.setBackgroundColor(highlight);
            holder.codeContainer.addView(row, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
    }

    private static int warningHighlight(Context context) {
        boolean night = (context.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        return night ? 0xFF4A3B12 : 0xFFFFE9B8;
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final View card;
        final TextView title;
        final TextView line;
        final TextView file;
        final TextView path;
        final TextView exactLine;
        final TextView message;
        final View codeScroll;
        final LinearLayout codeContainer;
        final MaterialButton edit;

        Holder(View itemView) {
            super(itemView);
            card = itemView.findViewById(R.id.cardCompileError);
            title = itemView.findViewById(R.id.textErrorTitle);
            line = itemView.findViewById(R.id.textErrorLine);
            file = itemView.findViewById(R.id.textErrorFile);
            path = itemView.findViewById(R.id.textErrorPath);
            exactLine = itemView.findViewById(R.id.textErrorExactLine);
            message = itemView.findViewById(R.id.textErrorMessage);
            codeScroll = itemView.findViewById(R.id.scrollErrorCode);
            codeContainer = itemView.findViewById(R.id.containerErrorCode);
            edit = itemView.findViewById(R.id.buttonErrorEdit);
        }
    }
}
