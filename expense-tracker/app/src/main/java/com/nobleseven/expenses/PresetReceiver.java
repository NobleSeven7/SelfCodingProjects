package com.nobleseven.expenses;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Runs when C1, KFC or Fuel is tapped on our notification. */
public class PresetReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        long id = i.getLongExtra("id", 0);
        Db.Entry e = Db.get(c).find(id);
        if (e != null) {
            e.category = i.getStringExtra("category");
            Db.get(c).save(e);
        }
        c.getSystemService(NotificationManager.class).cancel((int) id);
    }
}
