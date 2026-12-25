package com.nobleseven.expenses;

import android.Manifest;
import android.app.Activity;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** The home screen. It is rebuilt from the database whenever something changes. */
public class MainActivity extends Activity {
    static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);
    private static final String[] TABS = {"Budget", "Payments", "Places"};
    private static final String[] CATEGORIES =
            {Alert.FUEL, Alert.C1, Alert.KFC, Alert.SUBSCRIPTIONS, Alert.GYM, Alert.OTHER};

    private Db db;
    private Ui ui;
    private Sheets sheets;
    private LinearLayout page, messageBar;
    private final Runnable hideMessage = this::hideMessage;
    private YearMonth month = YearMonth.now();
    private int tab = 0;
    private boolean showSubscriptions = false;

    /** Uses the light or dark colours chosen in the menu, whatever the phone is set to. */
    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        String choice = Db.get(base).appearance();
        if (choice.equals("Same as phone")) return;
        Configuration c = new Configuration();
        c.uiMode = choice.equals("Dark") ? Configuration.UI_MODE_NIGHT_YES : Configuration.UI_MODE_NIGHT_NO;
        applyOverrideConfiguration(c);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        db = Db.get(this);
        ui = new Ui(this);
        sheets = new Sheets(this, db, ui);

        LinearLayout screen = ui.column();
        ScrollView scroll = new ScrollView(this);
        page = ui.column();
        page.setPadding(0, 0, 0, ui.dp(20));
        scroll.addView(page);
        screen.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout bottom = ui.column();
        bottom.setPadding(ui.dp(20), 0, ui.dp(20), ui.dp(12));
        messageBar = ui.row();
        messageBar.setPadding(ui.dp(18), ui.dp(4), ui.dp(6), ui.dp(4));
        messageBar.setMinimumHeight(ui.dp(56));
        messageBar.setBackground(ui.shape(ui.color(R.color.hero), 16));
        messageBar.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        messageBar.setVisibility(View.GONE);
        bottom.addView(messageBar, ui.topMargin(10));
        bottom.addView(ui.primary("Add expense", v -> sheets.newPayment()));
        screen.addView(bottom);
        screen.setBackgroundColor(ui.color(R.color.page));
        setContentView(screen);
        getWindow().setNavigationBarColor(ui.color(R.color.page));
        boolean dark = (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        if (!dark) screen.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);

        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        if (state == null) openFromNotification(getIntent());
    }

    @Override protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        openFromNotification(i);
    }

    private void openFromNotification(Intent i) {
        Db.Entry e = db.find(i.getLongExtra("id", 0));
        if (e != null) sheets.payment(e);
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

    @Override protected void onDestroy() {
        super.onDestroy();
        sheets.close();
    }

    /** Says what just happened, above the Add button. undo can be null. */
    void message(String text, Runnable undo) {
        messageBar.removeCallbacks(hideMessage);
        messageBar.animate().cancel();
        messageBar.removeAllViews();
        messageBar.addView(ui.text(text, 15, 0xFFFFFFFF, Ui.BOLD), Ui.stretch());
        if (undo != null) {
            TextView button = ui.button("Undo", 0xFFFFC94D, 0, v -> {
                hideMessage();
                undo.run();
            });
            messageBar.addView(button, new LinearLayout.LayoutParams(-2, -2));
        }
        if (messageBar.getVisibility() != View.VISIBLE) {
            messageBar.setVisibility(View.VISIBLE);
            messageBar.setAlpha(0);
            messageBar.setTranslationY(ui.dp(16));
        }
        messageBar.animate().alpha(1).translationY(0).setDuration(250).setInterpolator(ui.easeOut);
        messageBar.postDelayed(hideMessage, 7000);
    }

    private void hideMessage() {
        messageBar.removeCallbacks(hideMessage);
        messageBar.animate().alpha(0).setDuration(150).setInterpolator(ui.easeOut)
                .withEndAction(() -> messageBar.setVisibility(View.GONE));
    }

    void refresh() {
        page.removeAllViews();
        showWeek(LocalDate.now());
        if (!canReadNotifications()) showAccessOff();
        showWaiting();
        showMonth();
    }

    // ---- The top panel: C1 and KFC this week ----

    private void showWeek(LocalDate today) {
        LocalDate start = Rules.c1Start(today, db.installed()), tomorrow = today.plusDays(1);
        Set<String> off = db.daysOff();
        long perDay = db.budget(Budget.C1_DAY), added = Rules.isC1Day(today, off) ? perDay : 0;
        long left = Rules.c1Left(today, start, perDay, off, db.total(Alert.C1, start, tomorrow));
        long carried = left + db.total(Alert.C1, today, tomorrow) - added;

        int blue = ui.color(left < 0 ? R.color.hero_over : R.color.hero), white = 0xFFFFFFFF, soft = 0xFFDCE4FB;
        getWindow().setStatusBarColor(blue);
        LinearLayout panel = ui.column();
        panel.setPadding(ui.dp(20), ui.dp(4), ui.dp(20), ui.dp(20));
        GradientDrawable shape = ui.shape(blue, 0);
        float r = ui.dp(28);
        shape.setCornerRadii(new float[]{0, 0, 0, 0, r, r, r, r});
        panel.setBackground(shape);
        page.addView(panel);

        LinearLayout top = ui.row();
        top.addView(ui.text("C1 today", 17, white, Ui.BOLD), Ui.stretch());
        top.addView(ui.iconButton(R.drawable.ic_more, "Menu", white, v -> sheets.menu()));
        panel.setClipToPadding(false);
        panel.addView(top, ui.toEdge());

        TextView number = ui.text(money(Math.abs(left)) + (left < 0 ? " over" : " left"), 46, white, Ui.DISPLAY);
        number.setMaxLines(1);
        number.setAutoSizeTextTypeUniformWithConfiguration(24, 46, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        panel.addView(number, new LinearLayout.LayoutParams(-1, ui.dp(58)));
        String carry = carried == 0 ? "" : carried < 0 ? money(-carried) + " overspent earlier" : money(carried) + " carried over";
        String now = added > 0 ? money(added) + " added today" : "Nothing added today";
        panel.addView(ui.text(carry.isEmpty() ? now : now + ", " + carry, 15, soft, Ui.REGULAR));

        LocalDate friday = Rules.thisFriday(today);
        Set<LocalDate> kfcDays = new HashSet<>();
        for (Db.Entry e : db.expenses(LocalDate.of(2000, 1, 1), tomorrow))
            if (e.category.equals(Alert.KFC)) kfcDays.add(e.date());
        WeekView week = new WeekView(ui);
        week.monday = friday.minusDays(4);
        week.today = today;
        week.perDay = perDay;
        for (int i = 0; i < 7; i++) {
            LocalDate d = week.monday.plusDays(i);
            week.spent[i] = db.total(Alert.C1, d, d.plusDays(1));
            week.adds[i] = Rules.isC1Day(d, off);
            week.kfc[i] = kfcDays.contains(d);
        }
        week.describe();
        panel.addView(week, ui.topMargin(14));

        int weeks = Rules.kfcStreak(today, db.installed(), kfcDays);
        String visit = kfcDays.contains(friday) ? "This Friday's KFC is used." : "This Friday's KFC is still free.";
        String streak = !Rules.keptToFriday(friday, kfcDays) ? " You went on another day this week, so your streak is back to 0."
                : weeks == 0 ? "" : " Kept to Fridays " + (weeks == 1 ? "for 1 week." : weeks + " weeks in a row.");
        panel.addView(ui.text(visit + streak, 15, white, Ui.REGULAR), ui.topMargin(10));
    }

    // ---- Things that need me ----

    private void showAccessOff() {
        LinearLayout box = block(ui.color(R.color.ask));
        int ink = ui.color(R.color.on_ask);
        box.addView(ui.text("Bank alerts are off", 18, ink, Ui.BOLD));
        box.addView(ui.text("Turn on notification access so payments are picked up by themselves.", 15, ink, Ui.REGULAR));
        box.addView(ui.primary("Turn on", v -> startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))));
    }

    private void showWaiting() {
        List<Db.Entry> waiting = db.waiting();
        if (waiting.isEmpty()) return;
        LinearLayout box = block(ui.color(R.color.ask));
        int ink = ui.color(R.color.on_ask);
        box.addView(ui.text(waiting.size() == 1 ? "What was this?" : "What were these " + waiting.size() + "?", 18, ink, Ui.BOLD));
        for (Db.Entry e : waiting) {
            LinearLayout row = ui.row();
            row.setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(10));
            LinearLayout words = ui.column();
            words.addView(ui.text(e.place.isEmpty() ? e.source : e.place, 16, ui.color(R.color.ink), Ui.BOLD));
            words.addView(ui.small(dayName(e.date()) + ", from " + e.source));
            row.addView(words, Ui.stretch());
            row.addView(ui.text(e.paisa == 0 ? "No amount" : money(e.paisa), 16, ui.color(R.color.ink), Ui.BOLD));
            row.addView(ui.icon(R.drawable.ic_right, ui.color(R.color.grey), 24));
            ui.tappable(row, ui.color(R.color.sheet), 14, v -> sheets.payment(e));
            box.addView(row, ui.topMargin(8));
        }
    }

    private LinearLayout block(int colorValue) {
        LinearLayout box = ui.column();
        box.setPadding(ui.dp(16), ui.dp(14), ui.dp(16), ui.dp(16));
        box.setBackground(ui.shape(colorValue, 20));
        LinearLayout.LayoutParams p = ui.topMargin(14);
        p.setMargins(ui.dp(14), ui.dp(14), ui.dp(14), 0);
        page.addView(box, p);
        return box;
    }

    // ---- The month ----

    private void showMonth() {
        List<Db.Entry> list = db.expenses(month.atDay(1), month.plusMonths(1).atDay(1));
        Map<String, Long> byCategory = new HashMap<>(), byLine = new HashMap<>();
        long total = 0, mine = 0;
        for (Db.Entry e : list) {
            total += e.paisa;
            byCategory.merge(e.category, e.paisa, Long::sum);
            if (!Arrays.asList(CATEGORIES).contains(e.category)) mine += e.paisa;
            byLine.merge(Budget.lineFor(e.category, e.place), e.paisa, Long::sum);
        }

        LinearLayout box = ui.column();
        box.setPadding(ui.dp(20), ui.dp(16), ui.dp(20), 0);
        box.setClipToPadding(false);
        page.addView(box);

        LinearLayout header = ui.row();
        header.addView(ui.heading(MONTH.format(month)), Ui.stretch());
        header.addView(ui.iconButton(R.drawable.ic_left, "Previous month", ui.color(R.color.ink), v -> changeMonth(-1)));
        ImageView next = ui.iconButton(R.drawable.ic_right, "Next month", ui.color(R.color.ink), v -> changeMonth(1));
        if (!month.isBefore(YearMonth.now())) { // nothing to see in the future
            next.setEnabled(false);
            next.setAlpha(0.35f);
        }
        header.addView(next);
        box.addView(header, ui.toEdge());

        long income = db.budget(Budget.INCOME), left = income - total;
        box.addView(ui.text(rupees(Math.abs(left)) + (left < 0 ? " over" : " left"), 28,
                ui.color(left < 0 ? R.color.bad : R.color.ink), Ui.DISPLAY));
        box.addView(ui.small(rupees(total) + " spent of " + rupees(income)));
        long[] parts = new long[CATEGORIES.length];
        int[] colors = new int[CATEGORIES.length];
        for (int i = 0; i < CATEGORIES.length; i++) {
            parts[i] = byCategory.getOrDefault(CATEGORIES[i], 0L);
            colors[i] = ui.color(Ui.categoryColor(CATEGORIES[i]));
        }
        parts[parts.length - 1] += mine; // my own categories share the grey part with Other
        bar(box, 16, 10, income, parts, colors);

        LinearLayout content = ui.column();
        Runnable fill = () -> {
            content.removeAllViews();
            if (tab == 0) showBudget(content, byCategory, byLine);
            else if (tab == 1) showPayments(content, list);
            else showPlaces(content, list);
        };
        box.addView(tabs(() -> {
            fill.run();
            ui.fadeIn(content);
        }), ui.topMargin(18));
        box.addView(content, ui.topMargin(8));
        fill.run();
    }

    /** The Budget, Payments and Places switch. The light shape behind the chosen one slides across. */
    private View tabs(Runnable onChange) {
        FrameLayout switcher = new FrameLayout(this);
        switcher.setPadding(ui.dp(4), ui.dp(4), ui.dp(4), ui.dp(4));
        switcher.setBackground(ui.shape(ui.color(R.color.track), 26));
        View chosen = new View(this);
        chosen.setBackground(ui.shape(ui.color(R.color.sheet), 26));
        switcher.addView(chosen, new FrameLayout.LayoutParams(0, -1));

        LinearLayout names = ui.row();
        for (int i = 0; i < TABS.length; i++) {
            int index = i;
            TextView t = ui.button(TABS[i], ui.color(i == tab ? R.color.ink : R.color.grey), 0, v -> {
                if (index == tab) return;
                tab = index;
                for (int k = 0; k < TABS.length; k++) {
                    ((TextView) names.getChildAt(k)).setTextColor(ui.color(k == tab ? R.color.ink : R.color.grey));
                    names.getChildAt(k).setSelected(k == tab);
                }
                chosen.animate().translationX(names.getWidth() * tab / 3f).setDuration(200).setInterpolator(ui.easeOut);
                onChange.run();
            });
            t.setTextSize(15);
            t.setPadding(0, 0, 0, 0);
            t.setMinHeight(ui.dp(48));
            t.setSelected(i == tab);
            names.addView(t, Ui.stretch());
        }
        switcher.addView(names);
        // The shape is a third of the switch, which is only known once it is on the screen.
        names.addOnLayoutChangeListener((v, l, t, r, b, oldL, oldT, oldR, oldB) -> {
            if (r - l == oldR - oldL) return;
            chosen.post(() -> {
                chosen.getLayoutParams().width = (r - l) / 3;
                chosen.setTranslationX((r - l) * tab / 3f);
                chosen.requestLayout();
            });
        });
        return switcher;
    }

    private void changeMonth(int step) {
        month = month.plusMonths(step);
        refresh();
    }

    private void bar(LinearLayout box, int height, int margin, long total, long[] parts, int[] colors) {
        LinearLayout.LayoutParams p = ui.topMargin(margin);
        p.height = ui.dp(height);
        box.addView(new BarView(ui, total, parts, colors), p);
    }

    private void showBudget(LinearLayout box, Map<String, Long> byCategory, Map<String, Long> byLine) {
        long spare = db.budget(Budget.INCOME), subscriptions = 0;
        for (String name : db.budgetNames()) {
            if (!Budget.isLine(name)) continue;
            spare -= db.budget(name);
            if (Budget.isSubscription(name)) subscriptions += db.budget(name);
        }
        long planned = Math.max(0, spare);
        List<String> names = new ArrayList<>(Arrays.asList(CATEGORIES));
        for (String name : db.myCategories()) {
            names.add(names.size() - 1, name); // Other stays last
            if (db.budget(name) == 0) planned -= byCategory.getOrDefault(name, 0L); // no limit, so it uses up the spare
        }
        for (String c : names) {
            boolean group = c.equals(Alert.SUBSCRIPTIONS);
            long budget = group ? subscriptions : c.equals(Alert.OTHER) ? Math.max(0, planned) : db.budget(c);
            long spent = byCategory.getOrDefault(c, 0L), left = budget - spent;
            boolean noLimit = budget == 0 && db.myCategories().contains(c);

            LinearLayout row = ui.row();
            row.setPadding(0, ui.dp(10), 0, ui.dp(10));
            row.addView(ui.badge(c));
            LinearLayout words = ui.column();
            words.setPadding(ui.dp(14), 0, 0, 0);
            LinearLayout top = ui.row();
            top.addView(ui.text(c, 16, ui.color(R.color.ink), Ui.BOLD), Ui.stretch());
            top.addView(ui.text(noLimit ? rupees(spent) + " spent" : rupees(Math.abs(left)) + (left < 0 ? " over" : " left"), 16,
                    ui.color(left < 0 && !noLimit ? R.color.bad : R.color.ink), Ui.BOLD));
            words.addView(top);
            if (!noLimit) bar(words, 6, 6, budget, new long[]{spent}, new int[]{ui.color(Ui.categoryColor(c))});
            TextView detail = ui.small(noLimit ? "No limit, comes out of your spare" : rupees(spent) + " of " + rupees(budget)
                    + (c.equals(Alert.OTHER) ? " spare" : ""));
            words.addView(detail, ui.topMargin(5));
            row.addView(words, Ui.stretch());
            box.addView(row);
            if (!group) continue;

            // Subscriptions opens to show each one.
            LinearLayout each = ui.column();
            showEachSubscription(each, byLine);
            each.setVisibility(showSubscriptions ? View.VISIBLE : View.GONE);
            box.addView(each);
            ImageView arrow = ui.icon(R.drawable.ic_right, ui.color(R.color.grey), 24);
            arrow.setRotation(showSubscriptions ? -90 : 90);
            row.addView(arrow);
            String about = " each subscription. " + rupees(spent) + " of " + rupees(budget) + " spent.";
            ui.tappable(row, 0, 14, v -> {
                showSubscriptions = !showSubscriptions;
                arrow.animate().rotation(showSubscriptions ? -90 : 90).setDuration(200).setInterpolator(ui.easeOut);
                each.setVisibility(showSubscriptions ? View.VISIBLE : View.GONE);
                ui.fadeIn(each);
                row.setContentDescription((showSubscriptions ? "Hide" : "Show") + about);
            });
            row.setContentDescription((showSubscriptions ? "Hide" : "Show") + about);
        }
        if (spare < 0) box.addView(ui.text("Your budget adds up to " + rupees(-spare) + " more than your income.",
                14, ui.color(R.color.bad), Ui.REGULAR));
        box.addView(ui.secondary("Edit budget", v -> sheets.budget()));
    }

    private void showEachSubscription(LinearLayout box, Map<String, Long> byLine) {
        List<String> names = new ArrayList<>();
        for (String name : Budget.DEFAULTS.keySet()) if (Budget.isSubscription(name)) names.add(name);
        if (byLine.containsKey(Budget.OTHER_SUBSCRIPTIONS)) names.add(Budget.OTHER_SUBSCRIPTIONS);
        for (String name : names) {
            long budget = name.equals(Budget.OTHER_SUBSCRIPTIONS) ? 0 : db.budget(name), spent = byLine.getOrDefault(name, 0L);
            LinearLayout line = ui.row();
            line.setPadding(ui.dp(54), ui.dp(4), 0, ui.dp(4));
            line.addView(ui.body(name), Ui.stretch());
            line.addView(ui.text(rupees(spent) + " of " + rupees(budget), 15,
                    ui.color(spent > budget ? R.color.bad : R.color.grey), Ui.REGULAR));
            box.addView(line);
        }
    }

    private void showPayments(LinearLayout box, List<Db.Entry> list) {
        box.addView(ui.small(list.isEmpty()
                ? "No payments this month. They appear here when a bank alert comes in, or when you add one."
                : "Tap a payment to change or remove it."), ui.topMargin(14));
        LocalDate last = null;
        for (Db.Entry e : list) {
            if (!e.date().equals(last)) {
                last = e.date();
                box.addView(ui.text(dayName(last), 15, ui.color(R.color.ink), Ui.BOLD), ui.topMargin(16));
            }
            box.addView(sheets.paymentRow(e, e.category + (e.note.isEmpty() ? "" : ", " + e.note)));
        }
    }

    private void showPlaces(LinearLayout box, List<Db.Entry> list) {
        Map<String, Long> sums = new HashMap<>();
        Map<String, Integer> counts = new HashMap<>();
        for (Db.Entry e : list) {
            // "KFC" and "Kfc" are the same place; the newest spelling is shown.
            String place = e.place.isEmpty() ? "No place given" : e.place;
            for (String known : sums.keySet()) if (known.equalsIgnoreCase(place)) place = known;
            sums.merge(place, e.paisa, Long::sum);
            counts.merge(place, 1, Integer::sum);
        }
        List<String> names = new ArrayList<>(sums.keySet());
        names.sort((x, y) -> Long.compare(sums.get(y), sums.get(x)));
        if (names.isEmpty()) box.addView(ui.small("Places you pay will be ranked here, biggest first."), ui.topMargin(14));
        for (String name : names) {
            LinearLayout line = ui.row();
            line.addView(ui.text(name, 15, ui.color(R.color.ink), Ui.BOLD), Ui.stretch());
            line.addView(ui.text(rupees(sums.get(name)), 16, ui.color(R.color.ink), Ui.BOLD));
            box.addView(line, ui.topMargin(16));
            bar(box, 6, 6, sums.get(names.get(0)), new long[]{sums.get(name)}, new int[]{ui.color(R.color.c1)});
            box.addView(ui.small(counts.get(name) + (counts.get(name) == 1 ? " payment" : " payments")), ui.topMargin(4));
        }
    }

    // ---- Small helpers ----

    static String dayName(LocalDate d) {
        LocalDate today = LocalDate.now();
        return d.equals(today) ? "Today" : d.equals(today.minusDays(1)) ? "Yesterday" : DAY.format(d);
    }

    static String money(long paisa) {
        if (paisa < 0) return "-" + money(-paisa);
        String s = String.format(Locale.US, "Rs %,d", paisa / 100);
        return paisa % 100 == 0 ? s : s + String.format(Locale.US, ".%02d", paisa % 100);
    }

    /** Rounded to whole rupees, for totals. */
    static String rupees(long paisa) { return money(Math.round(paisa / 100.0) * 100); }

    /** The amount as a person would type it, such as 1500.50. */
    static String plain(long paisa) { return money(paisa).replace("Rs ", "").replace(",", ""); }

    static String title(Db.Entry e) {
        String amount = e.paisa == 0 ? "Payment" : money(e.paisa);
        return amount + (e.place.isEmpty() ? " from " + e.source : " to " + e.place);
    }

    private boolean canReadNotifications() {
        String on = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        return on != null && on.contains(new ComponentName(this, AlertListener.class).flattenToString());
    }
}
