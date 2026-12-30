package mod.jbk.editor.manage.library;

import android.content.Context;
import android.view.View;

import androidx.annotation.Nullable;

import com.besome.sketch.beans.ProjectLibraryBean;
import com.besome.sketch.editor.manage.library.LibraryItemView;

import pro.sketchware.R;

public class CustomVersionLibraryItemView extends LibraryItemView {

    public CustomVersionLibraryItemView(Context context) {
        super(context);
    }

    @Override
    public void setData(@Nullable ProjectLibraryBean projectLibraryBean) {
        icon.setImageResource(R.drawable.ic_mtrl_import);
        title.setText("Include custom library versions");
        description.setText("Replace a built-in library with a newer version");
        enabled.setVisibility(View.GONE);
    }
}
