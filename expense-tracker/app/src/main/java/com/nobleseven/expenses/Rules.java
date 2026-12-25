package com.nobleseven.expenses;

import java.time.LocalDate;

/** The budget numbers. Change them here. */
class Rules {
    static final long C1_PER_DAY = 350_00;      // in paisa
    static final long FUEL_PER_MONTH = 23_000_00;

    /** C1 counting starts on the 1st, or on the day the app was installed if that is later. */
    static LocalDate c1Start(LocalDate today, LocalDate installed) {
        LocalDate first = today.withDayOfMonth(1);
        return installed.isAfter(first) ? installed : first;
    }

    /** What is left for today: every day so far adds Rs 350, every C1 payment takes away. */
    static long c1Left(LocalDate today, LocalDate start, long spentSinceStart) {
        long days = today.toEpochDay() - start.toEpochDay() + 1;
        return days * C1_PER_DAY - spentSinceStart;
    }

    /** The Friday of the current Monday-to-Sunday week. */
    static LocalDate thisFriday(LocalDate today) {
        return today.plusDays(5 - today.getDayOfWeek().getValue());
    }
}
