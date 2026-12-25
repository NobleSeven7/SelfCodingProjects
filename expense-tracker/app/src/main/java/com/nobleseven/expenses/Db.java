package com.nobleseven.expenses;

import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** All data: one table on the phone holding every expense and every bank alert. */
class Db extends SQLiteOpenHelper {
    static class Entry {
        long id, time, paisa;
        String place = "", note = "", category = Alert.ASK, source = "Manual", raw = "", app = "";

        LocalDate date() {
            return Instant.ofEpochMilli(time).atZone(ZoneId.systemDefault()).toLocalDate();
        }
    }

    private static Db instance;
    /** Set by the open screen so that it refreshes when an alert arrives. */
    static Runnable onChange;
    private final SharedPreferences prefs;

    static synchronized Db get(Context c) {
        if (instance == null) instance = new Db(c.getApplicationContext());
        return instance;
    }

    private Db(Context c) {
        super(c, "expenses.db", null, 1);
        prefs = c.getSharedPreferences("settings", Context.MODE_PRIVATE);
        if (!prefs.contains("installed"))
            prefs.edit().putString("installed", LocalDate.now().toString()).apply();
    }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE entry (id INTEGER PRIMARY KEY AUTOINCREMENT, time INTEGER, paisa INTEGER,"
                + " place TEXT, note TEXT, category TEXT, source TEXT, raw TEXT, app TEXT)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int from, int to) {}

    LocalDate installed() { return LocalDate.parse(prefs.getString("installed", null)); }
    String ownAccounts() { return prefs.getString("own", ""); }
    void setOwnAccounts(String s) { prefs.edit().putString("own", s.trim()).apply(); }

    /** A budget amount in paisa. */
    long budget(String name) { return prefs.getLong("budget " + name, Budget.DEFAULTS.getOrDefault(name, 0) * 100L); }
    void setBudget(String name, long paisa) { prefs.edit().putLong("budget " + name, paisa).apply(); }

    /** Categories I added myself, in the order I added them. */
    List<String> myCategories() {
        List<String> list = new ArrayList<>();
        for (String s : prefs.getString("categories", "").split("\n")) if (!s.isEmpty()) list.add(s);
        return list;
    }

    /** Adds a category (from is null), or renames one and all its payments. */
    void saveCategory(String from, String to, long budget) {
        List<String> list = myCategories();
        if (from == null) list.add(to);
        else list.set(list.indexOf(from), to);
        prefs.edit().putString("categories", String.join("\n", list)).remove("budget " + from).apply();
        setBudget(to, budget);
        if (from != null) movePayments(from, to);
    }

    /** Removes a category. Its payments are kept, under Other. */
    void removeCategory(String name) {
        List<String> list = myCategories();
        list.remove(name);
        prefs.edit().putString("categories", String.join("\n", list)).remove("budget " + name).apply();
        movePayments(name, Alert.OTHER);
    }

    private void movePayments(String from, String to) {
        ContentValues v = new ContentValues();
        v.put("category", to);
        getWritableDatabase().update("entry", v, "category=?", new String[]{from});
        if (onChange != null) onChange.run();
    }

    /** Every budget line, mine included. */
    List<String> budgetNames() {
        List<String> names = new ArrayList<>(Budget.DEFAULTS.keySet());
        names.addAll(myCategories());
        return names;
    }

    /** "Light", "Dark" or "Same as phone". */
    String appearance() { return prefs.getString("appearance", "Same as phone"); }
    void setAppearance(String s) { prefs.edit().putString("appearance", s).apply(); }

    /** Days without uni, as dates like 2027-01-05. */
    Set<String> daysOff() { return new TreeSet<>(prefs.getStringSet("daysOff", new TreeSet<>())); }
    void setDaysOff(Set<String> days) { prefs.edit().putStringSet("daysOff", days).apply(); }

    void save(Entry e) {
        ContentValues v = new ContentValues();
        v.put("time", e.time);
        v.put("paisa", e.paisa);
        v.put("place", e.place);
        v.put("note", e.note);
        v.put("category", e.category);
        v.put("source", e.source);
        v.put("raw", e.raw);
        v.put("app", e.app);
        if (e.id == 0) e.id = getWritableDatabase().insertOrThrow("entry", null, v);
        else getWritableDatabase().update("entry", v, "id=" + e.id, null);
        if (onChange != null) onChange.run();
    }

    void delete(Entry e) {
        getWritableDatabase().delete("entry", "id=" + e.id, null);
        if (onChange != null) onChange.run();
    }

    Entry find(long id) {
        List<Entry> found = query("id=?", "" + id);
        return found.isEmpty() ? null : found.get(0);
    }

    List<Entry> waiting() { return query("category='?'"); }
    List<Entry> alerts() { return query("raw<>''"); }

    /** Expenses from one day up to, but not including, another. */
    List<Entry> expenses(LocalDate from, LocalDate to) {
        return query("category NOT IN ('?','Transfer','Ignored') AND time>=? AND time<?",
                "" + millis(from), "" + millis(to));
    }

    long total(String category, LocalDate from, LocalDate to) {
        long sum = 0;
        for (Entry e : expenses(from, to)) if (e.category.equals(category)) sum += e.paisa;
        return sum;
    }

    /** Banks can show one payment twice: an updated notification, or the app plus an SMS. */
    boolean isRepeat(Entry e) {
        for (Entry old : query("raw<>'' AND source=? AND time>?", e.source, "" + (e.time - 86_400_000L))) {
            long apart = Math.abs(old.time - e.time);
            String id = Alert.transactionId(e.raw), oldId = Alert.transactionId(old.raw);
            if (!id.isEmpty() && !oldId.isEmpty()) {
                if (id.equals(oldId)) return true;
                continue;
            }
            if (old.raw.equals(e.raw) && apart < 120_000) return true;
            if (!old.app.equals(e.app) && e.paisa > 0 && old.paisa == e.paisa && apart < 300_000) return true;
        }
        return false;
    }

    static long millis(LocalDate d) {
        return d.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private List<Entry> query(String where, String... args) {
        List<Entry> list = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query("entry", null, where, args, null, null, "time DESC, id DESC")) {
            while (c.moveToNext()) {
                Entry e = new Entry();
                e.id = c.getLong(0);
                e.time = c.getLong(1);
                e.paisa = c.getLong(2);
                e.place = c.getString(3);
                e.note = c.getString(4);
                e.category = c.getString(5);
                e.source = c.getString(6);
                e.raw = c.getString(7);
                e.app = c.getString(8);
                list.add(e);
            }
        }
        return list;
    }
}
