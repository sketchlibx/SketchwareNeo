package com.besome.sketch.editor.view;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.NinePatch;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.NinePatchDrawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.util.Log;
import android.view.ContextThemeWrapper;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.CalendarView;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.constraintlayout.widget.ConstraintLayout;

import com.besome.sketch.beans.ImageBean;
import com.besome.sketch.beans.LayoutBean;
import com.besome.sketch.beans.ProjectFileBean;
import com.besome.sketch.beans.ProjectResourceBean;
import com.besome.sketch.beans.ViewBean;
import com.besome.sketch.design.DesignActivity;
import com.besome.sketch.editor.manage.library.material3.Material3LibraryManager;
import com.besome.sketch.editor.view.item.ItemAdView;
import com.besome.sketch.editor.view.item.ItemBottomNavigationView;
import com.besome.sketch.editor.view.item.ItemButton;
import com.besome.sketch.editor.view.item.ItemCalendarView;
import com.besome.sketch.editor.view.item.ItemCardView;
import com.besome.sketch.editor.view.item.ItemCheckBox;
import com.besome.sketch.editor.view.item.ItemConstraintLayout;
import com.besome.sketch.editor.view.item.ItemEditText;
import com.besome.sketch.editor.view.item.ItemFloatingActionButton;
import com.besome.sketch.editor.view.item.ItemHorizontalScrollView;
import com.besome.sketch.editor.view.item.ItemImageView;
import com.besome.sketch.editor.view.item.ItemChip;
import com.besome.sketch.editor.view.item.ItemLinearLayout;
import com.besome.sketch.editor.view.item.ItemListView;
import com.besome.sketch.editor.view.item.ItemMapView;
import com.besome.sketch.editor.view.item.ItemProgressBar;
import com.besome.sketch.editor.view.item.ItemRecyclerView;
import com.besome.sketch.editor.view.item.ItemRelativeLayout;
import com.besome.sketch.editor.view.item.ItemSearchView;
import com.besome.sketch.editor.view.item.ItemSeekBar;
import com.besome.sketch.editor.view.item.ItemMaterialSlider;
import com.google.android.material.slider.Slider;
import com.besome.sketch.editor.view.item.ItemSignInButton;
import com.besome.sketch.editor.view.item.ItemSpinner;
import com.besome.sketch.editor.view.item.ItemSwitch;
import com.besome.sketch.editor.view.item.ItemTabLayout;
import com.besome.sketch.editor.view.item.ItemTextView;
import com.besome.sketch.editor.view.item.ItemVerticalScrollView;
import com.besome.sketch.editor.view.item.ItemWebView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.crashlytics.FirebaseCrashlytics;

import java.io.File;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import a.a.a.Gx;
import a.a.a.kC;
import a.a.a.jC;
import a.a.a.lC;
import a.a.a.wB;
import a.a.a.wq;
import a.a.a.yB;
import a.a.a.zB;
import dev.aldi.sayuti.editor.view.item.ItemBadgeView;
import dev.aldi.sayuti.editor.view.item.ItemCircleImageView;
import dev.aldi.sayuti.editor.view.item.ItemCodeView;
import dev.aldi.sayuti.editor.view.item.ItemLottieAnimation;
import dev.aldi.sayuti.editor.view.item.ItemMaterialButton;
import dev.aldi.sayuti.editor.view.item.ItemExtendedFloatingActionButton;
import dev.aldi.sayuti.editor.view.item.ItemOTPView;
import dev.aldi.sayuti.editor.view.item.ItemPatternLockView;
import dev.aldi.sayuti.editor.view.item.ItemViewPager;
import dev.aldi.sayuti.editor.view.item.ItemWaveSideBar;
import dev.aldi.sayuti.editor.view.item.ItemYoutubePlayer;
import mod.agus.jcoderz.beans.ViewBeans;
import mod.agus.jcoderz.editor.view.item.ItemAnalogClock;
import mod.agus.jcoderz.editor.view.item.ItemAutoCompleteTextView;
import mod.agus.jcoderz.editor.view.item.ItemDatePicker;
import mod.agus.jcoderz.editor.view.item.ItemDigitalClock;
import mod.agus.jcoderz.editor.view.item.ItemGridView;
import mod.agus.jcoderz.editor.view.item.ItemMultiAutoCompleteTextView;
import mod.agus.jcoderz.editor.view.item.ItemRadioButton;
import mod.agus.jcoderz.editor.view.item.ItemRatingBar;
import mod.agus.jcoderz.editor.view.item.ItemTimePicker;
import mod.agus.jcoderz.editor.view.item.ItemVideoView;
import mod.bobur.VectorDrawableLoader;
import mod.hey.studios.util.ProjectFile;
import pro.sketchware.R;
import pro.sketchware.activities.resourceseditor.components.utils.ColorsEditorManager;
import pro.sketchware.activities.resourceseditor.components.utils.StringsEditorManager;
import pro.sketchware.managers.inject.InjectRootLayoutManager;
import pro.sketchware.utility.FilePathUtil;
import pro.sketchware.utility.FileUtil;
import pro.sketchware.utility.InjectAttributeHandler;
import pro.sketchware.utility.InvokeUtil;
import pro.sketchware.utility.PropertiesUtil;
import pro.sketchware.utility.ResourceUtil;
import pro.sketchware.utility.SvgUtils;
import pro.sketchware.utility.ThemeUtils;

public class ViewPane extends RelativeLayout {
    private final String stringsStart = "@string/";
    private final FirebaseCrashlytics crashlytics = FirebaseCrashlytics.getInstance();
    private Context context;
    private ViewGroup rootLayout;
    private int b = 99;
    private ArrayList<ViewInfo> viewInfos = new ArrayList<>();
    private ViewInfo viewInfo;
    private TextView highlightedTextView;
    private kC resourcesManager;
    private String sc_id;
    private SvgUtils svgUtils;
    private ColorsEditorManager colorsEditorManager;
    private int defaultTextColor = 0;
    private int defaultHintColor = 0;
    private Material3LibraryManager material3LibraryManager;

    public ViewPane(Context context) {
        super(context);
    }

    public ViewPane(Context context, AttributeSet attributeSet) {
        super(context, attributeSet);
    }

    public void clearViews() {
        resetView(true);
        viewInfos = new ArrayList<>();
        if (rootLayout != null) {
            ((ScrollContainer) rootLayout).setChildScrollEnabled(true);
        }
    }

    public void setResourceManager(kC resourcesManager) {
        this.resourcesManager = resourcesManager;
    }

    private void initTextView() {
        highlightedTextView = new TextView(getContext());
        highlightedTextView.setBackgroundResource(R.drawable.highlight);
        highlightedTextView.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        highlightedTextView.setVisibility(GONE);

        highlightedTextView.setFocusable(false);
        highlightedTextView.setFocusableInTouchMode(false);
    }

    public void clearViewPane() {
        if (rootLayout != null) {
            rootLayout.removeAllViews();
        }
    }

    public void removeFabView() {
        if (rootLayout == null) return;
        View findViewWithTag = findViewWithTag("_fab");
        if (findViewWithTag == null) {
            return;
        }
        removeView(findViewWithTag);
    }

    public void removeView(ViewBean viewBean) {
        if (rootLayout == null || viewBean == null) return;

        ViewGroup viewGroup = rootLayout.findViewWithTag(viewBean.parent);
        if (viewGroup == null) return;

        View childView = rootLayout.findViewWithTag(viewBean.id);
        if (childView != null) {
            viewGroup.removeView(childView);
        }

        if (viewGroup instanceof ScrollContainer) {
            ((ScrollContainer) viewGroup).reindexChildren();
        }
    }

    public ItemView g(ViewBean viewBean) {
        if (rootLayout == null || viewBean == null) return null;
        View findViewWithTag;
        String preId = viewBean.preId;
        if (preId != null && !preId.isEmpty() && !preId.equals(viewBean.id)) {
            View preView = rootLayout.findViewWithTag(preId);
            if (preView != null) preView.setTag(viewBean.id);
            viewBean.preId = "";
        }
        if (viewBean.id.charAt(0) == '_') {
            findViewWithTag = findViewWithTag(viewBean.id);
        } else {
            findViewWithTag = rootLayout.findViewWithTag(viewBean.id);
        }
        if (findViewWithTag != null) {
            updateItemView(findViewWithTag, viewBean);
            return (ItemView) findViewWithTag;
        }
        return null;
    }

    public ItemView d(ViewBean viewBean) {
        if (rootLayout == null || viewBean == null) return null;
        View findViewWithTag = rootLayout.findViewWithTag(viewBean.id);

        if (findViewWithTag == null) {
            if (viewBean.id.charAt(0) == '_') {
                findViewWithTag = findViewWithTag(viewBean.id);
            }
        }
        if (findViewWithTag == null) return null;

        String str = viewBean.preParent;
        if (str != null && !str.isEmpty() && !viewBean.parent.equals(viewBean.preParent)) {
            ViewGroup viewGroup = rootLayout.findViewWithTag(viewBean.preParent);
            if (viewGroup != null) {
                viewGroup.removeView(findViewWithTag);
                if (viewGroup instanceof ScrollContainer) {
                    ((ScrollContainer) viewGroup).reindexChildren();
                }
            }
            addViewAndUpdateIndex(findViewWithTag);
        } else if (viewBean.index != viewBean.preIndex) {
            ViewGroup viewGroup = rootLayout.findViewWithTag(viewBean.parent);
            if (viewGroup != null) {
                viewGroup.removeView(findViewWithTag);
            }
            addViewAndUpdateIndex(findViewWithTag);
        }
        viewBean.preId = "";
        viewBean.preIndex = -1;
        viewBean.preParent = "";
        viewBean.preParentType = -1;
        findViewWithTag.setVisibility(VISIBLE);
        return (ItemView) findViewWithTag;
    }

    public void initialize(String sc_id, boolean isPreviewMode) {
        this.sc_id = sc_id;
        material3LibraryManager = new Material3LibraryManager(getContext(), sc_id);
        colorsEditorManager = new ColorsEditorManager();
        int viewEditorThemeOverlay = material3LibraryManager.getViewEditorThemeOverlay();
        context = new ContextThemeWrapper(getContext(), viewEditorThemeOverlay);
        svgUtils = new SvgUtils(context);
        svgUtils.initImageLoader();
        if (viewEditorThemeOverlay == R.style.ThemeOverlay_SketchwarePro_ViewEditor) {
            setBackgroundColor(Color.WHITE);
        } else if (isPreviewMode) {
            setBackgroundColor(ThemeUtils.getColor(context, R.attr.colorSurface));
        } else {
            setBackground(AppCompatResources.getDrawable(context, R.drawable.bg_view_pane));
        }
        initTextView();
    }

    public void addRootLayout(ViewBean viewBean) {
        viewInfo = null;
        if (rootLayout != null) {
            if (rootLayout instanceof ItemLinearLayout linearLayout) {
                a(viewBean, linearLayout);
            } else {
                addDroppableForViewGroup(viewBean, rootLayout);
            }
            ((ScrollContainer) rootLayout).setChildScrollEnabled(false);
        }
    }

    private int calculateViewDepth(View view) {
        View currentView = view;
        int depth = 0;
        while (currentView != null && currentView != rootLayout) {
            depth++;
            currentView = (View) currentView.getParent();
        }
        return depth * 2;
    }

