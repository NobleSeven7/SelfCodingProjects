package com.nobleseven.expenses;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.provider.Telephony;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;

/** Android calls this for every notification. Only the three banks are looked at. */
public class AlertListener extends NotificationListenerService {

    @Override public void onListenerConnected() {
        // Catch up on bank alerts that are still showing from before we were running.
        for (StatusBarNotification n : getActiveNotifications()) onNotificationPosted(n);
    }

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        Notification n = sbn.getNotification();
        if (n == null || (n.flags & Notification.FLAG_GROUP_SUMMARY) != 0) return;
        Bundle x = n.extras;
        CharSequence title = x.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence text = x.getCharSequence(Notification.EXTRA_BIG_TEXT);
        if (text == null) text = x.getCharSequence(Notification.EXTRA_TEXT);
        String all = ((title == null ? "" : title) + "\n" + (text == null ? "" : text)).trim();

        String app = sbn.getPackageName();
        String source = bankIn(app);
        if (source == null && app.equals(Telephony.Sms.getDefaultSmsPackage(this))) source = bankIn(all);
        if (source != null) handle(this, source, app, all, sbn.getPostTime());
    }

    private static String bankIn(String s) {
        s = s.toLowerCase();
        if (s.contains("askari")) return "Askari";
        if (s.contains("sadapay")) return "SadaPay";
        if (s.contains("easypaisa") || s.contains("telenor.phoenix")) return "Easypaisa";
        return null;
    }

    /** Stores one alert, and asks about it if needed. Returns what was stored, or null. */
    static Db.Entry handle(Context c, String source, String app, String text, long time) {
        Db db = Db.get(c);
        Alert a = Alert.read(source, text, db.ownAccounts());
        if (a == null) return null;
        Db.Entry e = new Db.Entry();
        e.time = time;
        e.paisa = a.paisa;
        e.place = a.place;
        e.category = a.category;
        e.source = source;
        e.raw = text;
        e.app = app;
        if (db.isRepeat(e)) return null;
        db.save(e);
        if (e.category.equals(Alert.ASK)) ask(c, e);
        return e;
    }

    private static void ask(Context c, Db.Entry e) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("ask", "New payments", NotificationManager.IMPORTANCE_HIGH));
        int id = (int) e.id;
        Intent open = new Intent(c, MainActivity.class).putExtra("id", e.id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT;
        Notification.Builder b = new Notification.Builder(c, "ask")
                .setSmallIcon(R.drawable.ic_stat)
                .setColor(c.getColor(R.color.hero))
                .setContentTitle(MainActivity.title(e))
                .setContentText("What was this? Tap for more choices or a note.")
                .setContentIntent(PendingIntent.getActivity(c, id, open, flags))
                .setAutoCancel(true);
        // Android shows at most three buttons. They need an amount to be useful.
        if (e.paisa > 0) {
            String[] presets = {Alert.C1, Alert.KFC, Alert.FUEL};
            for (int i = 0; i < presets.length; i++) {
                Intent pick = new Intent(c, PresetReceiver.class).putExtra("id", e.id).putExtra("category", presets[i]);
                b.addAction(new Notification.Action.Builder(null, presets[i],
                        PendingIntent.getBroadcast(c, id * 3 + i, pick, flags)).build());
            }
        }
        nm.notify(id, b.build());
    }
}
