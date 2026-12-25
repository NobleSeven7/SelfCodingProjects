package com.nobleseven.expenses;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The budget lines. The amounts here are starting values and can be changed in the app. */
class Budget {
    static final String INCOME = "Income", C1_DAY = "C1 per day", OTHER_SUBSCRIPTIONS = "Other subscriptions";
    static final Map<String, Integer> DEFAULTS = new LinkedHashMap<>();
    static {
        DEFAULTS.put(INCOME, 50_000);
        DEFAULTS.put(C1_DAY, 350);
        DEFAULTS.put(Alert.FUEL, 23_000);
        DEFAULTS.put(Alert.C1, 5_950);
        DEFAULTS.put(Alert.KFC, 4_750);
        DEFAULTS.put(Alert.GYM, 2_000);
        DEFAULTS.put("PS Plus", 6_000);
        DEFAULTS.put("Claude", 4_900);
        DEFAULTS.put("Proton", 2_100);
        DEFAULTS.put("YT Premium", 500);
        DEFAULTS.put("Google", 500);
    }

    /** What is wrong with a name for a new category, or null if it can be used. */
    static String nameProblem(String name, List<String> mine) {
        if (name.isEmpty()) return "Enter a name";
        List<String> taken = new ArrayList<>(DEFAULTS.keySet());
        taken.addAll(Arrays.asList(Alert.SUBSCRIPTIONS, Alert.OTHER, Alert.TRANSFER, Alert.IGNORED, Alert.ASK, OTHER_SUBSCRIPTIONS));
        taken.addAll(mine);
        for (String t : taken) if (t.equalsIgnoreCase(name)) return "\"" + t + "\" is already used";
        return null;
    }

    /** Income and the C1 daily amount are settings, not lines that money is spent from. */
    static boolean isLine(String name) {
        return !name.equals(INCOME) && !name.equals(C1_DAY);
    }

    static boolean isSubscription(String name) {
        return DEFAULTS.containsKey(name) && isLine(name) && !name.equals(Alert.FUEL) && !name.equals(Alert.C1)
                && !name.equals(Alert.KFC) && !name.equals(Alert.GYM);
    }

    /** Which budget line an expense belongs to. Subscriptions are told apart by the place name. */
    static String lineFor(String category, String place) {
        if (!category.equals(Alert.SUBSCRIPTIONS)) return category;
        String p = place.toLowerCase();
        if (p.contains("claude") || p.contains("anthropic")) return "Claude";
        if (p.contains("proton")) return "Proton";
        if (p.contains("youtube") || p.contains("yt premium")) return "YT Premium";
        if (p.contains("playstation") || p.contains("sony") || p.contains("ps plus") || p.contains("psn")) return "PS Plus";
        if (p.contains("google")) return "Google";
        return OTHER_SUBSCRIPTIONS;
    }
}