    public View createItemView(ViewBean viewBean) {
        View item = switch (viewBean.type) {
            case ViewBean.VIEW_TYPE_LAYOUT_LINEAR,
                 ViewBeans.VIEW_TYPE_LAYOUT_COLLAPSINGTOOLBARLAYOUT,
                 ViewBeans.VIEW_TYPE_LAYOUT_TEXTINPUTLAYOUT,
                 ViewBeans.VIEW_TYPE_LAYOUT_SWIPEREFRESHLAYOUT,
                 ViewBeans.VIEW_TYPE_LAYOUT_RADIOGROUP -> new ItemLinearLayout(context);
            case ViewBean.VIEW_TYPE_LAYOUT_RELATIVE -> new ItemRelativeLayout(context);
            case ViewBean.VIEW_TYPE_LAYOUT_CONSTRAINT -> new ItemConstraintLayout(context);
            case ViewBeans.VIEW_TYPE_LAYOUT_CARDVIEW -> new ItemCardView(context);
            case ViewBean.VIEW_TYPE_LAYOUT_HSCROLLVIEW -> new ItemHorizontalScrollView(context);
            case ViewBean.VIEW_TYPE_WIDGET_BUTTON -> new ItemButton(context);
            case ViewBean.VIEW_TYPE_WIDGET_TEXTVIEW -> new ItemTextView(context);
            case ViewBean.VIEW_TYPE_WIDGET_EDITTEXT -> new ItemEditText(context);
            case ViewBean.VIEW_TYPE_WIDGET_IMAGEVIEW -> new ItemImageView(context);
            case ViewBean.VIEW_TYPE_WIDGET_WEBVIEW -> new ItemWebView(context);
            case ViewBean.VIEW_TYPE_WIDGET_PROGRESSBAR -> new ItemProgressBar(context);
            case ViewBean.VIEW_TYPE_WIDGET_LISTVIEW -> new ItemListView(context);
            case ViewBean.VIEW_TYPE_WIDGET_SPINNER -> new ItemSpinner(context);
            case ViewBean.VIEW_TYPE_WIDGET_CHECKBOX -> {
                String className = viewBean.convert == null ? "" : viewBean.convert;
                if (className.equals("Chip") || className.endsWith(".Chip")) {
                    yield new ItemChip(context);
                }
                yield new ItemCheckBox(context);
            }
            case ViewBean.VIEW_TYPE_LAYOUT_VSCROLLVIEW -> new ItemVerticalScrollView(context);
            case ViewBean.VIEW_TYPE_WIDGET_SWITCH -> new ItemSwitch(context);
            case ViewBean.VIEW_TYPE_WIDGET_SEEKBAR -> {
                String className = viewBean.convert == null ? "" : viewBean.convert;
                if (className.endsWith(".Slider") || className.endsWith(".MaterialSlider")
                        || className.equals("Slider") || className.equals("MaterialSlider")) {
                    yield new ItemMaterialSlider(context);
                }
                yield new ItemSeekBar(context);
            }
            case ViewBean.VIEW_TYPE_WIDGET_CALENDARVIEW -> new ItemCalendarView(context);
            case ViewBean.VIEW_TYPE_WIDGET_ADVIEW -> new ItemAdView(context);
            case ViewBean.VIEW_TYPE_WIDGET_MAPVIEW -> new ItemMapView(context);
            case ViewBeans.VIEW_TYPE_WIDGET_RADIOBUTTON -> new ItemRadioButton(context);
            case ViewBeans.VIEW_TYPE_WIDGET_RATINGBAR -> new ItemRatingBar(context);
            case ViewBeans.VIEW_TYPE_WIDGET_VIDEOVIEW -> new ItemVideoView(context);
            case ViewBeans.VIEW_TYPE_WIDGET_SEARCHVIEW -> new ItemSearchView(context);
            case ViewBeans.VIEW_TYPE_WIDGET_AUTOCOMPLETETEXTVIEW ->
                    new ItemAutoCompleteTextView(context);
            case ViewBeans.VIEW_TYPE_WIDGET_MULTIAUTOCOMPLETETEXTVIEW ->
                    new ItemMultiAutoCompleteTextView(context);
            case ViewBeans.VIEW_TYPE_WIDGET_GRIDVIEW -> new ItemGridView(context);
            case ViewBeans.VIEW_TYPE_WIDGET_ANALOGCLOCK -> new ItemAnalogClock(context);
            case ViewBeans.VIEW_TYPE_WIDGET_DATEPICKER -> new ItemDatePicker(context);
            case ViewBeans.VIEW_TYPE_WIDGET_TIMEPICKER -> new ItemTimePicker(context);
            case ViewBeans.VIEW_TYPE_WIDGET_DIGITALCLOCK -> new ItemDigitalClock(context);
            case ViewBeans.VIEW_TYPE_LAYOUT_TABLAYOUT -> new ItemTabLayout(context);
            case ViewBeans.VIEW_TYPE_LAYOUT_VIEWPAGER -> new ItemViewPager(context);
            case ViewBeans.VIEW_TYPE_LAYOUT_BOTTOMNAVIGATIONVIEW ->
                    new ItemBottomNavigationView(context);
            case ViewBeans.VIEW_TYPE_WIDGET_BADGEVIEW -> new ItemBadgeView(context);
            case ViewBeans.VIEW_TYPE_WIDGET_PATTERNLOCKVIEW -> new ItemPatternLockView(context);
            case ViewBeans.VIEW_TYPE_WIDGET_WAVESIDEBAR -> new ItemWaveSideBar(context);
            case ViewBeans.VIEW_TYPE_WIDGET_MATERIALBUTTON -> {
                if (viewBean.convert != null && viewBean.convert.endsWith("ExtendedFloatingActionButton")) {
                    yield new ItemExtendedFloatingActionButton(context);
                }
                yield new ItemMaterialButton(context);
            }
            case ViewBeans.VIEW_TYPE_WIDGET_SIGNINBUTTON -> new ItemSignInButton(context);
            case ViewBeans.VIEW_TYPE_WIDGET_CIRCLEIMAGEVIEW -> new ItemCircleImageView(context);
            case ViewBeans.VIEW_TYPE_WIDGET_LOTTIEANIMATIONVIEW -> new ItemLottieAnimation(context);
            case ViewBeans.VIEW_TYPE_WIDGET_YOUTUBEPLAYERVIEW -> new ItemYoutubePlayer(context);
            case ViewBeans.VIEW_TYPE_WIDGET_OTPVIEW -> new ItemOTPView(context);
            case ViewBeans.VIEW_TYPE_WIDGET_CODEVIEW -> new ItemCodeView(context);
            case ViewBeans.VIEW_TYPE_WIDGET_RECYCLERVIEW -> new ItemRecyclerView(context);
            default -> getUnknownItemView(viewBean);
        };
        item.setId(++b);
        item.setTag(viewBean.id);
        ((ItemView) item).setBean(viewBean);
        updateItemView(item, viewBean);
        return item;
    }

    private View getUnknownItemView(ViewBean bean) {
        return new ItemLinearLayout(context);
    }

    public void updateRootLayout(String sc_id, String fileName) {
        InjectRootLayoutManager manager = new InjectRootLayoutManager(sc_id);
        var currentBean = manager.toBean(fileName);
        View rootView = createItemView(currentBean);
        if (rootView instanceof ItemView sy) {
            sy.setFixed(true);
        }
        if (rootLayout != null) {
            removeView(rootLayout);
        } else {
            rootLayout = (ViewGroup) rootView;
        }
        if (rootLayout instanceof ItemView sy) {
            if (!currentBean.isEqual(sy.getBean())) {
                rootLayout = (ViewGroup) rootView;
            }
        }
        addView(rootLayout);
    }

