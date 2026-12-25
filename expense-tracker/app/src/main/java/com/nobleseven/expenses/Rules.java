package com.nobleseven.expenses;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;

/** The C1 and KFC rules. */
class Rules {
    /** C1 money is added Monday to Thursday, except on days marked as off. */
    static boolean isC1Day(LocalDate day, Set<String> daysOff) {
        return day.getDayOfWeek().getValue() <= DayOfWeek.THURSDAY.getValue() && !daysOff.contains(day.toString());
    }

    /** C1 counting starts on the 1st, or on the day the app was installed if that is later. */
    static LocalDate c1Start(LocalDate today, LocalDate installed) {
        LocalDate first = today.withDayOfMonth(1);
        return installed.isAfter(first) ? installed : first;
    }

    /** What is left for today: every C1 day so far adds the daily amount, every C1 payment takes away. */
    static long c1Left(LocalDate today, LocalDate start, long perDay, Set<String> daysOff, long spentSinceStart) {
        long left = -spentSinceStart;
        for (LocalDate d = start; !d.isAfter(today); d = d.plusDays(1)) if (isC1Day(d, daysOff)) left += perDay;
        return left;
    }

    /** The Friday of the current Monday-to-Sunday week. */
    static LocalDate thisFriday(LocalDate today) {
        return today.plusDays(5 - today.getDayOfWeek().getValue());
    }

    /** A week is kept if every KFC visit in it was on the Friday. No visit at all is fine too. */
    static boolean keptToFriday(LocalDate friday, Set<LocalDate> kfcDays) {
        for (int i = -4; i <= 2; i++) if (i != 0 && kfcDays.contains(friday.plusDays(i))) return false;
        return true;
    }

    /** Finished weeks in a row that were kept, counting back from last week to the week of installing. */
    static int kfcStreak(LocalDate today, LocalDate installed, Set<LocalDate> kfcDays) {
        if (!keptToFriday(thisFriday(today), kfcDays)) return 0;
        int weeks = 0;
        LocalDate friday = thisFriday(today).minusWeeks(1), first = thisFriday(installed);
        while (!friday.isBefore(first) && keptToFriday(friday, kfcDays)) {
            weeks++;
            friday = friday.minusWeeks(1);
        }
        return weeks;
    }
}
