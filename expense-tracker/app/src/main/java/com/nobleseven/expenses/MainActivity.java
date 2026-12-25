package com.nobleseven.expenses;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** The only screen. It is rebuilt from the database whenever something changes. */
public class MainActivity extends Activity {
    private static final int GREEN = 0xFF1F6F54, RED = 0xFFB3382C, INK = 0xFF17231E, GREY = 0xFF5C6B64;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM");

    private Db db;
    private LinearLayout page;
    private YearMonth month = YearMonth.now();
    private AlertDialog dialog;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        db = Db.get(this);
        ScrollView scroll = new ScrollView(this);
        page = column();
        page.setPadding(dp(16), dp(16), dp(16), dp(32));
        scroll.addView(page);
        setContentView(scroll);
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        if (state == null) openFromNotification(getIntent());
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        openFromNotification(i);
    }

    private void openFromNotification(Intent i) {
        Db.Entry e = db.find(i.getLongExtra("id", 0));
        if (e != null) edit(e);
    }

    @Override protected void onResume() {
        super.onResume();
        Db.onChange = () -> runOnUiThread(this::refresh);
        refresh();
    }

    @Override protected void onPause() {
        super.onPause();
        Db.onChange = null;
    }

    // ---- The page ----

    private void refresh() {
        page.removeAllViews();
        LocalDate today = LocalDate.now(), tomorrow = today.plusDays(1);

        if (!canReadNotifications()) {
            LinearLayout card = card();
            card.addView(text("Notification access is off", 18, RED, true));
            card.addView(text("The app can't see your bank alerts until you turn it on.", 14, GREY, false));
            card.addView(button("Turn on", v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))));
        }

        List<Db.Entry> waiting = db.waiting();
        if (!waiting.isEmpty()) {
            LinearLayout card = card();
            card.addView(text("What were these?", 18, INK, true));
            for (Db.Entry e : waiting) card.addView(row(e));
        }

        LocalDate start = Rules.c1Start(today, db.installed());
        long left = Rules.c1Left(today, start, db.total(Alert.C1, start, tomorrow));
        long spentToday = db.total(Alert.C1, today, tomorrow);
        long carried = left + spentToday - Rules.C1_PER_DAY;
        LinearLayout c1 = card();
        c1.addView(text("C1 today", 14, GREY, false));
        c1.addView(text(money(Math.abs(left)) + (left < 0 ? " over" : " left"), 32, left < 0 ? RED : GREEN, true));
        c1.addView(text(money(Rules.C1_PER_DAY) + " a day, "
                + (carried < 0 ? money(-carried) + " overspent before today" : money(carried) + " carried over")
                + ", " + money(spentToday) + " spent today", 14, GREY, false));

        LocalDate friday = Rules.thisFriday(today);
        boolean used = false;
        for (Db.Entry e : db.expenses(friday, friday.plusDays(1))) used |= e.category.equals(Alert.KFC);
        LinearLayout kfc = card();
        kfc.addView(text("KFC, " + DAY.format(friday), 14, GREY, false));
        kfc.addView(text(used ? "Visit used" : "Visit not used", 24, used ? RED : GREEN, true));

        page.addView(button("Add an expense", v -> {
            Db.Entry e = new Db.Entry();
            e.time = System.currentTimeMillis();
            edit(e);
        }));

        showMonth();

        page.addView(button("Recent bank alerts", v -> showAlerts()));
        page.addView(button("My own accounts", v -> editOwnAccounts()));
    }

    private void showMonth() {
        LocalDate from = month.atDay(1), to = month.plusMonths(1).atDay(1);
        LinearLayout card = card();
        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.addView(arrow("‹", "Previous month", -1));
        TextView name = text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), 18, INK, true);
        name.setGravity(Gravity.CENTER);
        header.addView(name, new LinearLayout.LayoutParams(0, -2, 1));
        header.addView(arrow("›", "Next month", 1));
        card.addView(header);

        long fuel = db.total(Alert.FUEL, from, to), fuelLeft = Rules.FUEL_PER_MONTH - fuel;
        card.addView(line("Fuel", money(fuel) + " of " + money(Rules.FUEL_PER_MONTH), INK));
        ProgressBar bar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax((int) (Rules.FUEL_PER_MONTH / 100));
        bar.setProgress((int) (fuel / 100));
        bar.setProgressTintList(ColorStateList.valueOf(fuelLeft < 0 ? RED : GREEN));
        card.addView(bar);
        card.addView(text(money(Math.abs(fuelLeft)) + (fuelLeft < 0 ? " over the limit" : " left"), 14,
                fuelLeft < 0 ? RED : GREY, false));
        for (String c : new String[]{Alert.OTHER, Alert.C1, Alert.KFC, Alert.SUBSCRIPTIONS})
            card.addView(line(c, money(db.total(c, from, to)), INK));

        List<Db.Entry> list = db.expenses(from, to);
        LinearLayout entries = card();
        entries.addView(text("Expenses", 18, INK, true));
        if (list.isEmpty()) entries.addView(text("Nothing recorded this month.", 14, GREY, false));
        for (Db.Entry e : list) entries.addView(row(e));
    }

    private Button arrow(String symbol, String description, int step) {
        Button b = new Button(this, null, android.R.attr.borderlessButtonStyle);
        b.setText(symbol);
        b.setTextSize(24);
        b.setContentDescription(description);
        b.setMinWidth(dp(48));
        b.setMinimumWidth(dp(48));
        b.setOnClickListener(v -> {
            month = month.plusMonths(step);
            refresh();
        });
        return b;
    }

    /** One payment. Tapping it opens it for editing. */
    private View row(Db.Entry e) {
        LinearLayout row = column();
        row.setPadding(0, dp(10), 0, dp(10));
        row.addView(line(e.place.isEmpty() ? e.source : e.place, e.paisa == 0 ? "No amount" : money(e.paisa), INK));
        String category = e.category.equals(Alert.ASK) ? "Tap to choose" : e.category;
        row.addView(text(DAY.format(e.date()) + " · " + category + (e.note.isEmpty() ? "" : " · " + e.note), 14, GREY, false));
        row.setOnClickListener(v -> edit(e));
        return row;
    }

    // ---- Dialogs ----

    /** Used for answering, manual entry and later corrections. Tapping a preset saves. */
    private void edit(Db.Entry e) {
        LinearLayout box = column();
        box.setPadding(dp(20), dp(12), dp(20), dp(8));
        if (!e.raw.isEmpty()) box.addView(text(e.raw, 13, GREY, false));

        EditText amount = field(box, "Amount in rupees", e.paisa == 0 ? "" : money(e.paisa).substring(3).replace(",", ""),
                InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText place = field(box, "Place", e.place, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        EditText note = field(box, "Note (optional)", e.note, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);

        long[] time = {e.time};
        Button date = button("Date: " + DAY.format(e.date()), null);
        date.setOnClickListener(v -> {
            LocalDate d = java.time.Instant.ofEpochMilli(time[0]).atZone(ZoneId.systemDefault()).toLocalDate();
            DatePickerDialog picker = new DatePickerDialog(this, (p, y, m, day) -> {
                LocalDate chosen = LocalDate.of(y, m + 1, day);
                time[0] = chosen.atTime(LocalTime.NOON).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
                date.setText("Date: " + DAY.format(chosen));
            }, d.getYear(), d.getMonthValue() - 1, d.getDayOfMonth());
            picker.getDatePicker().setMaxDate(System.currentTimeMillis());
            picker.show();
        });
        box.addView(date);

        box.addView(text("Tap one to save", 14, GREY, false));
        String[][] rows = {{Alert.C1, Alert.KFC}, {Alert.FUEL, Alert.OTHER}, {Alert.SUBSCRIPTIONS}};
        for (String[] names : rows) {
            LinearLayout line = new LinearLayout(this);
            for (String name : names) line.addView(button(name, v -> {
                long paisa = Alert.toPaisa(amount.getText().toString());
                if (paisa <= 0) {
                    amount.setError("Enter the amount");
                    amount.requestFocus();
                    return;
                }
                e.paisa = paisa;
                e.place = place.getText().toString().trim();
                e.note = note.getText().toString().trim();
                e.time = time[0];
                finish(e, name);
            }), new LinearLayout.LayoutParams(0, -2, 1));
            box.addView(line);
        }

        if (!e.raw.isEmpty()) {
            box.addView(button("Transfer to my own account", v -> {
                String name = place.getText().toString().trim();
                finish(e, Alert.TRANSFER);
                if (!name.isEmpty()) offerToRemember(name);
            }));
            box.addView(button("Not an expense", v -> finish(e, Alert.IGNORED)));
        } else if (e.id != 0) {
            box.addView(button("Delete", v -> {
                dialog.dismiss();
                db.delete(e);
            }));
        }

        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        show(new AlertDialog.Builder(this).setTitle(e.id == 0 ? "Add an expense" : title(e))
                .setView(scroll).setNegativeButton("Close", null));
    }

    private void finish(Db.Entry e, String category) {
        e.category = category;
        db.save(e);
        getSystemService(NotificationManager.class).cancel((int) e.id);
        dialog.dismiss();
    }

    private void offerToRemember(String name) {
        show(new AlertDialog.Builder(this).setTitle("Always skip " + name + "?")
                .setMessage("Say yes only if this is your own account. Payments to it will never be counted or asked about.")
                .setPositiveButton("Yes, it's mine", (d, w) -> {
                    String own = db.ownAccounts();
                    db.setOwnAccounts(own.isEmpty() ? name : own + ", " + name);
                })
                .setNegativeButton("Just this once", null));
    }

    private void editOwnAccounts() {
        LinearLayout box = column();
        box.setPadding(dp(20), dp(12), dp(20), dp(8));
        box.addView(text("Payments to these are skipped as transfers. Enter the last 4 digits of each account, "
                + "or the name shown in the alert, with commas between them.", 14, GREY, false));
        EditText own = field(box, "For example: 1234, 5678", db.ownAccounts(), InputType.TYPE_CLASS_TEXT);
        show(new AlertDialog.Builder(this).setTitle("My own accounts").setView(box)
                .setPositiveButton("Save", (d, w) -> db.setOwnAccounts(own.getText().toString()))
                .setNegativeButton("Close", null));
    }

    /** Every bank alert seen and how it was read, so that nothing is skipped without a trace. */
    private void showAlerts() {
        LinearLayout box = column();
        box.setPadding(dp(20), dp(12), dp(20), dp(8));
        box.addView(button("Test with a pasted alert", v -> pasteAlert()));
        List<Db.Entry> alerts = db.alerts();
        if (alerts.isEmpty()) box.addView(text("No bank alerts seen yet.", 14, GREY, false));
        for (Db.Entry e : alerts.subList(0, Math.min(50, alerts.size()))) {
            box.addView(row(e));
            box.addView(text(e.source + ": " + e.raw, 13, GREY, false));
        }
        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        show(new AlertDialog.Builder(this).setTitle("Recent bank alerts").setView(scroll).setNegativeButton("Close", null));
    }

    private void pasteAlert() {
        LinearLayout box = column();
        box.setPadding(dp(20), dp(12), dp(20), dp(8));
        EditText text = field(box, "Paste the alert text here", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        for (String bank : new String[]{"Askari", "Easypaisa", "SadaPay"})
            box.addView(button("Read as " + bank, v -> {
                dialog.dismiss();
                Db.Entry e = AlertListener.handle(this, bank, "pasted", text.getText().toString().trim(), System.currentTimeMillis());
                String result = e == null ? "Skipped: a login code, or already recorded"
                        : e.category.equals(Alert.ASK) ? "Read as " + title(e) + ". Now choose what it was."
                        : "Read as " + title(e) + ". Marked " + e.category + ".";
                Toast.makeText(this, result, Toast.LENGTH_LONG).show();
            }));
        show(new AlertDialog.Builder(this).setTitle("Test with a pasted alert").setView(box).setNegativeButton("Close", null));
    }

    private void show(AlertDialog.Builder b) {
        if (dialog != null) dialog.dismiss();
        dialog = b.show();
    }

    // ---- Small helpers ----

    static String money(long paisa) {
        String s = String.format(java.util.Locale.US, "Rs %,d", paisa / 100);
        return paisa % 100 == 0 ? s : s + String.format(java.util.Locale.US, ".%02d", paisa % 100);
    }

    static String title(Db.Entry e) {
        String amount = e.paisa == 0 ? "Payment" : money(e.paisa);
        return amount + (e.place.isEmpty() ? " from " + e.source : " to " + e.place);
    }

    private boolean canReadNotifications() {
        String on = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        return on != null && on.contains(new ComponentName(this, AlertListener.class).flattenToString());
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private LinearLayout column() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    /** Adds a white rounded card to the page. */
    private LinearLayout card() {
        LinearLayout l = column();
        l.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable white = new GradientDrawable();
        white.setColor(0xFFFFFFFF);
        white.setCornerRadius(dp(12));
        l.setBackground(white);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = dp(12);
        page.addView(l, p);
        return l;
    }

    private TextView text(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    /** A label on the left and a value on the right. */
    private View line(String label, String value, int color) {
        LinearLayout l = new LinearLayout(this);
        l.setPadding(0, dp(4), 0, 0);
        l.addView(text(label, 16, color, false), new LinearLayout.LayoutParams(0, -2, 1));
        l.addView(text(value, 16, color, true));
        return l;
    }

    private Button button(String label, View.OnClickListener onClick) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setBackgroundTintList(ColorStateList.valueOf(0xFFD3E5DC));
        b.setOnClickListener(onClick);
        return b;
    }

    private EditText field(LinearLayout box, String hint, String value, int type) {
        EditText f = new EditText(this);
        f.setHint(hint);
        f.setInputType(type);
        f.setText(value);
        box.addView(f);
        return f;
    }
}