    private void updateItemView(View view, ViewBean viewBean) {
        ImageBean imageBean;
        String str;
        var injectHandler = new InjectAttributeHandler(viewBean);
        if (viewBean.id.charAt(0) == '_') {
            LayoutParams layoutParams = new LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            layoutParams.leftMargin = (int) wB.a(getContext(), (float) viewBean.layout.marginLeft);
            layoutParams.topMargin = (int) wB.a(getContext(), (float) viewBean.layout.marginTop);
            layoutParams.rightMargin = (int) wB.a(getContext(), (float) viewBean.layout.marginRight);
            layoutParams.bottomMargin = (int) wB.a(getContext(), (float) viewBean.layout.marginBottom);
            int layoutGravity = viewBean.layout.layoutGravity;
            if ((layoutGravity & Gravity.LEFT) == Gravity.LEFT) {
                layoutParams.addRule(RelativeLayout.ALIGN_PARENT_LEFT);
            }
            if ((layoutGravity & Gravity.TOP) == Gravity.TOP) {
                layoutParams.addRule(RelativeLayout.ALIGN_PARENT_TOP);
            }
            if ((layoutGravity & Gravity.RIGHT) == Gravity.RIGHT) {
                layoutParams.addRule(RelativeLayout.ALIGN_PARENT_RIGHT);
            }
            if ((layoutGravity & Gravity.BOTTOM) == Gravity.BOTTOM) {
                layoutParams.addRule(RelativeLayout.ALIGN_PARENT_BOTTOM);
            }
            if ((layoutGravity & Gravity.CENTER_HORIZONTAL) == Gravity.CENTER_HORIZONTAL) {
                layoutParams.addRule(RelativeLayout.CENTER_HORIZONTAL);
            }
            if ((layoutGravity & Gravity.CENTER_VERTICAL) == Gravity.CENTER_VERTICAL) {
                layoutParams.addRule(RelativeLayout.CENTER_VERTICAL);
            }
            if ((layoutGravity & Gravity.CENTER) == Gravity.CENTER) {
                layoutParams.addRule(RelativeLayout.CENTER_IN_PARENT);
            }
            view.setLayoutParams(layoutParams);
            if (viewBean.getClassInfo().b("FloatingActionButton") && (imageBean = viewBean.image) != null && (str = imageBean.resName) != null && !str.isEmpty()) {
                try {
                    crashlytics.log("ViewPane: trying to set image to FAB");
                    FloatingActionButton fab = (FloatingActionButton) view;
                    if (resourcesManager.h(viewBean.image.resName) == ProjectResourceBean.PROJECT_RES_TYPE_RESOURCE) {
                        int resourceId = getContext().getResources().getIdentifier(viewBean.image.resName, "drawable", getContext().getPackageName());
                        if (resourceId != 0) {
                            fab.setImageResource(resourceId);
                        }
                    } else if (viewBean.image.resName.equals("default_image")) {
                        fab.setImageResource(R.drawable.default_image);
                    } else {
                        String imagePath = resourcesManager.f(viewBean.image.resName);
                        File imageFile = new File(imagePath);

                        if (imageFile.exists()) {
                            int scaleFactor = Math.round(getResources().getDisplayMetrics().density / 2.0f);

                            if (imagePath.endsWith(".xml")) {
                                crashlytics.log("ViewPane: loading scaled XML/SVG image");
                                FilePathUtil fpu = new FilePathUtil();
                                svgUtils.loadScaledSvgIntoImageView(new AppCompatImageView(getContext()) {
                                    @Override
                                    public void setImageBitmap(Bitmap bitmap) {
                                        fab.setImageBitmap(bitmap);
                                    }
                                }, fpu.getSvgFullPath(sc_id, viewBean.image.resName), scaleFactor);
                            } else {
                                Bitmap bitmap = BitmapFactory.decodeFile(imagePath);
                                if (bitmap != null) {
                                    Bitmap scaledBitmap = Bitmap.createScaledBitmap(
                                            bitmap,
                                            bitmap.getWidth() * scaleFactor,
                                            bitmap.getHeight() * scaleFactor,
                                            true
                                    );
                                    fab.setImageBitmap(scaledBitmap);
                                }
                            }
                        } else {
                            crashlytics.log("ViewPane: converting XML to SVG for FAB");
                            VectorDrawableLoader vectorDrawableLoader = new VectorDrawableLoader();
                            ImageView tempImageView = new AppCompatImageView(getContext()) {
                                @Override
                                public void setImageDrawable(android.graphics.drawable.Drawable drawable) {
                                    fab.setImageDrawable(drawable);
                                }
                            };
                            vectorDrawableLoader.setImageVectorFromFile(tempImageView, vectorDrawableLoader.getVectorFullPath(DesignActivity.sc_id, viewBean.image.resName));
                        }
                    }
                } catch (Exception exception) {
                    crashlytics.recordException(exception);
                }
            }
            view.setRotation(viewBean.image.rotate);
            view.setAlpha(viewBean.alpha);
            view.setTranslationX(wB.a(getContext(), viewBean.translationX));
            view.setTranslationY(wB.a(getContext(), viewBean.translationY));
            view.setScaleX(viewBean.scaleX);
            view.setScaleY(viewBean.scaleY);
            view.setVisibility(View.VISIBLE);
            return;
        }
        updateLayout(view, viewBean);
        view.setRotation(viewBean.image.rotate);
        view.setAlpha(viewBean.alpha);
        view.setTranslationX(wB.a(getContext(), viewBean.translationX));
        view.setTranslationY(wB.a(getContext(), viewBean.translationY));
        view.setScaleX(viewBean.scaleX);
        view.setScaleY(viewBean.scaleY);
        String backgroundResource = viewBean.layout.backgroundResource;
        if (backgroundResource != null) {
            backgroundResource = backgroundResource.trim();
            if (backgroundResource.startsWith("@drawable/")) {
                backgroundResource = backgroundResource.substring("@drawable/".length()).trim();
            }
            boolean hasBackgroundResource = !backgroundResource.isEmpty()
                    && !"NONE".equalsIgnoreCase(backgroundResource);
            if (hasBackgroundResource) {
                try {
                    if (resourcesManager.h(backgroundResource) == ProjectResourceBean.PROJECT_RES_TYPE_RESOURCE) {
                        int backgroundId = getContext().getResources().getIdentifier(
                                backgroundResource, "drawable", getContext().getPackageName());
                        if (backgroundId != 0) {
                            view.setBackgroundResource(backgroundId);
                        }
                    } else {
                        String backgroundRes = resourcesManager.f(backgroundResource);
                        if (backgroundRes != null && backgroundRes.endsWith(".9.png")) {
                            Bitmap decodedBitmap = zB.a(backgroundRes);
                            if (decodedBitmap != null) {
                                byte[] ninePatchChunk = decodedBitmap.getNinePatchChunk();
                                if (NinePatch.isNinePatchChunk(ninePatchChunk)) {
                                    view.setBackground(new NinePatchDrawable(getResources(), decodedBitmap, ninePatchChunk, new Rect(), null));
                                } else {
                                    view.setBackground(new BitmapDrawable(getResources(), backgroundRes));
                                }
                            }
                        } else if (backgroundRes != null) {
                            Bitmap decodedBitmap = BitmapFactory.decodeFile(backgroundRes);
                            if (decodedBitmap != null) {
                                int round2 = Math.max(1, Math.round(getResources().getDisplayMetrics().density / 2.0f));
                                view.setBackground(new BitmapDrawable(getResources(), Bitmap.createScaledBitmap(
                                        decodedBitmap, Math.max(1, decodedBitmap.getWidth() * round2),
                                        Math.max(1, decodedBitmap.getHeight() * round2), true)));
                            }
                        }
                    }
                } catch (Exception e) {
                    Log.e("DEBUG", "Unable to preview background resource: " + backgroundResource, e);
                }
            }
        }
        Gx classInfo = viewBean.getClassInfo();
        if (classInfo.a("LinearLayout")) {
            LinearLayout linearLayout = (LinearLayout) view;
            linearLayout.setOrientation(viewBean.layout.orientation);
            linearLayout.setWeightSum(viewBean.layout.weightSum);
            if (view instanceof ItemLinearLayout) {
                ((ItemLinearLayout) view).setLayoutGravity(viewBean.layout.gravity);
            }
        }

        int actualParentType = getActualParentType(view, viewBean.parentType);

        if (view.getParent() instanceof ItemConstraintLayout) {
            actualParentType = ViewBean.VIEW_TYPE_LAYOUT_CONSTRAINT;
        } else if (view.getParent() instanceof ItemRelativeLayout) {
            actualParentType = ViewBean.VIEW_TYPE_LAYOUT_RELATIVE;
        }

        if (actualParentType == ViewBean.VIEW_TYPE_LAYOUT_RELATIVE) {
            updateRelative(view, injectHandler);
        }

        if (classInfo.a("TextView")) {
            TextView textView = (TextView) view;
            updateTextView(textView, viewBean);
            updateCompoundDrawables(textView, injectHandler);
            if (!classInfo.b("Button") && !classInfo.b("Switch")) {
                textView.setGravity(viewBean.layout.gravity);
            } else {
                int gravity = viewBean.layout.gravity;
                if (gravity == LayoutBean.GRAVITY_NONE) {
                    textView.setGravity(Gravity.CENTER);
                } else {
                    textView.setGravity(gravity);
                }
            }
        }
        if (classInfo.a("EditText")) {
            updateEditText((EditText) view, viewBean);
        }
        if (classInfo.a("ImageView")) {
            if (resourcesManager.h(viewBean.image.resName) == ProjectResourceBean.PROJECT_RES_TYPE_RESOURCE) {
                ((ImageView) view).setImageResource(getContext().getResources().getIdentifier(viewBean.image.resName, "drawable", getContext().getPackageName()));
            } else if (viewBean.image.resName.equals("default_image")) {
                ((ImageView) view).setImageResource(R.drawable.default_image);
            } else {
                try {
                    String imagelocation = resourcesManager.f(viewBean.image.resName);
                    File file = new File(imagelocation);
                    if (file.exists() && file.length() > 0) {
                        int round3 = Math.round(getResources().getDisplayMetrics().density / 2.0f);
                        if (imagelocation.endsWith(".xml")) {
                            FilePathUtil fpu = new FilePathUtil();
                            svgUtils.loadScaledSvgIntoImageView((ImageView) view, fpu.getSvgFullPath(sc_id, viewBean.image.resName), round3);
                        } else {
                            Bitmap decodeFile3 = BitmapFactory.decodeFile(imagelocation);
                            ((ImageView) view).setImageBitmap(Bitmap.createScaledBitmap(decodeFile3, decodeFile3.getWidth() * round3, decodeFile3.getHeight() * round3, true));
                        }
                    } else {
                        VectorDrawableLoader vectorDrawableLoader = new VectorDrawableLoader();
                        vectorDrawableLoader.setImageVectorFromFile((ImageView) view, vectorDrawableLoader.getVectorFullPath(DesignActivity.sc_id, viewBean.image.resName));
                    }
                } catch (Exception unused2) {
                    crashlytics.recordException(unused2);
                    FileUtil.deleteFile(new VectorDrawableLoader().getVectorFullPath(DesignActivity.sc_id, viewBean.image.resName));
                    viewBean.image.resName = "default_image";
                    ((ImageView) view).setImageResource(R.drawable.default_image);
                }
            }
            if (classInfo.b("CircleImageView")) {
                updateCircleImageView((ItemCircleImageView) view, injectHandler);
            } else {
                ((ImageView) view).setScaleType(ImageView.ScaleType.valueOf(viewBean.image.scaleType));
            }
            String injectedSource = injectHandler.getAttributeValueOf("src");
            if (!TextUtils.isEmpty(injectedSource)) {
                Drawable sourceDrawable = resolveMaterialButtonIcon(injectedSource);
                if (sourceDrawable != null) ((ImageView) view).setImageDrawable(sourceDrawable);
            }
        }
        if (classInfo.a("CompoundButton")) {
            ((CompoundButton) view).setChecked(viewBean.checked != 0);
        }
        if (view instanceof ItemMaterialSlider materialSlider) {
            updateMaterialSlider(materialSlider, injectHandler);
        } else if (classInfo.b("SeekBar")) {
            SeekBar seekBar = (SeekBar) view;
            seekBar.setProgress(viewBean.progress);
            seekBar.setMax(viewBean.max);
        }
        if (classInfo.b("ProgressBar") && view instanceof ItemProgressBar progressView) {
            progressView.setProgressBarStyle(viewBean);
        }
        if (classInfo.b("CalendarView")) {
            ((CalendarView) view).setFirstDayOfWeek(viewBean.firstDayOfWeek);
        }
        if (classInfo.b("AdView")) {
            ((ItemAdView) view).setAdSize(viewBean.adSize);
        }
        if (classInfo.b("CardView")) {
            var cardView = (ItemCardView) view;
            cardView.setContentPadding(
                    viewBean.layout.paddingLeft,
                    viewBean.layout.paddingTop,
                    viewBean.layout.paddingRight,
                    viewBean.layout.paddingBottom);
            updateCardView(cardView, injectHandler);
        }
        if (classInfo.b("TabLayout")) {
            updateTabLayout((ItemTabLayout) view, injectHandler);
        }
        if (view instanceof MaterialButton materialButton) {
            updateMaterialButton(materialButton, injectHandler, viewBean);
        }
        if ("include".equals(viewBean.convert)) {
            updateIncludePreview(view, viewBean);
        }
        if (classInfo.b("SignInButton")) {
            ItemSignInButton button = (ItemSignInButton) view;
            boolean hasButtonSize = false;
            boolean hasColorScheme = false;
            for (String line : viewBean.inject.split("\n")) {
                if (line.contains("buttonSize")) {
                    String buttonSize = extractAttrValue(line, "app:buttonSize");
                    if (!buttonSize.startsWith("@")) {
                        hasButtonSize = true;
                        switch (buttonSize) {
                            case "icon_only":
                                button.setSize(ItemSignInButton.ButtonSize.ICON_ONLY);
                                break;
                            case "wide":
                                button.setSize(ItemSignInButton.ButtonSize.WIDE);
                                break;
                            case "standard":
                            default:
                                button.setSize(ItemSignInButton.ButtonSize.STANDARD);
                                break;
                        }
                    }
                }
                if (line.contains("colorScheme")) {
                    String colorScheme = extractAttrValue(line, "app:colorScheme");
                    if (!colorScheme.startsWith("@")) {
                        hasColorScheme = true;
                        switch (colorScheme) {
                            case "dark":
                                button.setColorScheme(ItemSignInButton.ColorScheme.DARK);
                                break;
                            case "auto":
                            case "light":
                            default:
                                button.setColorScheme(ItemSignInButton.ColorScheme.LIGHT);
                                break;
                        }
                    }
                }
                if (!hasButtonSize) button.setSize(ItemSignInButton.ButtonSize.STANDARD);
                if (!hasColorScheme) button.setColorScheme(ItemSignInButton.ColorScheme.LIGHT);
            }
        }
        var elevation = injectHandler.getAttributeValueOf("elevation");
        if (!elevation.isEmpty()) {
            view.setElevation(PropertiesUtil.resolveSize(elevation, 0));
        }
        view.setVisibility(VISIBLE);
        if (view instanceof EditorListItem listItem) {
            String listitem = injectHandler.getAttributeValueOf("listitem");
            String itemCount = injectHandler.getAttributeValueOf("itemCount");
            if (!TextUtils.isEmpty(listitem)) {
                listItem.setListItem(android.R.layout.simple_list_item_1);
            }
            crashlytics.log("ViewPane: setting item count to EditorListItem");
            if (!TextUtils.isEmpty(itemCount)) {
                if (TextUtils.isEmpty(listitem)) {
                    try {
                        listItem.setItemCount(Integer.parseInt(itemCount));
                    } catch (Exception exception) {
                        crashlytics.recordException(exception);
                    }
                }
            }
        }

        final int resolvedParentType = actualParentType;
        post(() -> {
            if (resolvedParentType == ViewBean.VIEW_TYPE_LAYOUT_CONSTRAINT) {
                updateConstraint(view, injectHandler);
            }
        });
    }

    public ItemView findItemViewByTag(String str) {
        View findViewWithTag = null;
        if (str.charAt(0) == '_') {
            findViewWithTag = findViewWithTag(str);
        } else {
            if (rootLayout != null) {
                findViewWithTag = rootLayout.findViewWithTag(str);
            }
        }
        if (findViewWithTag instanceof ItemView) {
            return (ItemView) findViewWithTag;
        }
        return null;
    }

