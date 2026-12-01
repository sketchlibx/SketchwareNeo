package mod.jbk.util;

import android.content.Context;
import android.view.ViewGroup;

import androidx.annotation.Nullable;

import a.a.a.FB;
import a.a.a.Rs;
import a.a.a.Ts;
import a.a.a.kq;
import mod.hey.studios.moreblock.ReturnMoreblockManager;

public class BlockUtil {
    public static void loadMoreblockPreview(ViewGroup blockArea, String spec) {
        var moreblock = new Rs(blockArea.getContext(), 0, ReturnMoreblockManager.getMbName(spec), ReturnMoreblockManager.getMoreblockType(spec), "definedFunc");
        blockArea.addView(moreblock);

        loadPreviewBlockVariables(blockArea, moreblock, spec);
        moreblock.k();
    }

    /**
     * Loads the Variable Blocks of a Block that's for preview only.
     */
    public static void loadPreviewBlockVariables(ViewGroup blockArea, Rs previewBlock, String spec) {
        int id = 0;
        for (var specPart : FB.c(spec)) {
            if (specPart == null || specPart.isEmpty() || specPart.charAt(0) != '%') {
                continue;
            }

            var variable = getVariableBlock(blockArea.getContext(), id + 1, specPart, "getVar");
            if (variable != null) {
                blockArea.addView(variable);
                previewBlock.a((Ts) previewBlock.V.get(id), variable);
                id++;
            }
        }
    }

    /**
     * @param opCode Block op code like <code>"getArg"</code> (used in Events' heading/start Block)
     *               or <code>"getVar"</code> (type of Blocks in the Palette)
     * @return The Variable Block that's part of for example a MoreBlock or an Event,
     * or <code>null</code> if its spec wasn't recognized.
     */
    @Nullable
    public static Rs getVariableBlock(Context context, int id, String spec, String opCode) {
        if (context == null || spec == null || spec.length() < 2 || spec.charAt(0) != '%') return null;
        char type = spec.charAt(1);
        return switch (type) {
            case 'b', 'd', 's' -> {
                if (spec.length() <= 3) yield null;
                String label = spec.substring(3).trim();
                if (label.isEmpty()) yield null;
                yield new Rs(context, id, label, Character.toString(type), opCode);
            }
            case 'm' -> {
                int firstDot = spec.indexOf('.');
                int lastDot = spec.lastIndexOf('.');
                if (firstDot < 2 || lastDot <= firstDot + 1 || lastDot >= spec.length() - 1) yield null;
                String specLast = spec.substring(lastDot + 1).trim();
                String specFirst = spec.substring(firstDot + 1, lastDot).trim();
                if (specLast.isEmpty() || specFirst.isEmpty()) yield null;
                yield new Rs(context, id, specLast, kq.a(specFirst), kq.b(specFirst), opCode);
            }
            default -> null;
        };
    }
}
