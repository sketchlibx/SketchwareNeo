package com.besome.sketch.editor.view;

import android.animation.ObjectAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import com.google.android.material.button.MaterialButton;
import com.besome.sketch.design.DesignActivity;
import android.content.ContextWrapper;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Typeface;
import android.os.Handler;
import android.os.Vibrator;
import android.util.AttributeSet;
import android.util.Log;
import android.transition.TransitionManager;
import android.transition.ChangeBounds;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ScaleGestureDetector;
import android.widget.ImageButton;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;
import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;
import androidx.annotation.StringRes;
import androidx.appcompat.content.res.AppCompatResources;

import com.besome.sketch.beans.ProjectFileBean;
import com.besome.sketch.beans.ProjectResourceBean;
import com.besome.sketch.beans.ViewBean;
import com.besome.sketch.beans.WidgetCollectionBean;
import com.besome.sketch.editor.view.item.ItemCardView;
import com.besome.sketch.editor.view.item.ItemConstraintLayout;
import com.besome.sketch.editor.view.item.ItemHorizontalScrollView;
import com.besome.sketch.editor.view.item.ItemLinearLayout;
import com.besome.sketch.editor.view.item.ItemRelativeLayout;
import com.besome.sketch.editor.view.item.ItemVerticalScrollView;
import com.besome.sketch.editor.view.palette.IconAdView;
import com.besome.sketch.editor.view.palette.IconBase;
import com.besome.sketch.editor.view.palette.IconLinearHorizontal;
import com.besome.sketch.editor.view.palette.IconLinearVertical;
import com.besome.sketch.editor.view.palette.IconMapView;
import com.besome.sketch.editor.view.palette.PaletteFavorite;
import com.besome.sketch.editor.view.palette.PaletteWidget;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;

import a.a.a.DB;
import a.a.a.GB;
import a.a.a.Iw;
import a.a.a.Op;
import a.a.a.Rp;
import a.a.a.ay;
import a.a.a.bB;
import a.a.a.cC;
import a.a.a.cy;
import a.a.a.jC;
import pro.sketchware.databinding.ViewCanvasToolsBinding;
import a.a.a.oB;
import a.a.a.uy;
import a.a.a.wB;
import a.a.a.wq;
import mod.agus.jcoderz.beans.ViewBeans;
import mod.hey.studios.util.ProjectFile;
import mod.jbk.util.LogUtil;
import pro.sketchware.R;
import com.besome.sketch.editor.manage.library.material3.Material3LibraryManager;
import pro.sketchware.utility.ThemeUtils;
import pro.sketchware.utility.SketchwareUtil;
import pro.sketchware.widgets.IconCustomWidget;
import pro.sketchware.widgets.WidgetsCreatorManager;

@SuppressLint({"ClickableViewAccessibility", "SetTextI18n"})
public class ViewEditor extends RelativeLayout implements View.OnClickListener, View.OnTouchListener, CanvasTools.Host {
    private final int[] posDummy = new int[2];
    private final Handler handler = new Handler();
    public boolean isLayoutChanged = true;
    public PaletteWidget paletteWidget;
    public WidgetsCreatorManager widgetsCreatorManager;
    private ObjectAnimator animatorTranslateX;
    private boolean isAnimating = false;
    private boolean C = false;
    private boolean D = false;
    private ItemView selectedItem;
    private int defaultIconWidth = 50;
    private int defaultIconHeight = 30;
    private boolean useVibrate;
    private cy widgetSelectedListener;
    private Iw propertyClickListener;
    private DraggingListener draggingListener;
    private ay historyChangeListener;
    private ProjectFileBean projectFileBean;
    private boolean S = true;
    private boolean T = false;
    private LinearLayout paletteGroup;
    private String a;
    private FrameLayout aa;
    private LinearLayout layoutPalette;
    private FrameLayout previewSurface;
    private int previewWidthDp = 360;
    private int previewHeightDp = 800;
    private boolean phoneFrameEnabled;
    private boolean previewFullscreen;
    private float previewZoom = 1f;
    private ScaleGestureDetector pinchDetector;
    private ImageButton togglePalette;
    private CanvasTools canvasTools;
    private MaterialButton addWidgetButton;
    private boolean animateCanvas;
    private boolean sheetDragStarted;
    private float sheetDownX;
    private float sheetDownY;
    private boolean paletteHidden;
    private boolean pinching;
    private boolean panning;
    private float panX;
    private float panY;
    private float lastPanX;
    private float lastPanY;
    private float frameBaseX;
    private float frameBaseY;
    private float frameWidth;
    private float frameHeight;
    private String b;
    private int screenType;
    private boolean da = true;
    private int[] countItems = new int[20];
    private float dip = 0;
    private int displayWidth;
    private int displayHeight;
    private PaletteFavorite paletteFavorite;
    private LinearLayout bgStatus;
    private TextView fileName;
    private ImageView imgPhoneTopBg;
    private LinearLayout toolbar;
    private ViewPane viewPane;
    private Vibrator vibrator;
    private View currentTouchedView = null;
    private boolean isDragged = false;
    private float posInitX = 0;
    private float posInitY = 0;
    private int minDist = 0;
    private ViewDummy dummyView;
    private ImageView deleteIcon;
    private TextView deleteText;
    private MaterialCardView deleteView;
    private ObjectAnimator animatorTranslateY;
    private int colorSurfaceContainerHighest;
    private int colorCoolGreenContainer;
    private int colorCoolGreen;
    private int colorError;
    private final Runnable longPressRunnable = this::e;
    private int colorErrorContainer;

    public ViewEditor(Context context) {
        this(context, null);
    }

    public ViewEditor(Context context, AttributeSet attrs) {
        super(context, attrs);
        initialize(context);
    }

    public static void shakeView(View view) {
        ObjectAnimator
                .ofFloat(view, "translationX", 0, 35, -35, 35, -35, 25, -25, 12, -12, 0)
                .setDuration(200)
                .start();
    }

    private void animateUpDown() {
    animatorTranslateY = ObjectAnimator.ofFloat(deleteView, "TranslationY", deleteView.getHeight() * 2, 0.0f);
    animatorTranslateY.setDuration(500L);
    animatorTranslateY.setInterpolator(new OvershootInterpolator());
    animatorTranslateY.addListener(new AnimatorListenerAdapter() {
        @Override
        public void onAnimationEnd(Animator animation) {
            isAnimating = false;
        }
    });

    animatorTranslateX = ObjectAnimator.ofFloat(deleteView, "TranslationY", 0.0f, deleteView.getHeight() * 2);
    animatorTranslateX.setDuration(300L);
    animatorTranslateX.setInterpolator(new DecelerateInterpolator());
    animatorTranslateX.addListener(new AnimatorListenerAdapter() {
        @Override
        public void onAnimationEnd(Animator animation) {
            deleteView.setVisibility(View.GONE);
            isAnimating = false;
        }
    });
}

    private void addPaletteGroupItems() {
        LinearLayout.LayoutParams paletteLayoutParams =
                new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT);
        paletteLayoutParams.weight = 1f;

        PaletteGroupItem basicPalette = new PaletteGroupItem(getContext());
        basicPalette.setLayoutParams(paletteLayoutParams);
        basicPalette.setPaletteGroup(PaletteGroup.BASIC);
        basicPalette.setSelected(true);

        PaletteGroupItem favoritePalette = new PaletteGroupItem(getContext());
        favoritePalette.setLayoutParams(paletteLayoutParams);
        favoritePalette.setPaletteGroup(PaletteGroup.FAVORITE);
        favoritePalette.setSelected(false);
        favoritePalette.animate().scaleX(0.9f).scaleY(0.9f).alpha(0.6f).start();

        basicPalette.setOnClickListener(v -> {
            showPaletteWidget();
            basicPalette.animate().scaleX(1).scaleY(1).alpha(1).start();
            favoritePalette.animate().scaleX(0.9f).scaleY(0.9f).alpha(0.6f).start();
            basicPalette.setSelected(true);
            favoritePalette.setSelected(false);
        });

        favoritePalette.setOnClickListener(v -> {
            showPaletteFavorite();
            basicPalette.animate().scaleX(0.9f).scaleY(0.9f).alpha(0.6f).start();
            favoritePalette.animate().scaleX(1).scaleY(1).alpha(1).start();
            basicPalette.setSelected(false);
            favoritePalette.setSelected(true);
        });

