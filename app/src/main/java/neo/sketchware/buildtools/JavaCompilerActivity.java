package neo.sketchware.buildtools;

import android.os.Bundle;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.besome.sketch.lib.base.BaseAppCompatActivity;

import pro.sketchware.databinding.ActivityJavaCompilerBinding;

public class JavaCompilerActivity extends BaseAppCompatActivity {
    private ActivityJavaCompilerBinding binding;

    @Override
    public void onCreate(Bundle state) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(state);
        binding = ActivityJavaCompilerBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        BuildToolsUi.reveal(binding.getRoot());
        binding.toolbar.setNavigationOnClickListener(view -> finish());
        BuildToolsUi.setTextAnimated(binding.status, "Ready · Sketchware Neo compiles project Java source on-device with the embedded Eclipse JDT compiler (ECJ). The built-in project builder does not execute desktop javac, so a separate JDK is not required for normal Sketchware project builds.\n\nThe compiler and its runtime dependencies are bundled with the app. Keep the bundled compiler files intact when updating the project.");
        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.toolbar.setPadding(0, bars.top, 0, 0);
            binding.toolbar.getLayoutParams().height = dp(64) + bars.top;
            binding.getRoot().setPadding(0, 0, 0, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
