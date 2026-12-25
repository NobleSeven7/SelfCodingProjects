package com.nobleseven.expenses;

import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.NotificationManager;
import android.os.Build;
import android.text.InputFilter;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/** The panels that slide up over the home screen. Only one is open at a time. */
class Sheets {
    private static final int WORDS = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES;
    private final MainActivity a;
    private final Db db;
    private final Ui ui;
    private Dialog open;
    private ScrollView scroll;

    Sheets(MainActivity a, Db db, Ui ui) {
        this.a = a;
        this.db = db;
        this.ui = ui;
    }

    /** Opens an empty panel with a title, and returns the box to fill. */
    private LinearLayout sheet(String title) {
        LinearLayout box = ui.column();
        box.setPadding(ui.dp(20), ui.dp(12), ui.dp(20), ui.dp(20));
        box.setClipToPadding(false);
        if (Build.VERSION.SDK_INT >= 28) box.setAccessibilityPaneTitle(title);
        LinearLayout header = ui.row();
        header.addView(ui.heading(title), Ui.stretch());
        header.addView(ui.iconButton(R.drawable.ic_close, "Close", ui.color(R.color.ink), v -> close()));
        box.addView(header, ui.toEdge());

        // Going from one panel to the next swaps what is inside, so nothing slides away and back.
        if (open != null && open.isShowing()) {
            a.getSystemService(InputMethodManager.class).hideSoftInputFromWindow(scroll.getWindowToken(), 0);
            scroll.removeAllViews();
            scroll.addView(box);
            scroll.scrollTo(0, 0);
            ui.fadeIn(box);
            return box;
        }
        scroll = new ScrollView(a);
        scroll.setBackground(ui.shape(ui.color(R.color.sheet), 28));
        scroll.setClipToOutline(true);
        scroll.addView(box);

        open = new Dialog(a, R.style.BottomSheet);
        open.setContentView(scroll);
        Window w = open.getWindow();
        w.setGravity(Gravity.BOTTOM);
        w.setLayout(-1, -2);
        w.getDecorView().setPadding(ui.dp(8), ui.dp(24), ui.dp(8), ui.dp(8));
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE | WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
        open.show();
        return box;
    }

    void close() {
        if (open != null) open.dismiss();
        open = null;
    }

    void menu() {
        LinearLayout box = sheet("Menu");
        box.addView(ui.menuItem(R.drawable.ic_day_off, "Days off", "Holidays, when C1 adds nothing", v -> daysOff()));
        box.addView(ui.menuItem(R.drawable.ic_edit, "Edit budget", "Your income and what each line gets", v -> budget()));
        box.addView(ui.menuItem(R.drawable.cat_other, "My categories", "Add, rename or remove your own", v -> categories()));
        box.addView(ui.menuItem(R.drawable.ic_wallet, "My own accounts", "Transfers to these aren't counted", v -> ownAccounts()));
        box.addView(ui.menuItem(R.drawable.ic_alerts, "Recent bank alerts", "What came in and how it was read", v -> alerts()));
        box.addView(ui.menuItem(R.drawable.ic_appearance, "Light or dark", db.appearance(), v -> appearance()));
    }

    private void appearance() {
        LinearLayout box = sheet("Light or dark");
        String[] choices = {"Light", "Dark", "Same as phone"};
        int[] icons = {R.drawable.ic_light, R.drawable.ic_dark, R.drawable.ic_phone};
        for (int i = 0; i < choices.length; i++) {
            String choice = choices[i];
            box.addView(ui.menuItem(icons[i], choice, choice.equals(db.appearance()) ? "In use" : "", v -> {
                db.setAppearance(choice);
                close();
                a.recreate();
            }));
        }
    }

    // ---- One payment ----

    void newPayment() {
        Db.Entry e = new Db.Entry();
        e.time = System.currentTimeMillis();
        payment(e);
    }

