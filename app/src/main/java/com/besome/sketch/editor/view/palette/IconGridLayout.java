package com.besome.sketch.editor.view.palette;

import android.content.Context;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import com.besome.sketch.beans.ViewBean;

import pro.sketchware.R;

public class IconGridLayout extends IconBase {

    public IconGridLayout(Context context) {
        super(context);
        setWidgetImage(R.drawable.ic_mtrl_grid);
        setWidgetName("GridLayout");
    }

    @Override
    public ViewBean getBean() {
        ViewBean viewBean = new ViewBean();
        viewBean.type = ViewBean.VIEW_TYPE_LAYOUT_LINEAR;
        viewBean.layout.orientation = LinearLayout.HORIZONTAL;
        viewBean.layout.width = ViewGroup.LayoutParams.MATCH_PARENT;
        viewBean.layout.paddingLeft = 8;
        viewBean.layout.paddingTop = 8;
        viewBean.layout.paddingRight = 8;
        viewBean.layout.paddingBottom = 8;
        viewBean.convert = "GridLayout";
        viewBean.inject = "android:columnCount=\"2\"";
        return viewBean;
    }
}