    public View addFab(ViewBean viewBean) {
        View findViewWithTag = findViewWithTag("_fab");
        if (findViewWithTag != null) {
            return findViewWithTag;
        }
        ItemFloatingActionButton itemFloatingActionButton = new ItemFloatingActionButton(context);
        itemFloatingActionButton.setTag("_fab");
        itemFloatingActionButton.setLayoutParams(new LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        itemFloatingActionButton.setMainColor(ProjectFile.getColor(sc_id, ProjectFile.COLOR_ACCENT));
        itemFloatingActionButton.setFixed(true);
        if (viewBean == null) {
            ViewBean viewBean2 = new ViewBean("_fab", ViewBean.VIEW_TYPE_WIDGET_FAB);
            LayoutBean layoutBean = viewBean2.layout;
            layoutBean.marginLeft = 16;
            layoutBean.marginTop = 16;
            layoutBean.marginRight = 16;
            layoutBean.marginBottom = 16;
            layoutBean.layoutGravity = Gravity.RIGHT | Gravity.BOTTOM;
            itemFloatingActionButton.setBean(viewBean2);
        } else {
            itemFloatingActionButton.setBean(viewBean);
        }
        addView(itemFloatingActionButton);
        updateItemView(itemFloatingActionButton, itemFloatingActionButton.getBean());
        return itemFloatingActionButton;
    }

    public void resetView(boolean shouldClearViewInfo) {
        highlightedTextView.setVisibility(View.GONE);
        ViewParent parent = highlightedTextView.getParent();
        if (parent != null) {
            ((ViewGroup) parent).removeView(highlightedTextView);
        }
        if (shouldClearViewInfo) {
            viewInfo = null;
        }
    }

    public void updateView(int x, int y, int width, int height) {
        ViewInfo viewInfo = getViewInfo(x, y);
        if (viewInfo == null) {
            resetView(true);
        } else {
            if (this.viewInfo != viewInfo) {
                resetView(true);
                ViewGroup viewGroup = (ViewGroup) viewInfo.view();
                viewGroup.addView(highlightedTextView, viewInfo.index());
                if (viewGroup instanceof LinearLayout) {
                    highlightedTextView.setLayoutParams(new LinearLayout.LayoutParams(width, height));
                } else if (viewGroup instanceof FrameLayout) {
                    highlightedTextView.setLayoutParams(new FrameLayout.LayoutParams(width, height));
                } else {
                    highlightedTextView.setLayoutParams(new LayoutParams(width, height));
                }
                highlightedTextView.setVisibility(View.VISIBLE);
                this.viewInfo = viewInfo;
            }

            View targetView = viewInfo.view();
            if (targetView instanceof ItemVerticalScrollView) {
                int topEdge = viewInfo.rect().top;
                int bottomEdge = viewInfo.rect().bottom;
                int threshold = (int) (40 * getScaleY());

                if (y < topEdge + threshold) {
                    targetView.scrollBy(0, -15);
                } else if (y > bottomEdge - threshold) {
                    targetView.scrollBy(0, 15);
                }
            } else if (targetView instanceof ItemHorizontalScrollView) {
                int leftEdge = viewInfo.rect().left;
                int rightEdge = viewInfo.rect().right;
                int threshold = (int) (40 * getScaleX());

                if (x < leftEdge + threshold) {
                    targetView.scrollBy(-15, 0);
                } else if (x > rightEdge - threshold) {
                    targetView.scrollBy(15, 0);
                }
            }
        }
    }

    public void updateViewBeanProperties(ViewBean viewBean, int x, int y) {
        ViewInfo viewInfo = getViewInfo(x, y);
        if (viewInfo != null) {
            View view = viewInfo.view();
            if (view instanceof LinearLayout) {
                viewBean.preIndex = viewBean.index;
                viewBean.index = viewInfo.index();
                viewBean.preParent = viewBean.parent;
                viewBean.parent = view.getTag().toString();
                viewBean.preParentType = viewBean.parentType;
                viewBean.parentType = ViewBean.VIEW_TYPE_LAYOUT_LINEAR;
            } else if (view instanceof ItemVerticalScrollView) {
                viewBean.preIndex = viewBean.index;
                viewBean.index = viewInfo.index();
                viewBean.preParent = viewBean.parent;
                viewBean.parent = view.getTag().toString();
                viewBean.preParentType = viewBean.parentType;
                viewBean.parentType = ViewBean.VIEW_TYPE_LAYOUT_VSCROLLVIEW;
                viewBean.layout.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            } else if (view instanceof ItemHorizontalScrollView) {
                viewBean.preIndex = viewBean.index;
                viewBean.index = viewInfo.index();
                viewBean.preParent = viewBean.parent;
                viewBean.parent = view.getTag().toString();
                viewBean.preParentType = viewBean.parentType;
                viewBean.parentType = ViewBean.VIEW_TYPE_LAYOUT_HSCROLLVIEW;
                viewBean.layout.width = ViewGroup.LayoutParams.WRAP_CONTENT;
            } else if (view instanceof ItemCardView) {
                viewBean.preIndex = viewBean.index;
                viewBean.index = viewInfo.index();
                viewBean.preParent = viewBean.parent;
                viewBean.parent = view.getTag().toString();
                viewBean.preParentType = viewBean.parentType;
                viewBean.parentType = ViewBeans.VIEW_TYPE_LAYOUT_CARDVIEW;
                viewBean.layout.width = ViewGroup.LayoutParams.MATCH_PARENT;
            } else if (view instanceof ItemRelativeLayout) {
                viewBean.preIndex = viewBean.index;
                viewBean.index = viewInfo.index();
                viewBean.preParent = viewBean.parent;
                viewBean.parent = view.getTag().toString();
                viewBean.preParentType = viewBean.parentType;
                viewBean.parentType = ViewBean.VIEW_TYPE_LAYOUT_RELATIVE;
            } else if (view instanceof ItemConstraintLayout) {
                viewBean.preIndex = viewBean.index;
                viewBean.index = viewInfo.index();
                viewBean.preParent = viewBean.parent;
                viewBean.parent = view.getTag().toString();
                viewBean.preParentType = viewBean.parentType;
                viewBean.parentType = ViewBean.VIEW_TYPE_LAYOUT_CONSTRAINT;
            }
        } else {
            viewBean.preIndex = viewBean.index;
            viewBean.preParent = viewBean.parent;
            viewBean.parent = "root";
            viewBean.preParentType = viewBean.parentType;
            if (rootLayout instanceof ItemView sy) {
                viewBean.parentType = sy.getBean().type;
            } else {
                viewBean.parentType = ViewBean.VIEW_TYPE_LAYOUT_LINEAR;
            }
            viewBean.index = -1;
        }
    }

    private ViewInfo getViewInfo(int x, int y) {
        ViewInfo result = null;
        int highestPriority = -1;
        for (ViewInfo viewInfo : viewInfos) {
            if (viewInfo.rect().contains(x, y) && highestPriority < viewInfo.depth()) {
                highestPriority = viewInfo.depth();
                result = viewInfo;
            }
        }
        return result;
    }

    private void a(ViewBean view, ItemLinearLayout linearLayout) {
        ViewBean containerBean = linearLayout.getBean();
        if (containerBean != null && "include".equals(containerBean.convert)) return;
        float scaleX = getScaleX();
        float scaleY = getScaleY();
        int[] locationOnScreen = new int[2];
        linearLayout.getLocationOnScreen(locationOnScreen);
        int layoutGravity = linearLayout.getLayoutGravity();
        int horizontalGravity = layoutGravity & Gravity.FILL_HORIZONTAL;
        int verticalGravity = layoutGravity & Gravity.FILL_VERTICAL;
        Rect parentRect = new Rect(locationOnScreen[0], locationOnScreen[1], (int) (linearLayout.getWidth() * getScaleX()) + locationOnScreen[0], (int) (linearLayout.getHeight() * getScaleY()) + locationOnScreen[1]);
        addViewInfo(parentRect, linearLayout, -1, calculateViewDepth(linearLayout));

        int parentWidth = (int) (linearLayout.getMeasuredWidth() * scaleX);
        int parentHeight = (int) (linearLayout.getMeasuredHeight() * scaleY);
        int paddingLeft = parentRect.left + (int) (linearLayout.getPaddingLeft() * scaleX);
        int paddingTop = parentRect.top + (int) (linearLayout.getPaddingTop() * scaleY);

        int childIndex = 0;
        for (int i = 0; i < linearLayout.getChildCount(); i++) {
            View child = linearLayout.getChildAt(i);
            if (child != null && child.getTag() != null && (view == null || view.id == null || !child.getTag().equals(view.id)) && child.getVisibility() == View.VISIBLE) {
                int[] childLocationOnScreen = new int[2];
                linearLayout.getLocationOnScreen(childLocationOnScreen);
                Rect childRect = new Rect();
                var layoutParams = (LinearLayout.LayoutParams) child.getLayoutParams();
                int leftMargin = layoutParams.leftMargin;
                int rightMargin = layoutParams.rightMargin;
                int topMargin = layoutParams.topMargin;
                int bottomMargin = layoutParams.bottomMargin;
                int childWidth = (int) (child.getMeasuredWidth() * linearLayout.getScaleX());
                int childHeight = (int) (child.getMeasuredHeight() * linearLayout.getScaleY());
                if (linearLayout.getOrientation() == LinearLayout.VERTICAL) {
                    if (verticalGravity == Gravity.CENTER_VERTICAL) {
                        int childTopY;
                        if (i == 0) {
                            childTopY = childLocationOnScreen[1] - (int) (topMargin * scaleY);
                            int parentLeft = parentRect.left;
                            addViewInfo(
                                    new Rect(
                                            parentLeft,
                                            paddingTop,
                                            parentWidth + parentLeft,
                                            childTopY),
                                    linearLayout,
                                    0,
                                    calculateViewDepth(linearLayout) + 1);
                        } else {
                            childTopY = paddingTop;
                        }
                        paddingTop =
                                (int) ((topMargin + childHeight + bottomMargin) * scaleY)
                                        + childTopY;
                        int parentLeft = parentRect.left;
                        childRect.left = paddingLeft;
                        childRect.top = childTopY;
                        childRect.right = parentWidth + parentLeft;
                        childRect.bottom = paddingTop;
                        paddingLeft = parentLeft;
                    } else if (verticalGravity == Gravity.BOTTOM) {
                        int childTopY = (int) (topMargin * scaleY);
                        paddingLeft = parentRect.left;
                        childRect.left = paddingLeft;
                        childRect.top = paddingTop;
                        childRect.right = parentWidth + paddingLeft;
                        childRect.bottom = paddingTop - childTopY;
                        paddingTop = (int) ((paddingTop + childHeight + bottomMargin) * scaleY);
                    } else {
                        int childBottomY =
                                (int) ((childHeight + topMargin + bottomMargin) * scaleY)
                                        + paddingTop;
                        paddingLeft = parentRect.left;
                        childRect.left = paddingLeft;
                        childRect.top = paddingTop;
                        childRect.right = parentWidth + paddingLeft;
                        childRect.bottom = childBottomY;
                        paddingTop = childBottomY;
                    }
                } else {
                    if (horizontalGravity == Gravity.CENTER_HORIZONTAL) {
                        if (i == 0) {
                            int childStartX = childLocationOnScreen[0] - (int) (leftMargin * scaleX);
                            int parentTop = parentRect.top;
                            addViewInfo(
                                    new Rect(
                                            paddingLeft,
                                            parentTop,
                                            childStartX,
                                            parentHeight + parentTop),
                                    linearLayout,
                                    0,
                                    calculateViewDepth(linearLayout) + 1);
                            paddingLeft = childStartX;
                        }
                        paddingTop = parentRect.top;
                        childRect.left = paddingLeft;
                        childRect.top = paddingTop;
                        childRect.right =
                                (int) ((childWidth + leftMargin + rightMargin) * scaleX)
                                        + paddingLeft;
                        childRect.bottom = parentHeight + paddingTop;
                        paddingLeft = childRect.right;
                    } else if (horizontalGravity == Gravity.RIGHT) {
                        paddingTop = parentRect.top;
                        childRect.left = paddingLeft;
                        childRect.top = paddingTop;
                        childRect.right = paddingLeft - (int) (leftMargin * scaleX);
                        childRect.bottom = parentHeight + paddingTop;
                        paddingLeft = (int) ((paddingLeft + childWidth + rightMargin) * scaleX);
                    } else {
                        paddingTop = parentRect.top;
                        childRect.left = paddingLeft;
                        childRect.top = paddingTop;
                        childRect.right =
                                (int) ((childWidth + leftMargin + rightMargin) * scaleX)
                                        + paddingLeft;
                        childRect.bottom = parentHeight + paddingTop;
                        paddingLeft = childRect.right;
                    }
                }
                addViewInfo(
                        childRect, linearLayout, childIndex, calculateViewDepth(linearLayout) + 1);

                if (child instanceof ItemLinearLayout) {
                    a(view, (ItemLinearLayout) child);
                } else if (child instanceof ItemHorizontalScrollView) {
                    a(view, (ViewGroup) child);
                } else if (child instanceof ItemVerticalScrollView) {
                    a(view, (ViewGroup) child);
                } else if (child instanceof ItemCardView) {
                    a(view, (ViewGroup) child);
                } else if (child instanceof ItemRelativeLayout relativeLayout) {
                    addDroppableForViewGroup(view, relativeLayout);
                } else if (child instanceof ItemConstraintLayout constraintLayout) {
                    addDroppableForViewGroup(view, constraintLayout);
                }
                childIndex++;
            }
        }
    }

    private void addDroppableForViewGroup(ViewBean viewBean, ViewGroup viewGroup) {
        int[] viewLocationOnScreen = new int[2];
        viewGroup.getLocationOnScreen(viewLocationOnScreen);
        int xCoordinate = viewLocationOnScreen[0];
        int yCoordinate = viewLocationOnScreen[1];
        addViewInfo(new Rect(xCoordinate, yCoordinate,
                        (int) (viewGroup.getWidth() * getScaleX()) + xCoordinate,
                        (int) (viewGroup.getHeight() * getScaleY()) + yCoordinate),
                viewGroup, -1, calculateViewDepth(viewGroup)
        );
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            View childAt = viewGroup.getChildAt(i);
            if (childAt != null && childAt.getTag() != null && (viewBean == null || viewBean.id == null || !childAt.getTag().equals(viewBean.id)) && childAt.getVisibility() == View.VISIBLE) {
                if (childAt instanceof ItemLinearLayout) {
                    a(viewBean, (ItemLinearLayout) childAt);
                } else if (childAt instanceof ItemHorizontalScrollView) {
                    a(viewBean, (ViewGroup) childAt);
                } else if (childAt instanceof ItemVerticalScrollView) {
                    a(viewBean, (ViewGroup) childAt);
                } else if (childAt instanceof ItemCardView) {
                    a(viewBean, (ViewGroup) childAt);
                } else if (childAt instanceof ItemRelativeLayout relativeLayout) {
                    addDroppableForViewGroup(viewBean, relativeLayout);
                } else if (childAt instanceof ItemConstraintLayout constraintLayout) {
                    addDroppableForViewGroup(viewBean, constraintLayout);
                }
            }
        }
    }

