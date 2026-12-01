package pro.sketchware.lib.highlighter;

import android.text.Editable;
import android.text.Spanned;
import android.text.TextWatcher;
import android.text.style.ForegroundColorSpan;
import android.widget.EditText;

import neo.sketchware.ai.ChatCodeHighlighter;

public class SimpleHighlighter {

    private final EditText editor;

    public SimpleHighlighter(EditText editor) {
        this.editor = editor;
        highlight(editor.getText());
        editor.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable editable) {
                highlight(editable);
            }
        });
    }

    private void highlight(Editable editable) {
        ForegroundColorSpan[] existing = editable.getSpans(0, editable.length(), ForegroundColorSpan.class);
        for (ForegroundColorSpan span : existing) editable.removeSpan(span);
        CharSequence highlighted = ChatCodeHighlighter.highlight(editor.getContext(), "java", editable.toString());
        if (!(highlighted instanceof Spanned)) return;
        Spanned source = (Spanned) highlighted;
        ForegroundColorSpan[] spans = source.getSpans(0, source.length(), ForegroundColorSpan.class);
        for (ForegroundColorSpan span : spans) {
            int start = source.getSpanStart(span);
            int end = source.getSpanEnd(span);
            if (start >= 0 && end > start && end <= editable.length()) {
                editable.setSpan(new ForegroundColorSpan(span.getForegroundColor()), start, end,
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
        }
    }
}
