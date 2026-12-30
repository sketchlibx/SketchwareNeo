package pro.sketchware.activities.editor.gradle;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class GradleSyncCancelReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        GradleManagerViewModel.cancelRunningSync();
    }
}