    private void a(ViewBean viewBean, ViewGroup viewGroup) {
        int childCount = viewGroup.getChildCount();
        int index = 0;
        for (int i = 0; i < childCount; i++) {
            View childAt = viewGroup.getChildAt(i);
            if (childAt != null && childAt.getTag() != null && (viewBean == null || viewBean.id == null || !childAt.getTag().equals(viewBean.id)) && childAt.getVisibility() == View.VISIBLE) {
                index++;
                if (childAt instanceof ItemLinearLayout) {
                    a(viewBean, (ItemLinearLayout) childAt);
                } else if (childAt instanceof ItemHorizontalScrollView) {
                    a(viewBean, (ViewGroup) childAt);
                } else if (childAt instanceof ItemVerticalScrollView) {
                    a(viewBean, (ViewGroup) childAt);
                } else if (childAt instanceof ItemCardView) {
                    a(viewBean, (ViewGroup) childAt);
                } else if (childAt instanceof ItemRelativeLayout relativeLayout) {
                    addDroppableForViewGroup(viewBean, relativeLayout);
                } else if (childAt instanceof ItemConstraintLayout constraintLayout) {
                    addDroppableForViewGroup(viewBean, constraintLayout);
                }
            }
        }
        if (index < 1) {
            int[] viewLocationOnScreen = new int[2];
            viewGroup.getLocationOnScreen(viewLocationOnScreen);
            int xCoordinate = viewLocationOnScreen[0];
            int yCoordinate = viewLocationOnScreen[1];
            addViewInfo(new Rect(xCoordinate, yCoordinate,
                            (int) (viewGroup.getWidth() * getScaleX()) + xCoordinate,
                            (int) (viewGroup.getHeight() * getScaleY()) + yCoordinate),
                    viewGroup, -1, calculateViewDepth(viewGroup)
            );
        }
    }

    private void addViewInfo(Rect rect, View view, int i, int i2) {
        viewInfos.add(new ViewInfo(rect, view, i, i2));
    }

    public void addViewAndUpdateIndex(View view) {
        if (view == null || !(view instanceof ItemView)) return;
        ViewBean bean = ((ItemView) view).getBean();
        if (rootLayout != null && bean != null) {
            ViewGroup viewGroup = rootLayout.findViewWithTag(bean.parent);
            if (viewGroup != null) {
                viewGroup.addView(view, bean.index);
                if (bean.parentType == ViewBean.VIEW_TYPE_LAYOUT_RELATIVE) {
                    updateRelativeParentViews(view, new InjectAttributeHandler(bean));
                } else if (bean.parentType == ViewBean.VIEW_TYPE_LAYOUT_CONSTRAINT) {
                    post(() -> updateConstraintParentViews(view, new InjectAttributeHandler(bean)));
                }
                if (viewGroup instanceof ScrollContainer scrollContainer) {
                    scrollContainer.reindexChildren();
                }
            }
        }
    }

    private int getActualParentType(View view, int defaultValue) {
        var parent = (ViewGroup) view.getParent();
        if (parent != null) {
            if (parent instanceof ItemLinearLayout) {
                return ViewBean.VIEW_TYPE_LAYOUT_LINEAR;
            } else if (parent instanceof ItemRelativeLayout) {
                return ViewBean.VIEW_TYPE_LAYOUT_RELATIVE;
            } else if (parent instanceof ItemConstraintLayout) {
                return ViewBean.VIEW_TYPE_LAYOUT_CONSTRAINT;
            } else if (parent instanceof ItemCardView) {
                return ViewBeans.VIEW_TYPE_LAYOUT_CARDVIEW;
            } else if (parent instanceof ItemHorizontalScrollView) {
                return ViewBean.VIEW_TYPE_LAYOUT_HSCROLLVIEW;
            } else if (parent instanceof ItemVerticalScrollView) {
                return ViewBean.VIEW_TYPE_LAYOUT_VSCROLLVIEW;
            }
        }
        return defaultValue;
    }

    private void updateLayout(View view, ViewBean viewBean) {
        crashlytics.log("ViewPane: Updating layout");

        int actualParentType = getActualParentType(view, viewBean.parentType);

        if (view.getParent() instanceof ItemConstraintLayout) {
            actualParentType = ViewBean.VIEW_TYPE_LAYOUT_CONSTRAINT;
        } else if (view.getParent() instanceof ItemRelativeLayout) {
            actualParentType = ViewBean.VIEW_TYPE_LAYOUT_RELATIVE;
        }

        LayoutBean layoutBean = viewBean.layout;
        int width = layoutBean.width;
        int height = layoutBean.height;
        if (width > 0) {
            width = (int) wB.a(getContext(), (float) viewBean.layout.width);
        }
        if (height > 0) {
            height = (int) wB.a(getContext(), (float) viewBean.layout.height);
        }

        int leftMargin = (int) wB.a(getContext(), (float) viewBean.layout.marginLeft);
        int topMargin = (int) wB.a(getContext(), (float) viewBean.layout.marginTop);
        int rightMargin = (int) wB.a(getContext(), (float) viewBean.layout.marginRight);
        int bottomMargin = (int) wB.a(getContext(), (float) viewBean.layout.marginBottom);

        if (viewBean.layout.backgroundResColor == null) {
            view.setBackgroundColor(viewBean.layout.backgroundColor);
        } else {
            view.setBackgroundColor(PropertiesUtil.parseColor(colorsEditorManager.getColorValue(context, viewBean.layout.backgroundResColor, 3, material3LibraryManager.canUseNightVariantColors())));
        }

        if (actualParentType == ViewBean.VIEW_TYPE_LAYOUT_LINEAR) {
            LinearLayout.LayoutParams layoutParams2 = new LinearLayout.LayoutParams(width, height);
            layoutParams2.setMargins(leftMargin, topMargin, rightMargin, bottomMargin);
            LayoutBean layoutBean3 = viewBean.layout;
            view.setPadding(layoutBean3.paddingLeft, layoutBean3.paddingTop, layoutBean3.paddingRight, layoutBean3.paddingBottom);
            int layoutGravity = viewBean.layout.layoutGravity;
            if (layoutGravity != LayoutBean.GRAVITY_NONE) {
                layoutParams2.gravity = layoutGravity;
            }
            layoutParams2.weight = viewBean.layout.weight;
            view.setLayoutParams(layoutParams2);
        } else if (actualParentType == ViewBean.VIEW_TYPE_LAYOUT_RELATIVE) {
            RelativeLayout.LayoutParams layoutParams2 = new RelativeLayout.LayoutParams(width, height);
            layoutParams2.setMargins(leftMargin, topMargin, rightMargin, bottomMargin);
            LayoutBean layoutBean3 = viewBean.layout;
            view.setPadding(layoutBean3.paddingLeft, layoutBean3.paddingTop, layoutBean3.paddingRight, layoutBean3.paddingBottom);
            view.setLayoutParams(layoutParams2);
        } else if (actualParentType == ViewBean.VIEW_TYPE_LAYOUT_CONSTRAINT) {
            ConstraintLayout.LayoutParams layoutParams2 = new ConstraintLayout.LayoutParams(width, height);
            layoutParams2.setMargins(leftMargin, topMargin, rightMargin, bottomMargin);
            LayoutBean layoutBean3 = viewBean.layout;
            view.setPadding(layoutBean3.paddingLeft, layoutBean3.paddingTop, layoutBean3.paddingRight, layoutBean3.paddingBottom);
            view.setLayoutParams(layoutParams2);
        } else {
            FrameLayout.LayoutParams layoutParams3 = new FrameLayout.LayoutParams(width, height);
            layoutParams3.setMargins(leftMargin, topMargin, rightMargin, bottomMargin);
            LayoutBean layoutBean4 = viewBean.layout;
            view.setPadding(layoutBean4.paddingLeft, layoutBean4.paddingTop, layoutBean4.paddingRight, layoutBean4.paddingBottom);
            int layoutGravity = viewBean.layout.layoutGravity;
            if (layoutGravity != LayoutBean.GRAVITY_NONE) {
                layoutParams3.gravity = layoutGravity;
            }
            view.setLayoutParams(layoutParams3);
        }
    }

    private void updateRelativeParentViews(View view, InjectAttributeHandler handler) {
        var viewBean = handler.getBean();
        updateRelative(view, handler);

        ViewGroup parent = rootLayout.findViewWithTag(viewBean.parent);
        if (parent == null) {
            return;
        }

        for (int i = 0; i < parent.getChildCount(); i++) {
            var child = parent.getChildAt(i);
            if (child instanceof ItemView editorItem) {
                updateRelative(child, new InjectAttributeHandler(editorItem.getBean()));
            }
        }
    }

    private void updateConstraintParentViews(View view, InjectAttributeHandler handler) {
        var viewBean = handler.getBean();
        updateConstraint(view, handler);

        ViewGroup parent = rootLayout.findViewWithTag(viewBean.parent);
        if (parent == null) {
            return;
        }

        for (int i = 0; i < parent.getChildCount(); i++) {
            var child = parent.getChildAt(i);
            if (child instanceof ItemView editorItem) {
                updateConstraint(child, new InjectAttributeHandler(editorItem.getBean()));
            }
        }
    }

