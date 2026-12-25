package pro.sketchware.activities.ide;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.PopupWindow;

import java.util.List;

import pro.sketchware.databinding.IdePopupBinding;
import pro.sketchware.databinding.IdePopupItemBinding;
import pro.sketchware.utility.SketchwareUtil;

public class IdePopup {

    public static class Item {
        private final String label;
        private final int icon;
        private final boolean checked;
        private final Runnable action;

        public Item(String label, int icon, Runnable action) {
            this(label, icon, false, action);
        }

        public Item(String label, int icon, boolean checked, Runnable action) {
            this.label = label;
            this.icon = icon;
            this.checked = checked;
            this.action = action;
        }
    }

    private IdePopup() {
    }

    public static void show(View anchor, List<Item> items) {
        Context context = anchor.getContext();
        LayoutInflater inflater = LayoutInflater.from(context);
        IdePopupBinding binding = IdePopupBinding.inflate(inflater);
        PopupWindow popup = new PopupWindow(binding.getRoot(), SketchwareUtil.dpToPx(240),
                ViewGroup.LayoutParams.WRAP_CONTENT, true);
        popup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        popup.setOutsideTouchable(true);
        popup.setAnimationStyle(android.R.style.Animation_Dialog);

        for (Item item : items) {
            IdePopupItemBinding row = IdePopupItemBinding.inflate(inflater, binding.items, false);
            row.label.setText(item.label);
            row.icon.setImageResource(item.icon);
            row.check.setVisibility(item.checked ? View.VISIBLE : View.GONE);
            row.getRoot().setOnClickListener(v -> {
                popup.dismiss();
                item.action.run();
            });
            binding.items.addView(row.getRoot());
        }
        popup.showAsDropDown(anchor, 0, 0, Gravity.END);
    }
}
