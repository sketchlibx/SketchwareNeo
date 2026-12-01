package neo.sketchware.buildtools;

import android.text.TextUtils;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.TextView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.textfield.TextInputLayout;

import java.util.ArrayList;

import pro.sketchware.R;

public final class BuildToolsUi {
    private BuildToolsUi() { }

    public static void setTextAnimated(TextView view, CharSequence value) {
        if (view == null || TextUtils.equals(view.getText(), value)) return;
        if (view.getWindowToken() == null) {
            view.setText(value);
            return;
        }
        float distance = 3f * view.getResources().getDisplayMetrics().density;
        view.animate().cancel();
        view.animate().alpha(0.35f).translationY(-distance).setDuration(85L)
                .withEndAction(() -> {
                    if (view.getWindowToken() == null) {
                        view.setText(value);
                        view.setAlpha(1f);
                        view.setTranslationY(0f);
                        return;
                    }
                    view.setText(value);
                    view.setTranslationY(distance);
                    view.animate().alpha(1f).translationY(0f).setDuration(170L)
                            .setInterpolator(new DecelerateInterpolator()).start();
                }).start();
    }

    public static void reveal(View root) {
        if (root == null) return;
        root.post(() -> {
            ArrayList<View> targets = new ArrayList<>();
            collect(root, targets);
            long delay = 0L;
            for (View view : targets) {
                if (view.getVisibility() != View.VISIBLE || Boolean.TRUE.equals(view.getTag(R.id.build_tools_reveal_tag))) continue;
                view.setTag(R.id.build_tools_reveal_tag, Boolean.TRUE);
                view.animate().cancel();
                view.setAlpha(0f);
                view.setTranslationY(8f * view.getResources().getDisplayMetrics().density);
                view.animate().alpha(1f).translationY(0f).setStartDelay(delay).setDuration(210L)
                        .setInterpolator(new DecelerateInterpolator()).start();
                delay = Math.min(delay + 18L, 108L);
            }
        });
    }

    private static void collect(View view, ArrayList<View> targets) {
        if (view instanceof MaterialCardView || view instanceof MaterialButton
                || view instanceof MaterialSwitch || view instanceof TextInputLayout
                || view instanceof LinearProgressIndicator || view instanceof TextView) {
            targets.add(view);
        }
        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) collect(group.getChildAt(i), targets);
        }
    }
}