    private void updateConstraint(View view, InjectAttributeHandler handler) {
        var bean = handler.getBean();
        var parentAttr = bean.parentAttributes;

        if (!(view.getLayoutParams() instanceof ConstraintLayout.LayoutParams)) {
            return;
        }

        ConstraintLayout.LayoutParams params = (ConstraintLayout.LayoutParams) view.getLayoutParams();

        params.topToTop = -1;
        params.topToBottom = -1;
        params.bottomToTop = -1;
        params.bottomToBottom = -1;
        params.startToStart = -1;
        params.startToEnd = -1;
        params.endToStart = -1;
        params.endToEnd = -1;
        params.leftToLeft = -1;
        params.leftToRight = -1;
        params.rightToLeft = -1;
        params.rightToRight = -1;
        params.baselineToBaseline = -1;

        params.topToTop = resolveConstraintId(getConstraintAttr(handler, parentAttr, "layout_constraintTop_toTopOf"));
        params.topToBottom = resolveConstraintId(getConstraintAttr(handler, parentAttr, "layout_constraintTop_toBottomOf"));
        params.bottomToTop = resolveConstraintId(getConstraintAttr(handler, parentAttr, "layout_constraintBottom_toTopOf"));
        params.bottomToBottom = resolveConstraintId(getConstraintAttr(handler, parentAttr, "layout_constraintBottom_toBottomOf"));
        params.startToStart = resolveConstraintId(getConstraintAttr(handler, parentAttr, "layout_constraintStart_toStartOf"));
        params.startToEnd = resolveConstraintId(getConstraintAttr(handler, parentAttr, "layout_constraintStart_toEndOf"));
        params.endToStart = resolveConstraintId(getConstraintAttr(handler, parentAttr, "layout_constraintEnd_toStartOf"));
        params.endToEnd = resolveConstraintId(getConstraintAttr(handler, parentAttr, "layout_constraintEnd_toEndOf"));
        params.leftToLeft = resolveConstraintId(getConstraintAttr(handler, parentAttr, "layout_constraintLeft_toLeftOf"));
        params.leftToRight = resolveConstraintId(getConstraintAttr(handler, parentAttr, "layout_constraintLeft_toRightOf"));
        params.rightToLeft = resolveConstraintId(getConstraintAttr(handler, parentAttr, "layout_constraintRight_toLeftOf"));
        params.rightToRight = resolveConstraintId(getConstraintAttr(handler, parentAttr, "layout_constraintRight_toRightOf"));
        params.baselineToBaseline = resolveConstraintId(getConstraintAttr(handler, parentAttr, "layout_constraintBaseline_toBaselineOf"));

        String hBias = getConstraintAttr(handler, parentAttr, "layout_constraintHorizontal_bias");
        if (hBias != null && !hBias.isEmpty()) {
            try { params.horizontalBias = Float.parseFloat(hBias); } catch (Exception ignored) {}
        }
        String vBias = getConstraintAttr(handler, parentAttr, "layout_constraintVertical_bias");
        if (vBias != null && !vBias.isEmpty()) {
            try { params.verticalBias = Float.parseFloat(vBias); } catch (Exception ignored) {}
        }
        String ratio = getConstraintAttr(handler, parentAttr, "layout_constraintDimensionRatio");
        if (ratio != null && !ratio.isEmpty()) {
            params.dimensionRatio = ratio;
        }
        String matchConstraintPercentWidth = getConstraintAttr(handler, parentAttr, "layout_constraintWidth_percent");
        if (matchConstraintPercentWidth != null && !matchConstraintPercentWidth.isEmpty()) {
            try { params.matchConstraintPercentWidth = Float.parseFloat(matchConstraintPercentWidth); } catch (Exception ignored) {}
        }
        String matchConstraintPercentHeight = getConstraintAttr(handler, parentAttr, "layout_constraintHeight_percent");
        if (matchConstraintPercentHeight != null && !matchConstraintPercentHeight.isEmpty()) {
            try { params.matchConstraintPercentHeight = Float.parseFloat(matchConstraintPercentHeight); } catch (Exception ignored) {}
        }

        view.setLayoutParams(params);
    }

    private String getConstraintAttr(InjectAttributeHandler handler, Object parentAttrObj, String attrName) {
        String val = handler.getAttributeValueOf(attrName);
        if (val != null && !val.trim().isEmpty()) {
            return val.trim();
        }
        if (parentAttrObj instanceof java.util.Map) {
            java.util.Map<?, ?> parentMap = (java.util.Map<?, ?>) parentAttrObj;
            Object mapVal = parentMap.get("app:" + attrName);
            if (mapVal != null && !mapVal.toString().trim().isEmpty()) {
                return mapVal.toString().trim();
            }
            mapVal = parentMap.get(attrName);
            if (mapVal != null && !mapVal.toString().trim().isEmpty()) {
                return mapVal.toString().trim();
            }
        }
        return "";
    }

    private int resolveConstraintId(String value) {
        if (value == null || value.trim().isEmpty()) return -1;
        value = value.trim();

        if ("parent".equals(value) || "0".equals(value)) {
            return 0;
        }

        String tag = value;
        if (tag.startsWith("@id/")) {
            tag = tag.substring(4);
        } else if (tag.startsWith("@+id/")) {
        tag = tag.substring(5);
        }

        View refView = null;
        if (rootLayout != null) {
            refView = rootLayout.findViewWithTag(tag);
        }
        if (refView == null) {
            refView = findViewWithTag(tag);
        }

        if (refView != null) {
            return refView.getId();
        }

        return -1;
    }

    private void updateRelative(View view, InjectAttributeHandler handler) {
        String layout_centerInParent = handler.getAttributeValueOf("layout_centerInParent");
        String layout_centerVertical = handler.getAttributeValueOf("layout_centerVertical");
        String layout_centerHorizontal = handler.getAttributeValueOf("layout_centerHorizontal");

        var bean = handler.getBean();
        var parent = bean.parentAttributes;
        if (Boolean.parseBoolean(layout_centerInParent)
                || parent.containsKey("android:layout_centerInParent")
                && Boolean.parseBoolean(parent.get("android:layout_centerInParent")))
            InvokeUtil.invoke(
                    view.getLayoutParams(),
                    "addRule",
                    new Class[]{int.class},
                    RelativeLayout.CENTER_IN_PARENT);

        if (Boolean.parseBoolean(layout_centerVertical)
                || parent.containsKey("android:layout_centerVertical")
                && Boolean.parseBoolean(parent.get("android:layout_centerVertical")))
            InvokeUtil.invoke(
                    view.getLayoutParams(),
                    "addRule",
                    new Class[]{int.class},
                    RelativeLayout.CENTER_VERTICAL);

        if (Boolean.parseBoolean(layout_centerHorizontal)
                || parent.containsKey("android:layout_centerHorizontal")
                && Boolean.parseBoolean(parent.get("android:layout_centerHorizontal")))
            InvokeUtil.invoke(
                    view.getLayoutParams(),
                    "addRule",
                    new Class[]{int.class},
                    RelativeLayout.CENTER_HORIZONTAL);

        String layout_alignParentStart = handler.getAttributeValueOf("layout_alignParentStart");
        String layout_alignParentRight = handler.getAttributeValueOf("layout_alignParentRight");
        String layout_alignParentTop = handler.getAttributeValueOf("layout_alignParentTop");
        String layout_alignParentEnd = handler.getAttributeValueOf("layout_alignParentEnd");
        String layout_alignParentLeft = handler.getAttributeValueOf("layout_alignParentLeft");
        String layout_alignParentBottom = handler.getAttributeValueOf("layout_alignParentBottom");

        if (Boolean.parseBoolean(layout_alignParentStart)
                || parent.containsKey("android:layout_alignParentStart")
                && Boolean.parseBoolean(parent.get("android:layout_alignParentStart"))) {
            InvokeUtil.invoke(
                    view.getLayoutParams(),
                    "addRule",
                    new Class[]{int.class},
                    RelativeLayout.ALIGN_PARENT_START);
        }

        if (Boolean.parseBoolean(layout_alignParentRight)
                || parent.containsKey("android:layout_alignParentRight")
                && Boolean.parseBoolean(parent.get("android:layout_alignParentRight"))) {
            InvokeUtil.invoke(
                    view.getLayoutParams(),
                    "addRule",
                    new Class[]{int.class},
                    RelativeLayout.ALIGN_PARENT_RIGHT);
        }

        if (Boolean.parseBoolean(layout_alignParentTop)
                || parent.containsKey("android:layout_alignParentTop")
                && Boolean.parseBoolean(parent.get("android:layout_alignParentTop"))) {
            InvokeUtil.invoke(
                    view.getLayoutParams(),
                    "addRule",
                    new Class[]{int.class},
                    RelativeLayout.ALIGN_PARENT_TOP);
        }

        if (Boolean.parseBoolean(layout_alignParentEnd)
                || parent.containsKey("android:layout_alignParentEnd")
                && Boolean.parseBoolean(parent.get("android:layout_alignParentEnd"))) {
            InvokeUtil.invoke(
                    view.getLayoutParams(),
                    "addRule",
                    new Class[]{int.class},
                    RelativeLayout.ALIGN_PARENT_END);
        }

        if (Boolean.parseBoolean(layout_alignParentLeft)
                || parent.containsKey("android:layout_alignParentLeft")
                && Boolean.parseBoolean(parent.get("android:layout_alignParentLeft"))) {
            InvokeUtil.invoke(
                    view.getLayoutParams(),
                    "addRule",
                    new Class[]{int.class},
                    RelativeLayout.ALIGN_PARENT_LEFT);
        }

        if (Boolean.parseBoolean(layout_alignParentBottom)
                || parent.containsKey("android:layout_alignParentBottom")
                && Boolean.parseBoolean(parent.get("android:layout_alignParentBottom"))) {
            InvokeUtil.invoke(
                    view.getLayoutParams(),
                    "addRule",
                    new Class[]{int.class},
                    RelativeLayout.ALIGN_PARENT_BOTTOM);
        }

        if (parent.containsKey("android:layout_alignStart")) {
            setRelativeRule(view, parent.get("android:layout_alignStart"), RelativeLayout.ALIGN_START);
        } else setRelativeRule(view, handler, "layout_alignStart", RelativeLayout.ALIGN_START);
        if (parent.containsKey("android:layout_alignRight")) {
            setRelativeRule(view, parent.get("android:layout_alignRight"), RelativeLayout.ALIGN_RIGHT);
        } else setRelativeRule(view, handler, "layout_alignRight", RelativeLayout.ALIGN_RIGHT);
        if (parent.containsKey("android:layout_alignTop")) {
            setRelativeRule(view, parent.get("android:layout_alignTop"), RelativeLayout.ALIGN_TOP);
        } else setRelativeRule(view, handler, "layout_alignTop", RelativeLayout.ALIGN_TOP);
        if (parent.containsKey("android:layout_alignEnd")) {
            setRelativeRule(view, parent.get("android:layout_alignEnd"), RelativeLayout.ALIGN_END);
        } else setRelativeRule(view, handler, "layout_alignEnd", RelativeLayout.ALIGN_END);
        if (parent.containsKey("android:layout_alignLeft")) {
            setRelativeRule(view, parent.get("android:layout_alignLeft"), RelativeLayout.ALIGN_LEFT);
        } else setRelativeRule(view, handler, "layout_alignLeft", RelativeLayout.ALIGN_LEFT);
        if (parent.containsKey("android:layout_alignBottom")) {
            setRelativeRule(view, parent.get("android:layout_alignBottom"), RelativeLayout.ALIGN_BOTTOM);
        } else setRelativeRule(view, handler, "layout_alignBottom", RelativeLayout.ALIGN_BOTTOM);
        if (parent.containsKey("android:layout_alignBaseline")) {
            setRelativeRule(view, parent.get("android:layout_alignBaseline"), RelativeLayout.ALIGN_BASELINE);
        } else
            setRelativeRule(view, handler, "layout_alignBaseline", RelativeLayout.ALIGN_BASELINE);

        if (parent.containsKey("android:layout_above")) {
            setRelativeRule(view, parent.get("android:layout_above"), RelativeLayout.ABOVE);
        } else setRelativeRule(view, handler, "layout_above", RelativeLayout.ABOVE);
        if (parent.containsKey("android:layout_below")) {
            setRelativeRule(view, parent.get("android:layout_below"), RelativeLayout.BELOW);
        } else setRelativeRule(view, handler, "layout_below", RelativeLayout.BELOW);
        if (parent.containsKey("android:layout_toStartOf")) {
            setRelativeRule(view, parent.get("android:layout_toStartOf"), RelativeLayout.START_OF);
        } else setRelativeRule(view, handler, "layout_toStartOf", RelativeLayout.START_OF);
        if (parent.containsKey("android:layout_toRightOf")) {
            setRelativeRule(view, parent.get("android:layout_toRightOf"), RelativeLayout.RIGHT_OF);
        } else setRelativeRule(view, handler, "layout_toRightOf", RelativeLayout.RIGHT_OF);
        if (parent.containsKey("android:layout_toEndOf")) {
            setRelativeRule(view, parent.get("android:layout_toEndOf"), RelativeLayout.END_OF);
        } else setRelativeRule(view, handler, "layout_toEndOf", RelativeLayout.END_OF);
        if (parent.containsKey("android:layout_toLeftOf")) {
            setRelativeRule(view, parent.get("android:layout_toLeftOf"), RelativeLayout.LEFT_OF);
        } else setRelativeRule(view, handler, "layout_toLeftOf", RelativeLayout.LEFT_OF);
    }