    /** Used for answering, adding and correcting. Tapping a category saves. */
    void payment(Db.Entry e) {
        boolean fromBank = !e.raw.isEmpty();
        LinearLayout box = sheet(e.id == 0 ? "Add expense" : MainActivity.title(e));

        if (fromBank) {
            TextView raw = ui.small(e.raw);
            raw.setPadding(ui.dp(14), ui.dp(10), ui.dp(14), ui.dp(10));
            raw.setBackground(ui.shape(ui.color(R.color.page), 12));
            box.addView(raw, ui.topMargin(4));
        }

        LinearLayout details = ui.column();
        EditText amount = ui.field(details, "Amount in rupees", e.paisa == 0 ? "" : MainActivity.plain(e.paisa), Ui.MONEY);
        EditText place = ui.field(details, "Place", e.place, WORDS);
        long[] time = {e.time};
        TextView date = ui.secondary("Date: " + MainActivity.dayName(e.date()), null);
        date.setOnClickListener(v -> {
            LocalDate shown = Instant.ofEpochMilli(time[0]).atZone(ZoneId.systemDefault()).toLocalDate();
            DatePickerDialog picker = pickDay("Date of the payment", shown, chosen -> {
                time[0] = chosen.atTime(LocalTime.NOON).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
                date.setText("Date: " + MainActivity.dayName(chosen));
            });
            picker.getDatePicker().setMaxDate(System.currentTimeMillis());
        });
        details.addView(date);

        // The bank already told us the amount and place, so those stay folded away.
        if (fromBank && e.paisa > 0) {
            details.setVisibility(View.GONE);
            TextView change = ui.text("Change amount, place or date", 15, ui.color(R.color.c1), Ui.BOLD);
            change.setGravity(Gravity.CENTER_VERTICAL);
            change.setMinHeight(ui.dp(48));
            ui.tappable(change, 0, 12, v -> {
                details.setVisibility(View.VISIBLE);
                ui.fadeIn(details);
                change.setVisibility(View.GONE);
            });
            box.addView(change);
        }
        box.addView(details);
        EditText note = ui.field(box, "What I got (optional)", e.note, WORDS);

        box.addView(ui.text("Tap a category to save", 15, ui.color(R.color.ink), Ui.BOLD), ui.topMargin(18));
        // Checks the amount and copies what was typed into the payment, then goes on.
        Consumer<Runnable> withDetails = next -> {
            long paisa = Alert.toPaisa(amount.getText().toString());
            if (paisa <= 0) {
                details.setVisibility(View.VISIBLE);
                amount.setError("Enter an amount above 0");
                amount.requestFocus();
                return;
            }
            e.paisa = paisa;
            e.place = place.getText().toString().trim();
            e.note = note.getText().toString().trim();
            e.time = time[0];
            next.run();
        };
        List<View> tiles = new ArrayList<>();
        List<String> names = new ArrayList<>(Arrays.asList(Alert.C1, Alert.KFC, Alert.FUEL, Alert.SUBSCRIPTIONS, Alert.GYM, Alert.OTHER));
        names.addAll(db.myCategories());
        for (String name : names)
            tiles.add(categoryTile(ui.badge(name), name, name.equals(e.category), v -> withDetails.accept(() -> finish(e, name))));
        View plus = ui.icon(R.drawable.ic_add, ui.color(R.color.ink), 40);
        plus.setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(8));
        tiles.add(categoryTile(plus, "New", false, v -> withDetails.accept(() -> category(null, e))));
        while (tiles.size() % 3 != 0) tiles.add(new View(a));
        for (int i = 0; i < tiles.size(); i += 3) {
            LinearLayout line = ui.row();
            for (int k = i; k < i + 3; k++) {
                LinearLayout.LayoutParams p = Ui.stretch();
                if (k > i) p.setMarginStart(ui.dp(8));
                line.addView(tiles.get(k), p);
            }
            box.addView(line, ui.topMargin(8));
        }

