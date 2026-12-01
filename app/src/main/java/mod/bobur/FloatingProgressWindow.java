package mod.bobur;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;

import com.google.android.material.progressindicator.CircularProgressIndicator;

import pro.sketchware.R;
import pro.sketchware.databinding.WindowProgressBinding;

public class FloatingProgressWindow {

    private WindowManager windowManager;
    private WindowProgressBinding binding;
    private WindowManager.LayoutParams params;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private final int maxValue = 20;
    private volatile int latestProgress;
    private volatile boolean indeterminateProgress;
    private int initialX;
    private int initialY;
    private float initialTouchX;
    private float initialTouchY;

    @SuppressLint({"InflateParams", "ClickableViewAccessibility"})
    public void start(Context context) {
        Context appContext = context.getApplicationContext();
        handler.post(() -> {
            if (!Settings.canDrawOverlays(appContext)) return;
            try {
                if (binding == null) {
                    windowManager = (WindowManager) appContext.getSystemService(Context.WINDOW_SERVICE);
                    if (windowManager == null) return;
                    binding = WindowProgressBinding.inflate(LayoutInflater.from(new ContextThemeWrapper(appContext, R.style.Theme_SketchwarePro)));

                    CircularProgressIndicator progress = binding.progress;
                    progress.setMax(maxValue);
                    progress.setIndeterminate(indeterminateProgress);
                    progress.setProgress(latestProgress);
                    binding.text.setText(indeterminateProgress
                            ? "Working…"
                            : latestProgress + "/" + maxValue);

                    params = new WindowManager.LayoutParams(
                            WindowManager.LayoutParams.WRAP_CONTENT,
                            WindowManager.LayoutParams.WRAP_CONTENT,
                            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                            PixelFormat.TRANSLUCENT
                    );
                    params.gravity = Gravity.TOP | Gravity.START;
                    params.x = 200;
                    params.y = 400;

                    binding.getRoot().setOnTouchListener((v, event) -> {
                        if (params == null || windowManager == null || binding == null) return false;
                        switch (event.getAction()) {
                            case MotionEvent.ACTION_DOWN:
                                initialX = params.x;
                                initialY = params.y;
                                initialTouchX = event.getRawX();
                                initialTouchY = event.getRawY();
                                return true;
                            case MotionEvent.ACTION_MOVE:
                                params.x = initialX + (int) (event.getRawX() - initialTouchX);
                                params.y = initialY + (int) (event.getRawY() - initialTouchY);
                                try {
                                    windowManager.updateViewLayout(binding.getRoot(), params);
                                } catch (WindowManager.BadTokenException | IllegalArgumentException | SecurityException exception) {
                                    removeWindow();
                                }
                                return true;
                        }
                        return false;
                    });
                }

                if (binding.getRoot().getParent() == null) {
                    windowManager.addView(binding.getRoot(), params);
                } else {
                    binding.getRoot().setVisibility(View.VISIBLE);
                }
            } catch (WindowManager.BadTokenException | IllegalArgumentException | SecurityException exception) {
                removeWindow();
            }
        });
    }

    public void updateProgress(int value) {
        handler.post(() -> {
            if (value < 0) {
                indeterminateProgress = true;
            } else {
                latestProgress = Math.max(0, Math.min(value, maxValue));
                indeterminateProgress = false;
            }
            if (binding == null) return;
            binding.progress.setIndeterminate(indeterminateProgress);
            if (indeterminateProgress) {
                binding.text.setText("Working…");
            } else {
                binding.progress.setProgressCompat(latestProgress, true);
                binding.text.setText(latestProgress + "/" + maxValue);
            }
        });
    }

    public void resetProgress() {
        handler.post(() -> {
            latestProgress = 0;
            indeterminateProgress = false;
            if (binding != null) {
                binding.progress.setIndeterminate(false);
                binding.progress.setProgressCompat(0, false);
                binding.text.setText("0/" + maxValue);
            }
        });
    }

    public void stop() {
        handler.post(() -> {
            if (binding != null && binding.getRoot().getVisibility() == View.VISIBLE) {
                binding.getRoot().setVisibility(View.GONE);
            }
        });
    }

    public void exit() {
        handler.post(this::removeWindow);
    }

    private void removeWindow() {
        if (windowManager != null && binding != null && binding.getRoot().getParent() != null) {
            try {
                windowManager.removeView(binding.getRoot());
            } catch (WindowManager.BadTokenException | IllegalArgumentException | SecurityException ignored) {
            }
        }
        binding = null;
        windowManager = null;
        params = null;
    }
}