    private void setRelativeRule(
            View view, InjectAttributeHandler handler, String attribute, int rule) {
        String referenceId = handler.getAttributeValueOf(attribute);
        if (referenceId != null && !referenceId.isEmpty()) {
            var reference = PropertiesUtil.getUnitOrPrefix(referenceId);
            if (reference != null) {
                setRelativeRule(view, reference.second, rule);
            }
        }
    }

    private void setRelativeRule(View view, String id, int rule) {
        View refView = rootLayout.findViewWithTag(id);
        if (refView != null) {
            InvokeUtil.invoke(
                    view.getLayoutParams(),
                    "addRule",
                    new Class[]{int.class, int.class},
                    rule,
                    refView.getId());
        }
    }

    private void updateTextView(TextView textView, ViewBean viewBean) {
        String str = viewBean.text.text;
        if (str != null && str.contains("\\n")) {
            str = viewBean.text.text.replaceAll("\\\\n", "\n");
        }
        textView.setText(str.startsWith(stringsStart) ? getXmlString(str) : str);
        String textFont = new InjectAttributeHandler(viewBean).getAttributeValueOf("fontFamily");
        if (textFont != null && !textFont.isEmpty()) {
            if (textFont.startsWith("@font/")) {
                textFont = textFont.substring(6);
                String textFontPath =
                        new ResourceUtil(sc_id, "font").getResourcePathFromName(textFont);
                textView.setTypeface(
                        textFontPath != null
                                && !textFontPath.isEmpty()
                                && new File(textFontPath).exists()
                                ? Typeface.createFromFile(textFontPath)
                                : null,
                        viewBean.text.textType);
            } else {
                textView.setTypeface(null, viewBean.text.textType);
            }
        } else {
            textView.setTypeface(null, viewBean.text.textType);
        }
        if (defaultTextColor == 0) {
            defaultTextColor = textView.getTextColors().getDefaultColor();
        }
        if (viewBean.text.resTextColor == null) {
            textView.setTextColor(
                    viewBean.text.textColor == 0xffffff ? defaultTextColor : viewBean.text.textColor
            );
        } else {
            textView.setTextColor(PropertiesUtil.parseColor(colorsEditorManager.getColorValue(context, viewBean.text.resTextColor, 3, material3LibraryManager.canUseNightVariantColors())));
        }
        textView.setTextSize(viewBean.text.textSize);
        textView.setLines(viewBean.text.line);
        textView.setSingleLine(viewBean.text.singleLine != 0);
    }

    public String getXmlString(String key) {
        if (sc_id == null) {
            return key;
        }
        String filePath = wq.b(sc_id) + "/files/resource/values/strings.xml";

        ArrayList<HashMap<String, Object>> stringsListMap = new ArrayList<>();

        StringsEditorManager stringsEditorManager = new StringsEditorManager();
        stringsEditorManager.convertXmlStringsToListMap(FileUtil.readFileIfExist(filePath), stringsListMap);

        if (key.equals("@string/app_name") && !stringsEditorManager.isXmlStringsExist(stringsListMap, "app_name")) {
            return yB.c(lC.b(sc_id), "my_app_name");
        }

        for (HashMap<String, Object> map : stringsListMap) {
            String keyValue = stringsStart + map.get("key").toString().trim();
            if (key.equals(keyValue)) {
                return map.get("text").toString();
            }
        }

        return key;
    }

    private void updateEditText(EditText editText, ViewBean viewBean) {
        String str = viewBean.text.hint;
        editText.setHint(str.startsWith(stringsStart) ? getXmlString(str) : str);
        if (defaultHintColor == 0) {
            defaultHintColor = editText.getHintTextColors().getDefaultColor();
        }
        if (viewBean.text.resHintColor == null) {
            editText.setHintTextColor(
                    viewBean.text.hintColor == 0xffffff ? defaultHintColor : viewBean.text.hintColor
            );
        } else {
            editText.setHintTextColor(PropertiesUtil.parseColor(colorsEditorManager.getColorValue(context, viewBean.text.resHintColor, 3, material3LibraryManager.canUseNightVariantColors())));
        }
    }

    private void updateCardView(ItemCardView cardView, InjectAttributeHandler handler) {
        var bean = handler.getBean();
        String cardBackgroundColor = handler.getAttributeValueOf("cardBackgroundColor");
        String cardElevation = handler.getAttributeValueOf("cardElevation");
        String cardCornerRadius = handler.getAttributeValueOf("cardCornerRadius");
        String compatPadding = handler.getAttributeValueOf("cardUseCompatPadding");
        String strokeColor = handler.getAttributeValueOf("strokeColor");
        String strokeWidth = handler.getAttributeValueOf("strokeWidth");

        if (cardBackgroundColor.isEmpty()) {
            if (bean.layout.backgroundResColor == null) {
                cardView.setCardBackgroundColor(bean.layout.backgroundColor);
            } else {
                cardView.setCardBackgroundColor(PropertiesUtil.parseColor(colorsEditorManager.getColorValue(context, bean.layout.backgroundResColor, 3, material3LibraryManager.canUseNightVariantColors())));
            }
        } else {
            cardView.setCardBackgroundColor(PropertiesUtil.parseColor(colorsEditorManager.getColorValue(context, cardBackgroundColor, 3, material3LibraryManager.canUseNightVariantColors())));
        }

        cardView.setCardElevation(PropertiesUtil.resolveSize(cardElevation, 4));
        cardView.setRadius(PropertiesUtil.resolveSize(cardCornerRadius, 8));
        cardView.setUseCompatPadding(Boolean.parseBoolean(TextUtils.isEmpty(compatPadding) ? "false" : compatPadding));
        cardView.setStrokeWidth(PropertiesUtil.resolveSize(strokeWidth, 0));
        cardView.setStrokeColor(PropertiesUtil.isHexColor(strokeColor) ? PropertiesUtil.parseColor(strokeColor) : Color.WHITE);
    }

    private void updateCircleImageView(ItemCircleImageView imageView, InjectAttributeHandler handler) {
        String borderColor = handler.getAttributeValueOf("civ_border_color");
        String backgroundColor = handler.getAttributeValueOf("civ_circle_background_color");
        String borderWidth = handler.getAttributeValueOf("civ_border_width");
        String borderOverlay = handler.getAttributeValueOf("civ_border_overlay");

        imageView.setBorderColor(PropertiesUtil.isHexColor(borderColor) ? PropertiesUtil.parseColor(borderColor) : 0xff008dcd);
        imageView.setCircleBackgroundColor(PropertiesUtil.isHexColor(backgroundColor) ? PropertiesUtil.parseColor(backgroundColor) : 0xff008dcd);
        imageView.setBorderWidth(PropertiesUtil.resolveSize(borderWidth, 3));
        imageView.setBorderOverlay(Boolean.parseBoolean(TextUtils.isEmpty(borderOverlay) ? "false" : borderOverlay));
    }

    private void updateTabLayout(ItemTabLayout tabLayout, InjectAttributeHandler handler) {
        String gravity = handler.getAttributeValueOf("tabGravity");
        String mode = handler.getAttributeValueOf("tabMode");
        String indicatorHeight = handler.getAttributeValueOf("tabIndicatorHeight");
        String indicatorColor = handler.getAttributeValueOf("tabIndicatorColor");
        String textColor = handler.getAttributeValueOf("tabTextColor");
        String selectedTextColor = handler.getAttributeValueOf("tabSelectedTextColor");

        tabLayout.setTabGravity(switch (gravity) {
            case "center" -> TabLayout.GRAVITY_CENTER;
            case "start" -> TabLayout.GRAVITY_START;
            default -> TabLayout.GRAVITY_FILL;
        });
        tabLayout.setTabMode(switch (mode) {
            case "auto" -> TabLayout.MODE_AUTO;
            case "scrollable" -> TabLayout.MODE_SCROLLABLE;
            default -> TabLayout.MODE_FIXED;
        });
        tabLayout.setSelectedTabIndicatorHeight(PropertiesUtil.resolveSize(indicatorHeight, 3));
        tabLayout.setSelectedTabIndicatorColor(PropertiesUtil.isHexColor(indicatorColor) ? PropertiesUtil.parseColor(indicatorColor) : 0xffffc107);
        int tabTextColor = PropertiesUtil.isHexColor(textColor) ? PropertiesUtil.parseColor(textColor) : 0xff57beee;
        int tabSelectedTextColor = PropertiesUtil.isHexColor(selectedTextColor) ? PropertiesUtil.parseColor(selectedTextColor) : Color.WHITE;
        tabLayout.setTabTextColors(tabTextColor, tabSelectedTextColor);
    }

    private void updateIncludePreview(View view, ViewBean viewBean) {
        if (!(view instanceof ItemLinearLayout container)) return;
        View preview = container.findViewById(R.id.include_preview_root);
        if (preview == null) {
            preview = LayoutInflater.from(getContext()).inflate(R.layout.item_include_preview, container, false);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            container.addView(preview, params);
        }

        TextView title = preview.findViewById(R.id.include_preview_title);
        TextView[] items = new TextView[]{
                preview.findViewById(R.id.include_preview_item_1),
                preview.findViewById(R.id.include_preview_item_2),
                preview.findViewById(R.id.include_preview_item_3)
        };
        TextView more = preview.findViewById(R.id.include_preview_more);
        String customView = viewBean.customView == null ? "" : viewBean.customView.trim();
        if (customView.isEmpty() || "none".equalsIgnoreCase(customView)) {
            title.setText("Included layout · not selected");
            items[0].setText("Choose a layout in Properties");
            items[0].setVisibility(VISIBLE);
            items[1].setVisibility(GONE);
            items[2].setVisibility(GONE);
            more.setVisibility(GONE);
            return;
        }

        title.setText("Included layout · " + customView + ".xml");
        ArrayList<ViewBean> children = new ArrayList<>();
        try {
            ArrayList<ViewBean> source = jC.a(sc_id).d(ProjectFileBean.getXmlName(customView));
            if (source != null) {
                for (ViewBean child : source) {
                    if (child == null || "root".equals(child.id) || "_root".equals(child.id)) continue;
                    children.add(child);
                }
            }
        } catch (Exception exception) {
            Log.e("ViewPane", "Unable to read include preview for layout " + customView, exception);
        }

        for (int index = 0; index < items.length; index++) {
            if (index >= children.size()) {
                items[index].setVisibility(GONE);
                continue;
            }
            ViewBean child = children.get(index);
            String label = child.text == null ? "" : child.text.text;
            if (TextUtils.isEmpty(label)) {
                String className = child.convert == null ? "" : child.convert;
                int split = className.lastIndexOf('.');
                label = split >= 0 ? className.substring(split + 1) : className;
                if (TextUtils.isEmpty(label)) label = "View";
            }
            label = label.replaceAll("(?<=[a-z])(?=[A-Z])", " ").trim();
            if (label.length() > 20) label = label.substring(0, 18) + "…";
            items[index].setText(label);
            items[index].setVisibility(VISIBLE);
            items[index].setBackgroundResource(child.convert != null && child.convert.endsWith("MaterialButton")
                    ? R.drawable.bg_include_preview_button
                    : child.convert != null && (child.convert.endsWith("EditText") || child.convert.endsWith("TextInputLayout"))
                    ? R.drawable.bg_include_preview_field : R.drawable.bg_include_preview_item);
        }
        if (children.isEmpty()) {
            items[0].setText("Layout is empty or unavailable");
            items[0].setBackgroundResource(R.drawable.bg_include_preview_item);
            items[0].setVisibility(VISIBLE);
            items[1].setVisibility(GONE);
            items[2].setVisibility(GONE);
            more.setVisibility(GONE);
        } else if (children.size() > items.length) {
            more.setText("+" + (children.size() - items.length) + " more views");
            more.setVisibility(VISIBLE);
        } else {
            more.setVisibility(GONE);
        }
    }

