package com.offscreen.app;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** أزرار (أكمل / أوقف) داخل الإشعار. */
public class ActionReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        Store s = new Store(c);
        s.pause("stop".equals(i.getAction()));
        c.getSystemService(NotificationManager.class).cancel(GuardService.PROMPT_ID);
        if (GuardService.instance != null) GuardService.instance.refresh();
    }
}