        if (fromBank) {
            LinearLayout.LayoutParams gap = ui.topMargin(14);
            box.addView(ui.menuItem(R.drawable.ic_transfer, "Transfer to my own account", "Moves money, so it isn't counted", v -> {
                String name = place.getText().toString().trim();
                finish(e, Alert.TRANSFER);
                if (!name.isEmpty()) remember(name);
            }), gap);
            box.addView(ui.menuItem(R.drawable.ic_block, "Not an expense", "Takes it out of your totals", v -> finish(e, Alert.IGNORED)));
        } else if (e.id != 0) {
            box.addView(ui.menuItem(R.drawable.ic_delete, "Delete", "Removes this payment", v -> {
                close();
                db.delete(e);
                a.message("Payment deleted", () -> {
                    e.id = 0;
                    db.save(e);
                });
            }), ui.topMargin(14));
        }
    }

    private View categoryTile(View badge, String name, boolean current, View.OnClickListener onClick) {
        LinearLayout tile = ui.column();
        tile.setGravity(Gravity.CENTER);
        tile.setPadding(ui.dp(2), ui.dp(12), ui.dp(2), ui.dp(10));
        tile.addView(badge);
        TextView label = ui.text(name, 14, ui.color(R.color.ink), Ui.BOLD);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(1);
        label.setAutoSizeTextTypeUniformWithConfiguration(9, 14, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        LinearLayout.LayoutParams p = ui.topMargin(6);
        p.height = Math.round(20 * a.getResources().getDisplayMetrics().scaledDensity);
        tile.addView(label, p);
        ui.tappable(tile, ui.color(current ? R.color.track : R.color.page), 16, onClick);
        tile.setContentDescription(name.equals("New") ? "New category" : name + (current ? ", chosen now" : ""));
        return tile;
    }

    private void finish(Db.Entry e, String category) {
        Db.Entry before = e.id == 0 ? null : db.find(e.id);
        e.category = category;
        close();
        db.save(e);
        String done = category.equals(Alert.IGNORED) ? "Not counted as an expense"
                : category.equals(Alert.TRANSFER) ? "Not counted, it's a transfer"
                : MainActivity.money(e.paisa) + " saved to " + category;
        a.message(done, () -> {
            if (before == null) db.delete(e);
            else db.save(before);
        });
        a.getSystemService(NotificationManager.class).cancel((int) e.id);
    }

    /** A payment in a list. Tapping it opens it. */
    View paymentRow(Db.Entry e, String about) {
        LinearLayout row = ui.row();
        row.setPadding(0, ui.dp(8), 0, ui.dp(8));
        row.addView(ui.badge(e.category));
        LinearLayout words = ui.column();
        words.setPadding(ui.dp(14), 0, ui.dp(8), 0);
        words.addView(ui.text(e.place.isEmpty() ? e.source : e.place, 16, ui.color(R.color.ink), Ui.BOLD));
        words.addView(ui.small(about));
        row.addView(words, Ui.stretch());
        row.addView(ui.text(e.paisa == 0 ? "No amount" : MainActivity.money(e.paisa), 16, ui.color(R.color.ink), Ui.BOLD));
        ui.tappable(row, 0, 14, v -> payment(e));
        return row;
    }

    // ---- My own categories ----

    private void categories() {
        LinearLayout box = sheet("My categories");
        List<String> mine = db.myCategories();
        box.addView(ui.body(mine.isEmpty() ? "Add a category for anything the usual ones don't cover, such as a trip or clothes."
                : "Tap one to rename it, change its limit or remove it."));
        for (String name : mine) {
            LinearLayout row = ui.row();
            row.setPadding(0, ui.dp(8), 0, ui.dp(8));
            row.addView(ui.badge(name));
            LinearLayout words = ui.column();
            words.setPadding(ui.dp(14), 0, 0, 0);
            words.addView(ui.text(name, 16, ui.color(R.color.ink), Ui.BOLD));
            words.addView(ui.small(db.budget(name) == 0 ? "No limit" : MainActivity.money(db.budget(name)) + " a month"));
            row.addView(words, Ui.stretch());
            row.addView(ui.icon(R.drawable.ic_right, ui.color(R.color.grey), 24));
            ui.tappable(row, 0, 14, v -> category(name, null));
            box.addView(row, ui.topMargin(4));
        }
        box.addView(ui.primary("Add category", v -> category(null, null)), ui.topMargin(18));
    }

    /** Adds a category (old is null) or changes one. If a payment is waiting for it, saves that too. */
    private void category(String old, Db.Entry payment) {
        LinearLayout box = sheet(old == null ? "New category" : old);
        EditText name = ui.field(box, "Name", old == null ? "" : old, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(20)});
        long budget = old == null ? 0 : db.budget(old);
        EditText limit = ui.field(box, "Limit a month (optional)", budget == 0 ? "" : MainActivity.plain(budget), Ui.MONEY);
        box.addView(ui.small("Without a limit, it comes out of your spare money."), ui.topMargin(6));
        box.addView(ui.primary(payment != null ? "Add and save payment" : old == null ? "Add category" : "Save category", v -> {
            String typed = name.getText().toString().trim();
            List<String> others = db.myCategories();
            others.remove(old);
            String problem = Budget.nameProblem(typed, others);
            if (problem != null) {
                name.setError(problem);
                name.requestFocus();
                return;
            }
            db.saveCategory(old, typed, Alert.toPaisa(limit.getText().toString()));
            if (payment != null) finish(payment, typed);
            else {
                a.refresh();
                categories();
            }
        }), ui.topMargin(18));
        if (old != null) box.addView(ui.menuItem(R.drawable.ic_delete, "Remove category", "Its payments move to Other", v -> removeCategory(old)), ui.topMargin(10));
    }

    private void removeCategory(String name) {
        LinearLayout box = sheet("Remove " + name + "?");
        box.addView(ui.body("Its payments move to Other. This can't be undone."));
        box.addView(ui.primary("Remove " + name, v -> {
            db.removeCategory(name);
            a.refresh();
            categories();
        }), ui.topMargin(18));
        box.addView(ui.secondary("Keep it", v -> category(name, null)));
    }

    // ---- Settings ----

    private void remember(String name) {
        LinearLayout box = sheet("Always skip " + name + "?");
        box.addView(ui.body("Say yes only if this is your own account. Payments to it will never be counted or asked about."));
        box.addView(ui.primary("Yes, it's mine", v -> {
            String own = db.ownAccounts();
            db.setOwnAccounts(own.isEmpty() ? name : own + ", " + name);
            close();
        }), ui.topMargin(18));
        box.addView(ui.secondary("Just this once", v -> close()));
    }

    private void ownAccounts() {
        LinearLayout box = sheet("My own accounts");
        box.addView(ui.body("Payments to these are skipped as transfers. Enter the last 4 digits of each account, "
                + "or the name shown in the alert, with commas between them."));
        EditText own = ui.field(box, "Accounts, for example 1234, 5678", db.ownAccounts(), InputType.TYPE_CLASS_TEXT);
        box.addView(ui.primary("Save accounts", v -> {
            db.setOwnAccounts(own.getText().toString());
            close();
            a.message("Accounts saved", null);
        }), ui.topMargin(18));
    }

    void budget() {
        LinearLayout box = sheet("Edit budget");
        box.addView(ui.body("Rupees a month, except C1 per day. What's left of your income is spare for Other."));
        Map<String, EditText> fields = new LinkedHashMap<>();
        LinearLayout line = null;
        for (String name : db.budgetNames()) {
            if (fields.size() % 2 == 0) {
                line = ui.row();
                box.addView(line);
            }
            LinearLayout cell = ui.column();
            if (fields.size() % 2 == 1) cell.setPadding(ui.dp(5), 0, 0, 0);
            else cell.setPadding(0, 0, ui.dp(5), 0);
            fields.put(name, ui.field(cell, name, MainActivity.plain(db.budget(name)), Ui.MONEY));
            line.addView(cell, Ui.stretch());
        }
        if (fields.size() % 2 == 1) line.addView(new View(a), Ui.stretch());
        box.addView(ui.primary("Save budget", v -> {
            for (String name : fields.keySet()) {
                String typed = fields.get(name).getText().toString().trim();
                if (!typed.isEmpty()) db.setBudget(name, Alert.toPaisa(typed));
            }
            close();
            a.refresh();
            a.message("Budget saved", null);
        }), ui.topMargin(20));
    }

    /** Holidays and breaks, when C1 adds nothing. */
    private void daysOff() {
        LocalDate today = LocalDate.now(), monthStart = today.withDayOfMonth(1);
        Set<String> off = db.daysOff();
        StringBuilder list = new StringBuilder();
        for (String day : off) {
            LocalDate d = LocalDate.parse(day);
            if (!d.isBefore(monthStart)) list.append(list.length() == 0 ? "" : ", ").append(MainActivity.DAY.format(d));
        }
        LinearLayout box = sheet("Days off");
        box.addView(ui.body("C1 adds nothing on these days. Fridays and weekends are already left out."));
        box.addView(ui.text(list.length() == 0 ? "No days off from this month on." : list.toString(), 16,
                ui.color(R.color.ink), Ui.BOLD), ui.topMargin(14));
        box.addView(ui.primary("Add days off", v -> pickDay("First day off", today, first ->
                pickDay("Last day off", first, last -> {
                    for (LocalDate x = first; !x.isAfter(last); x = x.plusDays(1))
                        if (Rules.isC1Day(x, off)) off.add(x.toString());
                    saveDaysOff(off);
                }))), ui.topMargin(18));
        if (list.length() > 0) box.addView(ui.secondary("Remove these days off", v -> {
            // Earlier months stay as they were.
            off.removeIf(x -> !LocalDate.parse(x).isBefore(monthStart));
            saveDaysOff(off);
        }));
    }

    private void saveDaysOff(Set<String> off) {
        db.setDaysOff(off);
        a.refresh();
        daysOff();
    }

    private DatePickerDialog pickDay(String title, LocalDate start, Consumer<LocalDate> then) {
        DatePickerDialog picker = new DatePickerDialog(a, (p, y, m, day) -> then.accept(LocalDate.of(y, m + 1, day)),
                start.getYear(), start.getMonthValue() - 1, start.getDayOfMonth());
        picker.setMessage(title);
        picker.show();
        return picker;
    }

    // ---- Bank alerts ----

    /** Every bank alert seen and how it was read, so that nothing is skipped without a trace. */
    private void alerts() {
        LinearLayout box = sheet("Recent bank alerts");
        List<Db.Entry> alerts = db.alerts();
        box.addView(ui.body(alerts.isEmpty() ? "No bank alerts yet. They appear here as soon as one comes in."
                : "Tap one if it was read wrongly."));
        box.addView(ui.secondary("Test with a pasted alert", v -> pasteAlert()));
        for (Db.Entry e : alerts.subList(0, Math.min(50, alerts.size()))) {
            String status = e.category.equals(Alert.ASK) ? "Needs your answer"
                    : e.category.equals(Alert.IGNORED) ? "Not an expense" : e.category;
            box.addView(paymentRow(e, status + ", " + MainActivity.dayName(e.date())), ui.topMargin(10));
            TextView raw = ui.small(e.source + ": " + e.raw);
            raw.setPadding(ui.dp(54), 0, 0, 0);
            box.addView(raw);
        }
    }

    private void pasteAlert() {
        LinearLayout box = sheet("Test with a pasted alert");
        EditText text = ui.field(box, "Alert text", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        for (String bank : new String[]{"Askari", "Easypaisa", "SadaPay"})
            box.addView(ui.secondary("Read as " + bank, v -> {
                String pasted = text.getText().toString().trim();
                if (pasted.isEmpty()) {
                    text.setError("Paste an alert first");
                    return;
                }
                close();
                Db.Entry e = AlertListener.handle(a, bank, "pasted", pasted, System.currentTimeMillis());
                String result = e == null ? "Skipped: a login code, or already recorded"
                        : e.category.equals(Alert.ASK) ? "Read as " + MainActivity.title(e) + ". Now choose what it was."
                        : "Read as " + MainActivity.title(e) + ". Marked " + e.category + ".";
                a.message(result, null);
            }));
    }
}