    private void updateMaterialSlider(ItemMaterialSlider slider, InjectAttributeHandler handler) {
        float from = parseFiniteFloat(handler.getAttributeValueOf("valueFrom"), 0f);
        float to = parseFiniteFloat(handler.getAttributeValueOf("valueTo"), 100f);
        if (to <= from) { from = 0f; to = 100f; }
        float step = Math.max(0f, parseFiniteFloat(handler.getAttributeValueOf("stepSize"), 0f));
        try {
            slider.setStepSize(0f);
            slider.setValueFrom(from);
            slider.setValueTo(to);
            if (step > 0f && Math.abs(((to - from) / step) - Math.round((to - from) / step)) < 0.001f) {
                slider.setStepSize(step);
            }
            float requestedValue = parseFiniteFloat(handler.getAttributeValueOf("value"), from);
            requestedValue = Math.max(from, Math.min(to, requestedValue));
            if (step > 0f && slider.getStepSize() > 0f) {
                requestedValue = from + Math.round((requestedValue - from) / step) * step;
                requestedValue = Math.max(from, Math.min(to, requestedValue));
            }
            slider.setValue(requestedValue);
        } catch (IllegalArgumentException | IllegalStateException invalidRange) {
            Log.w("ViewPane", "Invalid Material Slider range; using a safe 0..100 range", invalidRange);
            try {
                slider.setStepSize(0f);
                slider.setValueFrom(0f);
                slider.setValueTo(100f);
                slider.setValue(0f);
            } catch (RuntimeException ignored) { }
        }
        String thumbRadius = handler.getAttributeValueOf("thumbRadius");
        String trackHeight = handler.getAttributeValueOf("trackHeight");
        String haloRadius = handler.getAttributeValueOf("haloRadius");
        if (!TextUtils.isEmpty(thumbRadius)) slider.setThumbRadius(Math.max(0, PropertiesUtil.resolveSize(thumbRadius, 10)));
        if (!TextUtils.isEmpty(trackHeight)) slider.setTrackHeight(Math.max(1, PropertiesUtil.resolveSize(trackHeight, 4)));
        if (!TextUtils.isEmpty(haloRadius)) slider.setHaloRadius(Math.max(0, PropertiesUtil.resolveSize(haloRadius, 24)));
        String labelBehavior = handler.getAttributeValueOf("labelBehavior");
        if (!TextUtils.isEmpty(labelBehavior)) {
            slider.setLabelBehavior(switch (labelBehavior) {
                case "withinBounds" -> 1;
                case "gone" -> 2;
                default -> 0;
            });
        }
    }

    private float parseFiniteFloat(String value, float fallback) {
        if (TextUtils.isEmpty(value)) return fallback;
        try {
            float parsed = Float.parseFloat(value.trim());
            return Float.isNaN(parsed) || Float.isInfinite(parsed) ? fallback : parsed;
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private void updateMaterialButton(MaterialButton materialButton, InjectAttributeHandler handler, ViewBean viewBean) {
        String radius = handler.getAttributeValueOf("cornerRadius");
        String stroke = handler.getAttributeValueOf("strokeWidth");
        String iconSize = handler.getAttributeValueOf("iconSize");
        String iconPadding = handler.getAttributeValueOf("iconPadding");
        String iconGravity = handler.getAttributeValueOf("iconGravity");
        String iconTint = handler.getAttributeValueOf("iconTint");
        String strokeColor = handler.getAttributeValueOf("strokeColor");
        String backgroundTint = handler.getAttributeValueOf("backgroundTint");
        String style = handler.getAttributeValueOf("style");

        boolean extendedFab = viewBean != null && viewBean.convert != null
                && viewBean.convert.endsWith("ExtendedFloatingActionButton");
        materialButton.setStrokeWidth(PropertiesUtil.resolveSize(stroke, 0));
        materialButton.setCornerRadius(PropertiesUtil.resolveSize(radius, extendedFab ? 24 : 8));

        if (!TextUtils.isEmpty(iconSize)) {
            materialButton.setIconSize(Math.max(1, PropertiesUtil.resolveSize(iconSize, 24)));
        } else if (extendedFab) {
            materialButton.setIconSize(Math.max(1, (int) wB.a(getContext(), 24f)));
        }
        if (!TextUtils.isEmpty(iconPadding)) {
            materialButton.setIconPadding(Math.max(0, PropertiesUtil.resolveSize(iconPadding, 0)));
        } else if (extendedFab) {
            materialButton.setIconPadding((int) wB.a(getContext(), 8f));
        }
        materialButton.setIconGravity(switch (iconGravity) {
            case "start" -> com.google.android.material.button.MaterialButton.ICON_GRAVITY_START;
            case "textStart" -> com.google.android.material.button.MaterialButton.ICON_GRAVITY_TEXT_START;
            case "end" -> com.google.android.material.button.MaterialButton.ICON_GRAVITY_END;
            case "textEnd" -> com.google.android.material.button.MaterialButton.ICON_GRAVITY_TEXT_END;
            case "top" -> com.google.android.material.button.MaterialButton.ICON_GRAVITY_TOP;
            case "textTop" -> com.google.android.material.button.MaterialButton.ICON_GRAVITY_TEXT_TOP;
            default -> com.google.android.material.button.MaterialButton.ICON_GRAVITY_TEXT_START;
        });
        if (extendedFab) {

            materialButton.setPadding(16, 10, 20, 10);
            materialButton.setElevation(wB.a(getContext(), 4f));
            materialButton.setMinimumHeight((int) wB.a(getContext(), 48f));
        }

        if (PropertiesUtil.isHexColor(iconTint)) {
            materialButton.setIconTint(ColorStateList.valueOf(PropertiesUtil.parseColor(iconTint)));
        }
        if (PropertiesUtil.isHexColor(strokeColor)) {
            materialButton.setStrokeColor(ColorStateList.valueOf(PropertiesUtil.parseColor(strokeColor)));
        }
        if (PropertiesUtil.isHexColor(backgroundTint)) {
            materialButton.setBackgroundTintList(ColorStateList.valueOf(PropertiesUtil.parseColor(backgroundTint)));
        }

        String iconValue = handler.getAttributeValueOf("icon");
        if (iconValue == null || iconValue.trim().isEmpty()) {
            materialButton.setIcon(null);
        } else {
            Drawable iconDrawable = resolveMaterialButtonIcon(iconValue);
            if (iconDrawable != null) materialButton.setIcon(iconDrawable);
        }

        if (style.contains("IconButton")) {
            int iconExtent = PropertiesUtil.resolveSize(iconSize, 24);
            int buttonExtent = Math.max(iconExtent + (int) wB.a(getContext(), 24f), (int) wB.a(getContext(), 48f));
            ViewGroup.LayoutParams iconParams = materialButton.getLayoutParams();
            if (iconParams != null) {
                if (iconParams.width == ViewGroup.LayoutParams.WRAP_CONTENT || iconParams.width <= 0) iconParams.width = buttonExtent;
                if (iconParams.height == ViewGroup.LayoutParams.WRAP_CONTENT || iconParams.height <= 0) iconParams.height = buttonExtent;
                materialButton.setLayoutParams(iconParams);
            }
            materialButton.setCornerRadius(buttonExtent / 2);
            materialButton.setInsetTop(0);
            materialButton.setInsetBottom(0);
            materialButton.setPadding(0, 0, 0, 0);
            if (style.contains("Tonal")) {
                materialButton.setBackgroundTintList(ColorStateList.valueOf(com.google.android.material.color.MaterialColors.getColor(materialButton, R.attr.colorSecondaryContainer)));
            }
        }
        if (style.contains("Outlined") || style.contains("outlined")) {
            materialButton.setBackgroundTintList(ColorStateList.valueOf(Color.TRANSPARENT));
            if (materialButton.getStrokeWidth() == 0) {
                materialButton.setStrokeWidth(Math.max(1, PropertiesUtil.resolveSize("1dp", 1)));
            }
            if (!PropertiesUtil.isHexColor(strokeColor)) {
                materialButton.setStrokeColor(ColorStateList.valueOf(materialButton.getCurrentTextColor()));
            }
        } else if (style.contains("TextButton") || style.contains("TextButtonStyle")
                || style.contains("TextButton".toLowerCase()) || style.contains(".Text")) {
            materialButton.setBackgroundTintList(ColorStateList.valueOf(Color.TRANSPARENT));
            materialButton.setStrokeWidth(0);
        } else if (style.contains("Tonal")) {
            materialButton.setBackgroundTintList(ColorStateList.valueOf(com.google.android.material.color.MaterialColors.getColor(materialButton, R.attr.colorSecondaryContainer)));
        }
    }

    private void updateCompoundDrawables(TextView textView, InjectAttributeHandler handler) {
        String leftValue = handler.getAttributeValueOf("drawableLeft");
        String startValue = handler.getAttributeValueOf("drawableStart");
        String rightValue = handler.getAttributeValueOf("drawableRight");
        String endValue = handler.getAttributeValueOf("drawableEnd");
        String topValue = handler.getAttributeValueOf("drawableTop");
        String bottomValue = handler.getAttributeValueOf("drawableBottom");
        String startOrLeft = !TextUtils.isEmpty(startValue) ? startValue : leftValue;
        String endOrRight = !TextUtils.isEmpty(endValue) ? endValue : rightValue;
        Drawable start = resolveMaterialButtonIcon(startOrLeft);
        Drawable top = resolveMaterialButtonIcon(topValue);
        Drawable end = resolveMaterialButtonIcon(endOrRight);
        Drawable bottom = resolveMaterialButtonIcon(bottomValue);
        if (!TextUtils.isEmpty(startOrLeft) || !TextUtils.isEmpty(topValue)
                || !TextUtils.isEmpty(endOrRight) || !TextUtils.isEmpty(bottomValue)) {
            textView.setCompoundDrawablesRelativeWithIntrinsicBounds(start, top, end, bottom);
        }
    }

    private Drawable resolveMaterialButtonIcon(String value) {
        String name = value == null ? "" : value.trim();
        String resourceType = "drawable";
        if (name.startsWith("@drawable/")) {
            name = name.substring("@drawable/".length());
        } else if (name.startsWith("@mipmap/")) {
            name = name.substring("@mipmap/".length());
            resourceType = "mipmap";
        } else if (name.startsWith("drawable/")) {
            name = name.substring("drawable/".length());
        } else if (name.startsWith("mipmap/")) {
            name = name.substring("mipmap/".length());
            resourceType = "mipmap";
        }
        if (name.isEmpty() || name.startsWith("?") || name.startsWith("@color/")
                || name.startsWith("@android:")) return null;

        try {
            int resourceId = getContext().getResources().getIdentifier(name, resourceType, getContext().getPackageName());
            if (resourceId == 0 && !"drawable".equals(resourceType)) {
                resourceId = getContext().getResources().getIdentifier(name, "drawable", getContext().getPackageName());
            }
            if (resourceId != 0) return AppCompatResources.getDrawable(getContext(), resourceId);
            if (resourcesManager != null && resourcesManager.h(name) == ProjectResourceBean.PROJECT_RES_TYPE_RESOURCE) {
                String path = resourcesManager.f(name);
                if (path != null && new File(path).isFile()) {
                    if (path.endsWith(".xml")) {
                        AppCompatImageView temporary = new AppCompatImageView(getContext());
                        VectorDrawableLoader loader = new VectorDrawableLoader();
                        loader.setImageVectorFromFile(temporary, loader.getVectorFullPath(sc_id, name));
                        return temporary.getDrawable();
                    }
                    Bitmap bitmap = BitmapFactory.decodeFile(path);
                    if (bitmap != null) return new BitmapDrawable(getResources(), bitmap);
                }
            }
        } catch (Exception e) {
            Log.e("ViewPane", "Unable to preview Material button icon: " + value, e);
        }
        return null;
    }

    private String extractAttrValue(String line, String attribute) {
        Matcher matcher = Pattern.compile("=\"([^\"]*)\"").matcher(line);
        return matcher.find() ? matcher.group(1) : "";
    }

    @NonNull
    @Override
    public String toString() {
        return getClass().getName() + "@" + Integer.toHexString(hashCode());
    }

    private record ViewInfo(Rect rect, View view, int index, int depth) {
    }
}
