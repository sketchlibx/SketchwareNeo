package pro.sketchware.activities.preview;

import android.os.Bundle;
import android.view.View;
import android.view.ViewTreeObserver;

import com.besome.sketch.beans.ViewBean;
import com.besome.sketch.editor.view.ItemView;
import com.besome.sketch.editor.view.ViewPane;
import com.besome.sketch.lib.base.BaseAppCompatActivity;

import java.util.ArrayList;

import a.a.a.jC;
import pro.sketchware.databinding.ActivityXmlBlueprintBinding;
import pro.sketchware.tools.ViewBeanParser;
import pro.sketchware.utility.SketchwareUtil;

public class XmlBlueprintActivity extends BaseAppCompatActivity {
    private ActivityXmlBlueprintBinding binding;
    private ViewPane pane;
    private String content;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(savedInstanceState);
        binding = ActivityXmlBlueprintBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        setSupportActionBar(binding.toolbar);
        getSupportActionBar().setTitle("Blueprint");
        getSupportActionBar().setSubtitle(getIntent().getStringExtra("title"));
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        binding.toolbar.setNavigationOnClickListener(v -> finish());

        content = getIntent().getStringExtra("xml");
        String scId = getIntent().getStringExtra("sc_id");
        pane = binding.pane;
        pane.initialize(scId, true);
        pane.updateRootLayout(scId, getIntent().getStringExtra("title"));
        pane.setResourceManager(jC.d(scId));
        binding.blueprint.setSource(pane);
        applySystemBarInsets(binding.getRoot());
    }

    @Override
    public void onPostCreate(Bundle savedInstanceState) {
        super.onPostCreate(savedInstanceState);
        if (content == null) {
            SketchwareUtil.toastError("The layout has no content.");
            return;
        }
        try {
            ArrayList<ViewBean> views = new ViewBeanParser(content).parse();
            for (int i = 0; i < views.size(); i++) {
                ViewBean view = views.get(i);
                if (i == 0) {
                    view.parent = "root";
                    view.parentType = 0;
                    view.preParent = null;
                    view.preParentType = -1;
                }
                View item = pane.createItemView(view);
                pane.addViewAndUpdateIndex(item);
                if (item instanceof ItemView itemView) itemView.setFixed(true);
            }
            pane.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
                @Override
                public void onGlobalLayout() {
                    ViewTreeObserver observer = pane.getViewTreeObserver();
                    if (observer.isAlive()) observer.removeOnGlobalLayoutListener(this);
                    binding.blueprint.invalidate();
                }
            });
        } catch (Exception e) {
            SketchwareUtil.toastError("Could not draw the blueprint: " + e.getMessage());
        }
    }
}