        paletteGroup.addView(basicPalette);
        paletteGroup.addView(favoritePalette);
    }

    public ProjectFileBean getProjectFile() {
        return projectFileBean;
    }

    public void h() {
        viewPane.setResourceManager(jC.d(a));
    }

    public void i() {
        if (selectedItem != null) {
            selectedItem.setSelection(false);
            selectedItem = null;
        }
        if (widgetSelectedListener != null) widgetSelectedListener.a(false, "");
    }

    public void j() {
        viewPane.updateRootLayout(a, projectFileBean.getXmlName());
        viewPane.clearViewPane();
        l();
        i();
    }

    public void removeFab() {
        viewPane.removeFabView();
    }

    public void l() {
        countItems = new int[99];
    }

    private void showMoreProperties() {
        if (propertyClickListener != null) propertyClickListener.a(b, selectedItem.getBean());
    }

    private void showPaletteFavorite() {
        paletteWidget.animate()
                .alpha(0f)
                .setDuration(100)
                .withEndAction(() -> {
                    paletteWidget.setVisibility(View.GONE);
                    paletteFavorite.setAlpha(0f);
                    paletteFavorite.setVisibility(View.VISIBLE);
                    paletteFavorite.animate()
                            .alpha(1f)
                            .setDuration(100)
                            .start();
                })
                .start();
    }

    private void showPaletteWidget() {
        paletteFavorite.animate()
                .alpha(0f)
                .setDuration(100)
                .withEndAction(() -> {
                    paletteFavorite.setVisibility(View.GONE);
                    paletteWidget.setAlpha(0f);
                    paletteWidget.setVisibility(View.VISIBLE);
                    paletteWidget.animate()
                            .alpha(1f)
                            .setDuration(100)
                            .start();
                })
                .start();
    }

    @Override
    public void onClick(View view) {
        int id = view.getId();
        if (id == R.id.btn_editproperties) {
            showMoreProperties();
        }
    }

    @Override
    public void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        if (isLayoutChanged) a();
    }

    @Override
    public boolean onTouch(View view, MotionEvent motionEvent) {
        boolean fromSheet = canvasTools.isSheetItem(view);
        int before = fromSheet ? widgetCount() : 0;
        int action = motionEvent.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            sheetDragStarted = false;
            sheetDownX = motionEvent.getRawX();
            sheetDownY = motionEvent.getRawY();
        }
        boolean handled = handleTouch(view, motionEvent);
        int slop = ViewConfiguration.get(getContext()).getScaledTouchSlop();
        if (fromSheet && action == MotionEvent.ACTION_UP && !sheetDragStarted
                && Math.abs(motionEvent.getRawX() - sheetDownX) < slop
                && Math.abs(motionEvent.getRawY() - sheetDownY) < slop) {
            canvasTools.getCatalog().togglePin(view);
        }
        if (fromSheet && (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL)) {
            canvasTools.onDragFinished(widgetCount() > before);
        }
        return handled;
    }

    private int widgetCount() {
        return jC.a(a).d(projectFileBean.getXmlName()).size();
    }

    private boolean handleTouch(View view, MotionEvent motionEvent) {
        String str;
        int actionMasked = motionEvent.getActionMasked();
        if (motionEvent.getPointerId(motionEvent.getActionIndex()) > 0) {
            return true;
        }
        if (view == viewPane) {
            if (actionMasked == MotionEvent.ACTION_DOWN) {
                i();
                currentTouchedView = null;
            }
            return true;
        } else if (actionMasked == MotionEvent.ACTION_DOWN) {
            isDragged = false;
            posInitX = motionEvent.getRawX();
            posInitY = motionEvent.getRawY();
            currentTouchedView = view;
            if (view instanceof ItemView bean && bean.getFixed()) {
                return true;
            }
            if (isInsideItemScrollView(view) && draggingListener != null) {
                draggingListener.b();
            }
            handler.postDelayed(longPressRunnable, ViewConfiguration.getLongPressTimeout() / 2);
            return true;
        } else if (actionMasked != MotionEvent.ACTION_UP) {
            if (actionMasked != MotionEvent.ACTION_MOVE) {
                if (actionMasked == MotionEvent.ACTION_CANCEL || actionMasked == MotionEvent.ACTION_SCROLL) {
                    paletteWidget.setScrollEnabled(true);
                    paletteFavorite.setScrollEnabled(true);
                    if (draggingListener != null) {
                        draggingListener.d();
                    }
                    b(false, false);
                    dummyView.setDummyVisibility(View.GONE);
                    viewPane.clearViews();
                    handler.removeCallbacks(longPressRunnable);
                    isDragged = false;
                    return true;
                }
                if (deleteView.getVisibility() == View.VISIBLE) {
                animateUpDown();
                animatorTranslateX.start();
                deleteView.setVisibility(View.GONE);
                C = false;
                }
                return true;
            } else if (!isDragged) {
                if (Math.abs(posInitX - motionEvent.getRawX()) >= minDist || Math.abs(posInitY - motionEvent.getRawY()) >= minDist) {
                    currentTouchedView = null;
                    handler.removeCallbacks(longPressRunnable);
                    return true;
                }
                return true;
            } else {
                handler.removeCallbacks(longPressRunnable);
                dummyView.a(view, motionEvent.getRawX(), motionEvent.getRawY(), posInitX, posInitY);
                if (hitTestIconDelete(motionEvent.getRawX(), motionEvent.getRawY())) {
                    dummyView.setAllow(true);
                    updateDeleteIcon(true, currentTouchedView instanceof IconCustomWidget);
                    return true;
                }
                if (D) updateDeleteIcon(false, currentTouchedView instanceof IconCustomWidget);
                if (hitTestToPane(motionEvent.getRawX(), motionEvent.getRawY())) {
                    dummyView.setAllow(true);
                    boolean isNotIcon = !isViewAnIconBase(currentTouchedView);
                    int width = isNotIcon ? currentTouchedView.getWidth() : currentTouchedView instanceof IconLinearHorizontal ?
                            ViewGroup.LayoutParams.MATCH_PARENT : defaultIconWidth;
                    int height = isNotIcon ? currentTouchedView.getHeight() : currentTouchedView instanceof IconLinearVertical ?
                            ViewGroup.LayoutParams.MATCH_PARENT : defaultIconHeight;
                    viewPane.updateView((int) motionEvent.getRawX(), (int) motionEvent.getRawY(), width, height);
                } else {
                    dummyView.setAllow(false);
                    viewPane.resetView(true);
                }
                
                return true;
            }
        } else if (!isDragged) {
            if (currentTouchedView instanceof ItemView sy) {
                a(sy, true);
            }
            if (draggingListener != null) {
                draggingListener.d();
            }
            dummyView.setDummyVisibility(View.GONE);
            currentTouchedView = null;
            viewPane.clearViews();
            handler.removeCallbacks(longPressRunnable);
            return true;
        } else {
            lol:
            if (dummyView.getAllow()) {
                if (D && currentTouchedView instanceof ItemView widget) {
                    deleteWidget(widget.getBean());
                    break lol;
                }
                if (D && currentTouchedView instanceof uy collectionWidget) {
                    deleteWidgetFromCollection(collectionWidget.getName());
                    break lol;
                }
                if (D && currentTouchedView instanceof IconCustomWidget) {
                    widgetsCreatorManager.showActionsDialog((int) view.getTag());
                    break lol;
                }
                viewPane.resetView(false);
                if (currentTouchedView instanceof uy uyVar) {
                    ArrayList<ViewBean> arrayList = new ArrayList<>();
                    oB oBVar = new oB();
                    boolean areImagesAdded = false;
                    for (int i3 = 0; i3 < uyVar.getData().size(); i3++) {
                        ViewBean viewBean = uyVar.getData().get(i3);
                        arrayList.add(viewBean.clone());
                        String backgroundResource = viewBean.layout.backgroundResource;
                        String resName = viewBean.image.resName;
                        if (!jC.d(a).l(backgroundResource) && Op.g().b(backgroundResource)) {
                            ProjectResourceBean a2 = Op.g().a(backgroundResource);
                            try {
                                oBVar.a(wq.a() + File.separator + "image" + File.separator + "data" + File.separator + a2.resFullName, wq.g() + File.separator + a + File.separator + a2.resFullName);
                            } catch (Exception e) {
                                LogUtil.e("ViewEditor", "", e);
                            }
                            jC.d(a).b.add(a2);
                            areImagesAdded = true;
                        }
                        if (!jC.d(a).l(resName) && Op.g().b(resName)) {
                            ProjectResourceBean a3 = Op.g().a(resName);
                            try {
                                oBVar.a(wq.a() + File.separator + "image" + File.separator + "data" + File.separator + a3.resFullName, wq.g() + File.separator + a + File.separator + a3.resFullName);
                            } catch (Exception e2) {
                                LogUtil.e("ViewEditor", "", e2);
                            }
                            jC.d(a).b.add(a3);
                            areImagesAdded = true;
                        }
                    }
                    if (areImagesAdded) {
                        bB.a(getContext(), getString(R.string.view_widget_favorites_image_auto_added), bB.TOAST_NORMAL).show();
                    }
                    if (!arrayList.isEmpty()) {
                        HashMap<String, String> idMappings = new HashMap<>();
                        viewPane.updateViewBeanProperties(arrayList.get(0), (int) motionEvent.getRawX(), (int) motionEvent.getRawY());
                        for (ViewBean next : arrayList) {
                            if (jC.a(a).h(projectFileBean.getXmlName(), next.id)) {
                                idMappings.put(next.id, generateWidgetId(next));
                            } else {
                                idMappings.put(next.id, next.id);
                            }
                            next.id = idMappings.get(next.id);
                            if (arrayList.indexOf(next) != 0 && (str = next.parent) != null && !str.isEmpty()) {
                                next.parent = idMappings.get(next.parent);
                            }
                            jC.a(a).a(b, next);
                        }
                        a(a(arrayList, true), true);
                    }
                } else if (currentTouchedView instanceof IconBase icon) {
                    ViewBean bean = icon.getBean();
                    if (bean == null) {
                        LogUtil.e("ViewEditor", "Palette icon has no ViewBean; name=" + icon.getName());
                        bB.b(getContext(), "This palette component is not registered correctly.", bB.TOAST_NORMAL).show();
                        break lol;
                    }
                    if (isMaterial3View(bean) && !isMaterial3EnabledForCurrentProject()) {
                        LogUtil.e("ViewEditor", "Blocked Material 3 component while Material 3 is disabled: " + icon.getName());
                        bB.b(getContext(), getString(R.string.design_library_guide_setup_first), bB.TOAST_NORMAL).show();
                        break lol;
                    }
                    bean.id = generateWidgetId(bean);
                    viewPane.updateViewBeanProperties(bean, (int) motionEvent.getRawX(), (int) motionEvent.getRawY());
                    jC.a(a).a(b, bean);
                    if (bean.type == 3 && projectFileBean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_ACTIVITY) {
                        jC.a(a).a(projectFileBean.getJavaName(), 1, bean.type, bean.id, "onClick");
                    }
                    a(a(bean, true), true);
                } else if (currentTouchedView instanceof ItemView sy) {
                    ViewBean bean = sy.getBean();
                    viewPane.updateViewBeanProperties(bean, (int) motionEvent.getRawX(), (int) motionEvent.getRawY());
                    a(b(bean, true), true);
                }
            } else {
                if (currentTouchedView instanceof ItemView) {
                    currentTouchedView.setVisibility(View.VISIBLE);
                }
            }
            paletteWidget.setScrollEnabled(true);
            paletteFavorite.setScrollEnabled(true);
            if (draggingListener != null) {
                draggingListener.d();
            }
            b(false, false);
            dummyView.setDummyVisibility(View.GONE);
            currentTouchedView = null;
            viewPane.clearViews();
            handler.removeCallbacks(longPressRunnable);
            isDragged = false;
            return true;
        }
    }

    public void deleteWidget(ViewBean viewBean) {
        ArrayList<ViewBean> b2 = jC.a(a).b(b, viewBean);
        for (int size = b2.size() - 1; size >= 0; size--) {
            jC.a(a).a(projectFileBean, b2.get(size));
        }
        b(b2, true);
    }

    public void setFavoriteData(ArrayList<WidgetCollectionBean> arrayList) {
        clearCollectionWidget();
        for (WidgetCollectionBean next : arrayList) {
            addFavoriteViews(next.name, next.widgets);
        }
    }

    public void setIsAdLoaded(boolean z) {
        da = z;
    }

    public void setOnDraggingListener(DraggingListener dragListener) {
        draggingListener = dragListener;
    }

    public void setOnHistoryChangeListener(ay ayVar) {
        historyChangeListener = ayVar;
    }

    public void notifyHistoryChanged() {
        if (historyChangeListener != null) {
            historyChangeListener.a();
        }
    }

    public void setOnPropertyClickListener(Iw iw) {
        propertyClickListener = iw;
    }

    public void setOnWidgetSelectedListener(cy cyVar) {
        widgetSelectedListener = cyVar;
    }

    public void setPaletteLayoutVisible(int i) {
        paletteWidget.setLayoutVisible(i);
    }

    public void setScreenType(int i) {
        if (i == 1) {
            screenType = 0;
        } else {
            screenType = 1;
        }
    }

    public void setPreviewDeviceSettings(int widthDp, int heightDp, boolean phoneFrame) {
        if (widthDp < 200 || widthDp > 2000 || heightDp < 300 || heightDp > 3000) return;
        previewWidthDp = widthDp;
        previewHeightDp = heightDp;
        phoneFrameEnabled = phoneFrame;
        isLayoutChanged = true;
        requestLayout();
    }

    public void adjustPreviewZoom(float multiplier) {
        if (Float.isNaN(multiplier) || Float.isInfinite(multiplier) || multiplier <= 0f) return;
        previewZoom = Math.max(0.25f, Math.min(2f, previewZoom * multiplier));
        isLayoutChanged = true;
        requestLayout();
        invalidate();
        notifyZoomChanged();
    }

    public void resetPreviewZoom() {
        previewZoom = 1f;
        isLayoutChanged = true;
        requestLayout();
        invalidate();
        resetPan();
        notifyZoomChanged();
    }

    public int stepPreviewZoom(float delta) {
        animateCanvas = true;
        previewZoom = Math.max(0.25f, Math.min(2f, Math.round((previewZoom + delta) * 10f) / 10f));
        isLayoutChanged = true;
        requestLayout();
        invalidate();
        return getPreviewZoomPercent();
    }

    public void setPreviewZoomPercent(int percent) {
        previewZoom = Math.max(0.25f, Math.min(2f, percent / 100f));
        isLayoutChanged = true;
        requestLayout();
        invalidate();
        notifyZoomChanged();
    }

    public int getPreviewZoomPercent() {
        return Math.round(previewZoom * 100f);
    }

    public void setPreviewFullscreen(boolean fullscreen) {
        previewFullscreen = fullscreen;
        if (layoutPalette != null) {
            layoutPalette.animate().cancel();
            layoutPalette.setTranslationX(0f);
            layoutPalette.setVisibility(fullscreen || paletteHidden ? View.GONE : View.VISIBLE);
        }
        if (togglePalette != null) togglePalette.setVisibility(fullscreen ? View.GONE : View.VISIBLE);
        isLayoutChanged = true;
        requestLayout();
    }

    private void setupCanvas(Context context) {
        float density = getResources().getDisplayMetrics().density;
        applyCanvasStyle();
        setupAddWidgetButton();

        togglePalette = findViewById(R.id.toggle_palette);
        togglePalette.setRotation(180f);
        togglePalette.setOnClickListener(v -> setPaletteHidden(!paletteHidden));

        pinchDetector = new ScaleGestureDetector(context, new ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override
            public boolean onScale(@NonNull ScaleGestureDetector detector) {
                if (!isZoomLocked()) adjustPreviewZoom(detector.getScaleFactor());
                return true;
            }
        });
    }

    private void applyCanvasStyle() {
        int background = ThemeUtils.getColor(getContext(), R.attr.colorSurface);
        int dot = ThemeUtils.getColor(getContext(), R.attr.colorOutlineVariant);
        if (canvasTools.getCanvasTheme() == CanvasTools.THEME_LIGHT) {
            background = 0xfff4f5f7;
            dot = 0xffc3c7d0;
        } else if (canvasTools.getCanvasTheme() == CanvasTools.THEME_DARK) {
            background = 0xff121316;
            dot = 0xff3a3d44;
        }
        previewSurface.setBackground(new DottedCanvasDrawable(background,
                canvasTools.isDotGridEnabled() ? dot : background, getResources().getDisplayMetrics().density));
    }

    @Override
    public void onCanvasStyleChanged() {
        applyCanvasStyle();
        isLayoutChanged = true;
        requestLayout();
    }

    @Override
    public void rotateDevice() {
        applyDevice(previewHeightDp, previewWidthDp, phoneFrameEnabled);
    }

    @Override
    public String getProjectId() {
        return a;
    }

    @Override
    public String getLayoutName() {
        return projectFileBean.getXmlName();
    }

    private void setPaletteHidden(boolean hidden) {
        paletteHidden = hidden;
        togglePalette.animate().rotation(hidden ? 0f : 180f).setDuration(180).start();
        togglePalette.setContentDescription(hidden ? "Show widget panel" : "Hide widget panel");
        layoutPalette.animate().cancel();
        if (hidden) {
            layoutPalette.animate()
                    .translationX(-layoutPalette.getWidth())
                    .setDuration(180)
                    .withEndAction(() -> {
                        layoutPalette.setVisibility(View.GONE);
                        layoutPalette.setTranslationX(0f);
                        refreshPreviewAtDefaultZoom();
                    })
                    .start();
        } else {
            layoutPalette.setTranslationX(-layoutPalette.getLayoutParams().width);
            layoutPalette.setVisibility(View.VISIBLE);
            layoutPalette.animate().translationX(0f).setDuration(180).start();
            refreshPreviewAtDefaultZoom();
        }
    }

    private void refreshPreviewAtDefaultZoom() {
        post(() -> {
            resetPan();
            if (isZoomLocked()) {
                isLayoutChanged = true;
                requestLayout();
            } else {
                resetPreviewZoom();
            }
        });
    }

    private boolean isOnCanvas(MotionEvent event) {
        return event.getX() >= previewSurface.getLeft() && event.getX() <= previewSurface.getRight()
                && event.getY() >= previewSurface.getTop() && event.getY() <= previewSurface.getBottom();
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent event) {
        int action = event.getActionMasked();
        boolean onCanvas = !canvasTools.isSheetShowing() && isOnCanvas(event);
        if (action == MotionEvent.ACTION_DOWN) {
            pinching = false;
            panning = onCanvas && !isOnFrame(event) && !isOnToggle(event);
            rememberPan(event);
            if (panning) getParent().requestDisallowInterceptTouchEvent(true);
        }
        if (action == MotionEvent.ACTION_POINTER_DOWN && !pinching && onCanvas) {
            pinching = true;
            MotionEvent cancel = MotionEvent.obtain(event);
            cancel.setAction(MotionEvent.ACTION_CANCEL);
            super.dispatchTouchEvent(cancel);
            cancel.recycle();
            getParent().requestDisallowInterceptTouchEvent(true);
        }
        pinchDetector.onTouchEvent(event);
        if (action == MotionEvent.ACTION_POINTER_DOWN || action == MotionEvent.ACTION_POINTER_UP) {
            rememberPan(event);
        } else if (action == MotionEvent.ACTION_MOVE && (pinching || panning)) {
            float x = centroid(event, true);
            float y = centroid(event, false);
            moveCanvas(x - lastPanX, y - lastPanY);
            lastPanX = x;
            lastPanY = y;
        }
        if (pinching || panning) return true;
        boolean handled = super.dispatchTouchEvent(event);
        return handled || (action == MotionEvent.ACTION_DOWN && onCanvas);
    }

    private void rememberPan(MotionEvent event) {
        lastPanX = centroid(event, true);
        lastPanY = centroid(event, false);
    }

    private float centroid(MotionEvent event, boolean horizontal) {
        int skip = event.getActionMasked() == MotionEvent.ACTION_POINTER_UP ? event.getActionIndex() : -1;
        float total = 0f;
        int count = 0;
        for (int i = 0; i < event.getPointerCount(); i++) {
            if (i == skip) continue;
            total += horizontal ? event.getX(i) : event.getY(i);
            count++;
        }
        return count == 0 ? 0f : total / count;
    }

    private boolean isOnFrame(MotionEvent event) {
        float x = event.getX() - previewSurface.getLeft() - aa.getX();
        float y = event.getY() - previewSurface.getTop() - aa.getY();
        return x >= 0 && y >= 0 && x <= frameWidth && y <= frameHeight;
    }

    private boolean isOnToggle(MotionEvent event) {
        return isInside(togglePalette, event) || isInside(addWidgetButton, event);
    }

    private boolean isInside(View view, MotionEvent event) {
        return view != null && view.getVisibility() == View.VISIBLE
                && event.getX() >= view.getLeft() && event.getX() <= view.getRight()
                && event.getY() >= view.getTop() && event.getY() <= view.getBottom();
    }

    private void moveCanvas(float deltaX, float deltaY) {
        float limitX = Math.max(previewSurface.getWidth(), frameWidth) * 0.75f;
        float limitY = Math.max(previewSurface.getHeight(), frameHeight) * 0.75f;
        panX = Math.max(-limitX, Math.min(limitX, panX + deltaX));
        panY = Math.max(-limitY, Math.min(limitY, panY + deltaY));
        aa.setX(frameBaseX + panX);
        aa.setY(frameBaseY + panY);
    }

    private void resetPan() {
        panX = 0f;
        panY = 0f;
    }

    private DesignActivity designActivity() {
        Context current = getContext();
        while (current instanceof ContextWrapper wrapper) {
            if (current instanceof DesignActivity activity) return activity;
            current = wrapper.getBaseContext();
        }
        return null;
    }

    private boolean isZoomLocked() {
        DesignActivity activity = designActivity();
        return activity != null && activity.isPreviewZoomLocked();
    }

    private void notifyZoomChanged() {
        DesignActivity activity = designActivity();
        if (activity != null) activity.onPreviewZoomChanged(getPreviewZoomPercent());
    }

    public void showAddWidget() {
        canvasTools.showSheet();
    }

    public void showCanvasSettings() {
        canvasTools.showSettings();
    }

    @Override
    public void onSheetVisibilityChanged(boolean visible) {
        DesignActivity activity = designActivity();
        if (activity != null) activity.setPreviewToolsVisible(!visible);
        if (addWidgetButton != null) addWidgetButton.setVisibility(visible ? View.GONE : View.VISIBLE);
    }

    @Override
    public void selectDevice(int widthDp, int heightDp) {
        applyDevice(widthDp, heightDp, phoneFrameEnabled);
    }

    @Override
    public int getDeviceWidth() {
        return previewWidthDp;
    }

    @Override
    public int getDeviceHeight() {
        return previewHeightDp;
    }

    @Override
    public boolean isFrameEnabled() {
        return phoneFrameEnabled;
    }

    @Override
    public void setFrameEnabled(boolean enabled) {
        applyDevice(previewWidthDp, previewHeightDp, enabled);
    }

    private void applyDevice(int widthDp, int heightDp, boolean framed) {
        getContext().getSharedPreferences("design_preview", Context.MODE_PRIVATE).edit()
                .putInt("width", widthDp)
                .putInt("height", heightDp)
                .putBoolean("frame", framed)
                .apply();
        resetPan();
        animateCanvas = true;
        setPreviewDeviceSettings(widthDp, heightDp, framed);
        isLayoutChanged = true;
        requestLayout();
    }

    private void initialize(Context context) {
        wB.a(context, this, R.layout.view_editor);

        paletteWidget = findViewById(R.id.palette_widget);
        canvasTools = new CanvasTools(context, ViewCanvasToolsBinding.bind(findViewById(R.id.canvas_tools)), this);
        paletteWidget.mirror = canvasTools.getSheetPalette();
        paletteWidget.catalog = canvasTools.getCatalog();
        paletteFavorite = findViewById(R.id.palette_favorite);
        dummyView = findViewById(R.id.dummy);
        deleteIcon = findViewById(R.id.icon_delete);
        deleteText = findViewById(R.id.text_delete);
        deleteView = findViewById(R.id.delete_view);
        previewSurface = findViewById(R.id.shape);
        layoutPalette = findViewById(R.id.layout_palette);
        paletteGroup = findViewById(R.id.palette_group);

        addPaletteGroupItems();
        setupCanvas(context);

        findViewById(R.id.btn_editproperties).setOnClickListener(this);
        findViewById(R.id.img_close).setOnClickListener(this);

        dip = wB.a(context, 1.0f);
        defaultIconWidth = (int) (defaultIconWidth * dip);
        defaultIconHeight = (int) (defaultIconHeight * dip);
        displayWidth = getResources().getDisplayMetrics().widthPixels;
        displayHeight = getResources().getDisplayMetrics().heightPixels;
        float displayDensity = getResources().getDisplayMetrics().density;
        if (displayDensity <= 0f) displayDensity = 1f;
        previewWidthDp = Math.max(240, Math.round(displayWidth / displayDensity));
        previewHeightDp = Math.max(400, Math.round(displayHeight / displayDensity));

        aa = new FrameLayout(context);
        aa.setLayoutParams(new FrameLayout.LayoutParams(displayWidth, displayHeight));
        previewSurface.addView(aa);

        bgStatus = new LinearLayout(context);
        bgStatus.setBackgroundColor(0xff0084c2);
        bgStatus.setOrientation(LinearLayout.HORIZONTAL);
        bgStatus.setGravity(Gravity.CENTER_VERTICAL);
        bgStatus.setLayoutParams(new FrameLayout.LayoutParams(displayWidth, (int) (dip * 25f)));

        fileName = new TextView(context);
        fileName.setTextColor(Color.WHITE);
        fileName.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        fileName.setPadding((int) (dip * 8f), 0, 0, 0);
        fileName.setGravity(Gravity.CENTER_VERTICAL);
        bgStatus.addView(fileName);

        imgPhoneTopBg = new ImageView(context);
        imgPhoneTopBg.setImageResource(R.drawable.phone_bg_top);
        imgPhoneTopBg.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        imgPhoneTopBg.setScaleType(ImageView.ScaleType.FIT_END);
        bgStatus.addView(imgPhoneTopBg);
        aa.addView(bgStatus);

        toolbar = new LinearLayout(context);
        toolbar.setBackgroundColor(0xff008dcd);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setLayoutParams(new FrameLayout.LayoutParams(displayWidth, (int) (dip * 48f)));

        TextView tvToolbar = new TextView(context);
        tvToolbar.setTextColor(Color.WHITE);
        tvToolbar.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        tvToolbar.setPadding((int) (dip * 16f), 0, 0, 0);
        tvToolbar.setGravity(Gravity.CENTER_VERTICAL);
        tvToolbar.setTextSize(15f);
        tvToolbar.setText("Toolbar");
        tvToolbar.setTypeface(null, Typeface.BOLD);
        toolbar.addView(tvToolbar);
        aa.addView(toolbar);

        viewPane = new ViewPane(getContext());
        viewPane.setLayoutParams(new FrameLayout.LayoutParams(displayWidth, displayHeight));
        viewPane.setOnTouchListener(this);
        aa.addView(viewPane);

        vibrator = (Vibrator) context.getSystemService(Context.VIBRATOR_SERVICE);
        useVibrate = new DB(context, "P12").a("P12I0", true);
        minDist = ViewConfiguration.get(context).getScaledTouchSlop();

        paletteWidget.cardView.setOnClickListener(view -> widgetsCreatorManager.showWidgetsCreatorDialog(-1));

        colorSurfaceContainerHighest = ThemeUtils.getColor(deleteView, R.attr.colorSurfaceContainerHighest);
        colorCoolGreenContainer = ThemeUtils.getColor(deleteView, R.attr.colorCoolGreenContainer);
        colorCoolGreen = ThemeUtils.getColor(deleteView, R.attr.colorCoolGreen);
        colorErrorContainer = ThemeUtils.getColor(deleteView, R.attr.colorErrorContainer);
        colorError = ThemeUtils.getColor(deleteView, R.attr.colorOnErrorContainer);

        initialDeleteViewUi();
    }

    public void b(ArrayList<ViewBean> arrayList, boolean z) {
        if (z) {
            cC.c(a).b(projectFileBean.getXmlName(), arrayList);
            if (historyChangeListener != null) {
                historyChangeListener.a();
            }
        }
        int size = arrayList.size();
        while (true) {
            size--;
            if (size < 0) {
                return;
            }
            d(arrayList.get(size));
        }
    }

    private void clearCollectionWidget() {
        paletteFavorite.removeAllWidgets();
    }

    public void removeWidgetsAndLayouts() {
        paletteWidget.removeWidgetLayouts();
        paletteWidget.removeWidgets();
    }

    public ItemView e(ViewBean viewBean) {
        ItemView g = viewPane.g(viewBean);
        widgetSelectedListener.a();
        widgetSelectedListener.a(viewBean.id);
        return g;
    }

    public void d(ViewBean viewBean) {
        viewPane.removeView(viewBean);
    }

    private void e() {
        if (currentTouchedView == null) return;
        if (isViewAnIconBase(currentTouchedView)) {
            boolean isAppCompatEnabled = jC.c(a).c().isEnabled();
            if (currentTouchedView instanceof uy collectionWidget) {
                var collectionData = collectionWidget.getData();
                boolean isAdViewUsed = false;
                for (ViewBean view : collectionData) {
                    if (view.type == ViewBean.VIEW_TYPE_WIDGET_ADVIEW) {
                        isAdViewUsed = true;
                        break;
                    }
                }
                if (isAdViewUsed && !draggingListener.isAdmobEnabled()) {
                    bB.b(getContext(), getString(R.string.design_library_guide_setup_first), bB.TOAST_NORMAL).show();
                    return;
                }

                boolean isMapViewUsed = false;
                for (ViewBean view : collectionData) {
                    if (view.type == ViewBean.VIEW_TYPE_WIDGET_MAPVIEW) {
                        isMapViewUsed = true;
                        break;
                    }
                }
                if (isMapViewUsed && !draggingListener.isGoogleMapEnabled()) {
                    bB.b(getContext(), getString(R.string.design_library_guide_setup_first), bB.TOAST_NORMAL).show();
                    return;
                }
                boolean isAppCompatViewUsed = false;
                for (ViewBean view : collectionData) {
                    switch (view.type) {
                        case ViewBeans.VIEW_TYPE_WIDGET_MATERIALBUTTON,
                             ViewBeans.VIEW_TYPE_WIDGET_RECYCLERVIEW,
                             ViewBeans.VIEW_TYPE_LAYOUT_BOTTOMNAVIGATIONVIEW,
                             ViewBeans.VIEW_TYPE_LAYOUT_TABLAYOUT,
                             ViewBeans.VIEW_TYPE_LAYOUT_VIEWPAGER,
                             ViewBeans.VIEW_TYPE_LAYOUT_COLLAPSINGTOOLBARLAYOUT,
                             ViewBeans.VIEW_TYPE_LAYOUT_TEXTINPUTLAYOUT,
                             ViewBeans.VIEW_TYPE_LAYOUT_SWIPEREFRESHLAYOUT,
                             ViewBeans.VIEW_TYPE_LAYOUT_CARDVIEW -> isAppCompatViewUsed = true;
                    }
                    if (isAppCompatViewUsed) {
                        break;
                    }
                }

                if (isAppCompatViewUsed && !isAppCompatEnabled) {
                    bB.b(getContext(), getString(R.string.design_library_guide_setup_first), bB.TOAST_NORMAL).show();
                    return;
                }
            } else if (currentTouchedView instanceof IconAdView && !draggingListener.isAdmobEnabled()) {
                bB.b(getContext(), getString(R.string.design_library_guide_setup_first), bB.TOAST_NORMAL).show();
                return;
            } else if (currentTouchedView instanceof IconMapView && !draggingListener.isGoogleMapEnabled()) {
                bB.b(getContext(), getString(R.string.design_library_guide_setup_first), bB.TOAST_NORMAL).show();
                return;
            } else if (currentTouchedView instanceof IconBase icon) {
                ViewBean bean = icon.getBean();
                if (bean == null) {
                    LogUtil.e("ViewEditor", "Cannot start drag: palette icon has no ViewBean; name=" + icon.getName());
                    bB.b(getContext(), "This palette component is not registered correctly.", bB.TOAST_NORMAL).show();
                    return;
                }
                if (isMaterial3View(bean) && !isMaterial3EnabledForCurrentProject()) {
                    LogUtil.e("ViewEditor", "Blocked Material 3 drag while Material 3 is disabled: " + icon.getName());
                    bB.b(getContext(), getString(R.string.design_library_guide_setup_first), bB.TOAST_NORMAL).show();
                    return;
                }
                if ((currentTouchedView instanceof AndroidxOrMaterialView
                        || bean.type == ViewBean.VIEW_TYPE_LAYOUT_CONSTRAINT
                        || requiresAppCompat(bean)) && !isAppCompatEnabled) {
                    bB.b(getContext(), getString(R.string.design_library_guide_setup_first), bB.TOAST_NORMAL).show();
                    return;
                }
            }
        }
        paletteWidget.setScrollEnabled(false);
        if (canvasTools.isSheetItem(currentTouchedView)) {
            sheetDragStarted = true;
            canvasTools.onDragStarted(currentTouchedView);
        }
        paletteFavorite.setScrollEnabled(false);
        if (draggingListener != null) draggingListener.b();
        if (useVibrate) vibrator.vibrate(100L);
        isDragged = true;
        dummyView.b(currentTouchedView);
        dummyView.bringToFront();
        i();
        dummyView.a(currentTouchedView, posInitX, posInitY, posInitX, posInitY);
        dummyView.a(posDummy);
        if (isViewAnIconBase(currentTouchedView)) {
            if (currentTouchedView instanceof uy || currentTouchedView instanceof IconCustomWidget) {
                b(true, currentTouchedView instanceof IconCustomWidget);
                viewPane.addRootLayout(null);
            } else {
                b(false, false);
                viewPane.addRootLayout(null);
            }
        } else {
            currentTouchedView.setVisibility(View.GONE);
            if (currentTouchedView instanceof ItemLinearLayout || 
                currentTouchedView instanceof ItemHorizontalScrollView || 
                currentTouchedView instanceof ItemVerticalScrollView || 
                currentTouchedView instanceof ItemCardView || 
                currentTouchedView instanceof ItemRelativeLayout || 
                currentTouchedView instanceof ItemConstraintLayout) {
                b(true, currentTouchedView instanceof IconCustomWidget);
            } else {

                b(true, false);
            }
            viewPane.addRootLayout(((ItemView) currentTouchedView).getBean());
        }
        if (hitTestToPane(posInitX, posInitY)) {
            dummyView.setAllow(true);
            boolean isNotIcon = !isViewAnIconBase(currentTouchedView);
            int width = isNotIcon ? currentTouchedView.getWidth() : currentTouchedView instanceof IconLinearHorizontal ?
                    ViewGroup.LayoutParams.MATCH_PARENT : defaultIconWidth;
            int height = isNotIcon ? currentTouchedView.getHeight() : currentTouchedView instanceof IconLinearVertical ?
                    ViewGroup.LayoutParams.MATCH_PARENT : defaultIconHeight;
            viewPane.updateView((int) posInitX, (int) posInitY, width, height);
            return;
        }
        dummyView.setAllow(false);
        viewPane.resetView(true);
    }

    public ItemView b(ViewBean viewBean, boolean z) {
        if (z) {
            cC.c(a).b(projectFileBean.getXmlName(), viewBean);
            if (historyChangeListener != null) {
                historyChangeListener.a();
            }
        }
        return viewPane.d(viewBean);
    }

    public ItemView createAndAddView(ViewBean viewBean) {
        View itemView = viewPane.createItemView(viewBean);
        viewPane.addViewAndUpdateIndex(itemView);
        String generatedId = wq.b(viewBean.type);
        if (viewBean.id.indexOf(generatedId) == 0 && viewBean.id.length() > generatedId.length()) {
            try {
                int intValue = Integer.parseInt(viewBean.id.substring(generatedId.length()));
                if (countItems[viewBean.type] < intValue) {
                    countItems[viewBean.type] = intValue;
                }
            } catch (NumberFormatException ignored) {
            }
        }
        itemView.setOnTouchListener(this);
        return (ItemView) itemView;
    }

    private boolean isInsideItemScrollView(View view) {
        for (ViewParent parent = view.getParent(); parent != null && parent != this; parent = parent.getParent()) {
            if (parent instanceof ItemVerticalScrollView || parent instanceof ItemHorizontalScrollView) {
                return true;
            }
        }
        return false;
    }

    private boolean hitTestToPane(float x, float y) {
        int[] locationOnScreen = new int[2];
        viewPane.getLocationOnScreen(locationOnScreen);
        if (!(x > locationOnScreen[0])) return false;
        if (!(x < locationOnScreen[0] + viewPane.getWidth() * viewPane.getScaleX())) return false;
        if (!(y > locationOnScreen[1])) return false;
        return y < locationOnScreen[1] + viewPane.getHeight() * viewPane.getScaleY();
    }

    private void deleteWidgetFromCollection(String str) {
        MaterialAlertDialogBuilder dialog = new MaterialAlertDialogBuilder(getContext());
        dialog.setTitle(getString(R.string.view_widget_favorites_delete_title));
        dialog.setIcon(R.drawable.ic_mtrl_delete);
        dialog.setMessage(getString(R.string.view_widget_favorites_delete_message));
        dialog.setPositiveButton(getString(R.string.common_word_delete), (v, which) -> {
            Rp.h().a(str, true);
            setFavoriteData(Rp.h().f());
            v.dismiss();
        });
        dialog.setNegativeButton(getString(R.string.common_word_cancel), null);
        dialog.show();
    }

    private String getString(@StringRes int res) {
        return getContext().getString(res);
    }

    private void cancelAnimation() {
    if (animatorTranslateY != null && animatorTranslateY.isRunning()) animatorTranslateY.cancel();
    if (animatorTranslateX != null && animatorTranslateX.isRunning()) animatorTranslateX.cancel();
    }

    private void setPreviewColors(String str) {
        bgStatus.setBackgroundColor(ProjectFile.getColor(str, ProjectFile.COLOR_PRIMARY_DARK));
        imgPhoneTopBg.setBackgroundColor(ProjectFile.getColor(str, ProjectFile.COLOR_PRIMARY_DARK));
        toolbar.setBackgroundColor(ProjectFile.getColor(str, ProjectFile.COLOR_PRIMARY));
    }

    private void b(boolean z, boolean isCustomWidget) {
    if (isCustomWidget) {
        deleteIcon.setImageDrawable(AppCompatResources.getDrawable(getContext(), R.drawable.ic_mtrl_edit));
        deleteText.setText("Drag here to see the Actions");
    } else if (z) {
        deleteIcon.setImageDrawable(AppCompatResources.getDrawable(getContext(), R.drawable.ic_mtrl_delete));
        deleteText.setText("Drag here to delete");
        setDeleteViewIconAndTextUi(false);
    }

    if (C == z && deleteView.getVisibility() == View.VISIBLE) return; // already showing, skip
    C = z;

    if (z || isCustomWidget) {
        // Show delete bar
        deleteView.setVisibility(View.VISIBLE);
        deleteView.bringToFront();
        animateUpDown();
        isAnimating = true;
        animatorTranslateY.start();
    } else {
        // Hide delete bar
        if (deleteView.getVisibility() == View.VISIBLE) {
            animatorTranslateX.start();
        }
    }
}

    public void initialize(String str, ProjectFileBean projectFileBean) {
        a = str;
        setPreviewColors(str);
        if (viewPane != null) {
            viewPane.initialize(str, false);
        }
        this.projectFileBean = projectFileBean;
        b = projectFileBean.getXmlName();
        if (projectFileBean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_DRAWER) {
            fileName.setText(projectFileBean.fileName.substring(1));
        } else {
            fileName.setText(projectFileBean.getXmlName());
        }
        removeFab();
        if (projectFileBean.fileType == ProjectFileBean.PROJECT_FILE_TYPE_ACTIVITY) {
            S = projectFileBean.hasActivityOption(ProjectFileBean.OPTION_ACTIVITY_TOOLBAR);
            T = projectFileBean.hasActivityOption(ProjectFileBean.OPTION_ACTIVITY_FULLSCREEN);
            if (projectFileBean.hasActivityOption(ProjectFileBean.OPTION_ACTIVITY_FAB)) {
                addFab(jC.a(str).h(projectFileBean.getXmlName()));
            }
        } else {
            S = false;
            T = false;
        }
        isLayoutChanged = true;
    }

    public void updateSelection(String tag) {
        ItemView syVar;
        ItemView itemView = viewPane.findItemViewByTag(tag);
        if (itemView == null || (syVar = selectedItem) == itemView) {
            return;
        }
        if (syVar != null) {
            syVar.setSelection(false);
        }
        itemView.setSelection(true);
        selectedItem = itemView;
    }

    private void a() {
        toolbar.setVisibility(S ? View.VISIBLE : View.GONE);
        bgStatus.setVisibility(T ? View.GONE : View.VISIBLE);
        viewPane.setVisibility(View.VISIBLE);

        float density = getResources().getDisplayMetrics().density;
        if (density <= 0f) density = 1f;
        int surfaceWidth = previewSurface == null ? 0 : previewSurface.getWidth();
        int surfaceHeight = previewSurface == null ? 0 : previewSurface.getHeight();
        if (surfaceWidth <= 0) surfaceWidth = Math.max(1, getWidth() - (previewFullscreen ? 0 : (int) (120f * density)));
        if (surfaceHeight <= 0) surfaceHeight = Math.max(1, getHeight());
        if (surfaceWidth <= 0) surfaceWidth = getResources().getDisplayMetrics().widthPixels;
        if (surfaceHeight <= 0) surfaceHeight = getResources().getDisplayMetrics().heightPixels;

        int deviceWidth = Math.max((int) (200f * density), (int) (previewWidthDp * density));
        int deviceHeight = Math.max((int) (300f * density), (int) (previewHeightDp * density));
        int statusBarHeight = Math.max(0, GB.f(getContext()));
        int toolBarHeight = Math.max(0, GB.a(getContext()));
        int topBars = (bgStatus.getVisibility() == View.VISIBLE ? statusBarHeight : 0)
                + (toolbar.getVisibility() == View.VISIBLE ? toolBarHeight : 0);
        if (deviceHeight - topBars < (int) (160f * density)) {
            deviceHeight = topBars + (int) (160f * density);
        }

        int style = Math.max(0, Math.min(DeviceFrameDrawable.ISLAND, canvasTools.getFrameStyle()));
        int sideBezel = phoneFrameEnabled ? DeviceFrameDrawable.side(style, density) : 0;
        int topBezel = phoneFrameEnabled ? DeviceFrameDrawable.top(style, density) : 0;
        int bottomBezel = phoneFrameEnabled ? DeviceFrameDrawable.bottom(style, density) : 0;
        int outerWidth = deviceWidth + sideBezel * 2;
        int outerHeight = deviceHeight + topBezel + bottomBezel;
        int reservedBottomSpace = screenType == 0 && da ? (int) (56f * density) : 0;
        int usableSurfaceHeight = Math.max(1, surfaceHeight - reservedBottomSpace);
        int availableWidth = Math.max(1, surfaceWidth - (int) (24f * density));
        int availableHeight = Math.max(1, usableSurfaceHeight - (int) (24f * density));
        float scale = Math.min(availableWidth / (float) outerWidth, availableHeight / (float) outerHeight);
        scale = Math.max(0.05f, Math.min(2f, scale * previewZoom));

        int frameLeft = Math.round((surfaceWidth - outerWidth * scale) / 2f);
        int frameTop = Math.round((usableSurfaceHeight - outerHeight * scale) / 2f);
        aa.setLayoutParams(new FrameLayout.LayoutParams(outerWidth, outerHeight));
        GradientDrawable frame = new GradientDrawable();
        frame.setColor(phoneFrameEnabled ? 0xff111318 : ThemeUtils.getColor(getContext(), R.attr.colorSurface));
        frame.setCornerRadius(phoneFrameEnabled ? DeviceFrameDrawable.radius(style, density) : 24f * density);
        aa.setBackground(frame);
        aa.setForeground(phoneFrameEnabled ? new DeviceFrameDrawable(style, density) : null);
        aa.setClipChildren(true);
        aa.setClipToPadding(true);
        aa.setClipToOutline(true);
        float previousScale = aa.getScaleX();
        float previousX = aa.getX();
        float previousY = aa.getY();
        aa.setPivotX(0f);
        aa.setPivotY(0f);
        aa.setScaleX(scale);
        aa.setScaleY(scale);
        frameBaseX = frameLeft;
        frameBaseY = frameTop;
        frameWidth = outerWidth * scale;
        frameHeight = outerHeight * scale;
        aa.setX(frameLeft + panX);
        aa.setY(frameTop + panY);

        int contentLeft = sideBezel;
        int contentTop = topBezel;
        if (bgStatus.getVisibility() == View.VISIBLE) {
            bgStatus.setLayoutParams(new FrameLayout.LayoutParams(deviceWidth, statusBarHeight));
            bgStatus.setPivotX(0f);
            bgStatus.setPivotY(0f);
            bgStatus.setScaleX(1f);
            bgStatus.setScaleY(1f);
            bgStatus.setX(contentLeft);
            bgStatus.setY(contentTop);
        }

        int toolbarTop = contentTop + (bgStatus.getVisibility() == View.VISIBLE ? statusBarHeight : 0);
        if (toolbar.getVisibility() == View.VISIBLE) {
            toolbar.setLayoutParams(new FrameLayout.LayoutParams(deviceWidth, toolBarHeight));
            toolbar.setPivotX(0f);
            toolbar.setPivotY(0f);
            toolbar.setScaleX(1f);
            toolbar.setScaleY(1f);
            toolbar.setX(contentLeft);
            toolbar.setY(toolbarTop);
        }

        int paneTop = toolbarTop + (toolbar.getVisibility() == View.VISIBLE ? toolBarHeight : 0);
        int paneHeight = Math.max(1, deviceHeight - topBars);
        viewPane.setLayoutParams(new FrameLayout.LayoutParams(deviceWidth, paneHeight));
        viewPane.setPivotX(0f);
        viewPane.setPivotY(0f);
        viewPane.setScaleX(1f);
        viewPane.setScaleY(1f);
        viewPane.setX(contentLeft);
        viewPane.setY(paneTop);
        isLayoutChanged = false;
        if (animateCanvas) {
            animateCanvas = false;
            float targetScale = aa.getScaleX();
            float targetX = aa.getX();
            float targetY = aa.getY();
            aa.animate().cancel();
            aa.setScaleX(previousScale);
            aa.setScaleY(previousScale);
            aa.setX(previousX);
            aa.setY(previousY);
            aa.animate().scaleX(targetScale).scaleY(targetScale).x(targetX).y(targetY)
                    .setDuration(220).setInterpolator(new DecelerateInterpolator()).start();
        }
    }

    private void adopt(View widget, View pinnedCopy, boolean layout) {
        canvasTools.getCatalog().adopt(widget, pinnedCopy, layout);
        makeDraggable(widget);
        makeDraggable(pinnedCopy);
    }

    public boolean dismissAddWidget() {
        return canvasTools.dismissSheet();
    }

    private void setupAddWidgetButton() {
        addWidgetButton = findViewById(R.id.fab_add_widget);
        addWidgetButton.setOnClickListener(v -> showAddWidget());
        paletteWidget.setOnScrollDirectionListener(down -> setAddWidgetTextVisible(!down));
    }

    private void setAddWidgetTextVisible(boolean visible) {
        if (visible == (addWidgetButton.getText().length() > 0)) return;
        TransitionManager.beginDelayedTransition(this, new ChangeBounds().setDuration(160));
        addWidgetButton.setText(visible ? "Add widget" : "");
        addWidgetButton.setIconPadding(visible ? SketchwareUtil.dpToPx(4) : 0);
    }

    private void makeDraggable(View widget) {
        widget.setClickable(true);
        widget.setOnTouchListener(this);
    }

    public void addWidgetLayout(PaletteWidget.a aVar, String str) {
        makeDraggable(paletteWidget.a(aVar, str));
        adopt(paletteWidget.mirror.a(aVar, str),
                paletteWidget.mirror.a(aVar, str), true);
    }

    public void extraWidgetLayout(String str, String str2) {
        extraWidgetLayout(str, str2, "");
    }

    public void extraWidgetLayout(String str, String str2, String initialCustomView) {
        makeDraggable(paletteWidget.extraWidgetLayout(str, str2, initialCustomView));
        adopt(paletteWidget.mirror.extraWidgetLayout(str, str2, initialCustomView),
                paletteWidget.mirror.extraWidgetLayout(str, str2, initialCustomView), true);
    }

    public void addWidget(PaletteWidget.b bVar, String str, String str2, String str3) {
        makeDraggable(paletteWidget.a(bVar, str, str2, str3));
        adopt(paletteWidget.mirror.a(bVar, str, str2, str3),
                paletteWidget.mirror.a(bVar, str, str2, str3), false);
    }

    public void extraWidget(String str, String str2, String str3) {
        makeDraggable(paletteWidget.extraWidget(str, str2, str3));
        adopt(paletteWidget.mirror.extraWidget(str, str2, str3),
                paletteWidget.mirror.extraWidget(str, str2, str3), false);
    }

    private boolean isMaterial3EnabledForCurrentProject() {
        return a != null && new Material3LibraryManager(a).isMaterial3Enabled();
    }

    private boolean isMaterial3View(ViewBean bean) {
        if (bean == null) return false;
        String name = bean.convert == null ? "" : bean.convert;
        String simpleName = name.substring(name.lastIndexOf('.') + 1);
        return simpleName.startsWith("Material") || simpleName.equals("TextInputEditText")
                || simpleName.equals("TextInputLayout") || simpleName.equals("CircularProgressIndicator")
                || simpleName.equals("LinearProgressIndicator") || simpleName.equals("LoadingIndicator")
                || simpleName.equals("Chip") || simpleName.equals("ChipGroup")
                || simpleName.equals("Slider") || simpleName.equals("ExtendedFloatingActionButton")
                || simpleName.equals("ShapeableImageView") || simpleName.equals("MaterialButtonToggleGroup");
    }

    private boolean requiresAppCompat(ViewBean bean) {
        if (bean == null) return false;
        return bean.type == ViewBeans.VIEW_TYPE_WIDGET_MATERIALBUTTON
                || bean.type == ViewBeans.VIEW_TYPE_WIDGET_RECYCLERVIEW
                || bean.type == ViewBeans.VIEW_TYPE_LAYOUT_BOTTOMNAVIGATIONVIEW
                || bean.type == ViewBeans.VIEW_TYPE_LAYOUT_TABLAYOUT
                || bean.type == ViewBeans.VIEW_TYPE_LAYOUT_VIEWPAGER
                || bean.type == ViewBeans.VIEW_TYPE_LAYOUT_COLLAPSINGTOOLBARLAYOUT
                || bean.type == ViewBeans.VIEW_TYPE_LAYOUT_TEXTINPUTLAYOUT
                || bean.type == ViewBeans.VIEW_TYPE_LAYOUT_SWIPEREFRESHLAYOUT
                || bean.type == ViewBeans.VIEW_TYPE_LAYOUT_CARDVIEW;
    }

    private boolean isViewAnIconBase(View view) {
        return view instanceof IconBase;
    }

    private void addFavoriteViews(String str, ArrayList<ViewBean> arrayList) {
        View a2 = paletteFavorite.a(str, arrayList);
        a2.setClickable(true);
        a2.setOnTouchListener(this);
    }

    private String generateWidgetId(ViewBean bean) {
        int type = bean.type;
        String b2 = !bean.isCustomWidget ? wq.b(type) : widgetsCreatorManager.generateCustomWidgetId(bean.convert);
        StringBuilder sb = new StringBuilder();
        sb.append(b2);
        int i2 = countItems[type] + 1;
        countItems[type] = i2;
        sb.append(i2);
        String sb2 = sb.toString();
        ArrayList<ViewBean> d = jC.a(a).d(b);
        while (true) {
            boolean isIdUsed = false;
            for (ViewBean view : d) {
                if (sb2.equals(view.id)) {
                    isIdUsed = true;
                    break;
                }
            }
            if (!isIdUsed) {
                return sb2;
            }
            StringBuilder sb3 = new StringBuilder();
            sb3.append(b2);
            int i3 = countItems[type] + 1;
            countItems[type] = i3;
            sb3.append(i3);
            sb2 = sb3.toString();
        }
    }

    public ItemView a(ArrayList<ViewBean> arrayList, boolean z) {
        if (z) {
            cC.c(a).a(projectFileBean.getXmlName(), arrayList);
            if (historyChangeListener != null) {
                historyChangeListener.a();
            }
        }
        ItemView syVar = null;
        for (ViewBean view : arrayList) {
            if (arrayList.indexOf(view) == 0) {
                syVar = createAndAddView(view);
            } else {
                createAndAddView(view);
            }
        }
        return syVar;
    }

    public ItemView a(ViewBean viewBean, boolean isInHistory) {
        if (isInHistory) {
            cC.c(a).a(projectFileBean.getXmlName(), viewBean);
            if (historyChangeListener != null) {
                historyChangeListener.a();
            }
        }
        return createAndAddView(viewBean);
    }

    public void a(ArrayList<ViewBean> arrayList) {
        if (arrayList == null || arrayList.isEmpty()) {
            return;
        }
        for (ViewBean view : arrayList) {
            createAndAddView(view);
        }
    }

    public void addFab(ViewBean viewBean) {
        if (viewPane != null) {
            View fab = viewPane.addFab(viewBean);
            if (fab != null) {
                fab.setOnTouchListener(this);
            }
        }
    }

    public void a(ItemView syVar, boolean z) {
        if (selectedItem != null) {
            selectedItem.setSelection(false);
        }
        selectedItem = syVar;
        if (selectedItem != null) {
            selectedItem.setSelection(true);
            if (widgetSelectedListener != null) {
                widgetSelectedListener.a(z, selectedItem.getBean().id);
            }
        } else {
            if (widgetSelectedListener != null) {
                widgetSelectedListener.a(false, "");
            }
        }
    }

    private boolean hitTestIconDelete(float x, float y) {
        int[] locationOnScreen = new int[2];
        deleteView.getLocationOnScreen(locationOnScreen);
        if (!(x > locationOnScreen[0])) return false;
        if (!(x < locationOnScreen[0] + deleteView.getWidth())) return false;
        if (!(y > locationOnScreen[1])) return false;
        return y < locationOnScreen[1] + deleteView.getHeight();
    }

    private void updateDeleteIcon(boolean z, boolean isCustomWidget) {
        if (D == z) return;
        D = z;
        if (D) {
            setSelectedDeleteViewUi(isCustomWidget);
            shakeView(deleteView);
        } else {
            initialDeleteViewUi();
            setDeleteViewIconAndTextUi(isCustomWidget);
        }
        if (isCustomWidget) {
            deleteIcon.setImageDrawable(AppCompatResources.getDrawable(getContext(), R.drawable.ic_mtrl_edit));
            deleteText.setText(D ? "Release to see the actions" : "Drag here to see the Actions");
        } else {
            deleteIcon.setImageDrawable(AppCompatResources.getDrawable(getContext(), R.drawable.ic_mtrl_delete));
            deleteText.setText(D ? "Release to delete" : "Drag here to delete");
        }
    }

    private void initialDeleteViewUi() {
        deleteView.setCardBackgroundColor(colorSurfaceContainerHighest);
    }

    private void setSelectedDeleteViewUi(boolean isCustomWidget) {
        deleteView.setCardBackgroundColor(isCustomWidget ? colorCoolGreenContainer : colorErrorContainer);
        setDeleteViewIconAndTextUi(isCustomWidget);
    }

    private void setDeleteViewIconAndTextUi(boolean isCustomWidget) {
        if (isCustomWidget) {
            deleteText.setTextColor(colorCoolGreen);
            deleteIcon.setColorFilter(colorCoolGreen);
        } else {
            deleteText.setTextColor(colorError);
            deleteIcon.setColorFilter(colorError);
        }
    }

    public void createCustomWidget(HashMap<String, Object> map) {
        Object position = map.get("position");
        int tagValue = 0;
        if (position instanceof Integer) {
            tagValue = (Integer) position;
        } else if (position instanceof Double) {
            tagValue = ((Double) position).intValue();
        }
        View widget = paletteWidget.customWidget(map);
        widget.setTag(tagValue);
        makeDraggable(widget);
        View tile = paletteWidget.mirror.customWidget(map);
        tile.setTag(tagValue);
        View pinnedCopy = paletteWidget.mirror.customWidget(map);
        pinnedCopy.setTag(tagValue);
        adopt(tile, pinnedCopy, false);
    }

    enum PaletteGroup {
        BASIC,
        FAVORITE
    }

    static class PaletteGroupItem extends LinearLayout implements View.OnClickListener {
        private final ImageView imgGroup;

        public PaletteGroupItem(Context context) {
            super(context);

            wB.a(context, this, R.layout.palette_group_item);
            imgGroup = findViewById(R.id.img_group);
        }

        @Override
        public void onClick(View view) {
        }

        public void setPaletteGroup(PaletteGroup group) {
            imgGroup.setImageResource(group == PaletteGroup.BASIC ?
                    R.drawable.selector_palette_tab_ic_sketchware :
                    R.drawable.selector_palette_tab_ic_bookmark);
            setOnClickListener(this);
        }
    }
}
