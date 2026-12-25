package com.nobleseven.expenses;

import static org.junit.Assert.*;

import java.time.LocalDate;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import org.junit.Test;

/** Names and account numbers here are made up. */
public class LogicTest {
    private static final String OWN = "8111, 7222, Sam Own Name";

    private static void check(String source, String text, long rupees, String place, String category) {
        Alert a = Alert.read(source, text, OWN);
        assertEquals(text, rupees * 100, a.paisa);
        assertEquals(text, place, a.place);
        assertEquals(text, category, a.category);
    }

    // The wording of these three was copied from the Askari app's Transaction Alerts page.
    @Test public void askariMerchant() {
        check("Askari", "Merchant Payment\nPKR 280.00 sent to C1 CAFE from your Askari A/C **********1000 on 18-Dec-2026 10:03:43 AM via RAAST Tx ID 352613339244", 280, "C1 CAFE", "?");
        check("Askari", "Merchant Payment\nPKR 90.00 sent to S B S from your Askari A/C **********1000 on 23-Dec-2026 01:13:45 PM via RAAST Tx ID 357627527520", 90, "S B S", "?");
    }

    @Test public void askariTransferToAPersonIsAsked() {
        check("Askari", "Fund Transfer\nPKR 1,090 sent to ALI KHAN/SARA KHAN RAAST ID ********************5938 from your Askari A/C **********1000 on 18-Dec-2026 12:07:20 PM via RAAST Tx ID 352633998111", 1090, "ALI KHAN/SARA KHAN", "?");
    }

    @Test public void ownAccountIsATransfer() {
        check("Askari", "Fund Transfer\nPKR 3500 sent to SOMEONE RAAST ID ****7222 from your Askari A/C ****1000 on 16-Dec-2026 via RAAST Tx ID 352633994625", 3500, "SOMEONE", "Transfer");
        check("Easypaisa", "Rs. 1,100.00 sent to SAM OWN NAME LONG.", 1100, "SAM OWN NAME LONG", "Transfer");
    }

    // The rest are guesses at wording we have not seen yet.
    @Test public void cardPurchases() {
        check("Askari", "Your PayPak card was used for PKR 960.00 at KFC G-13 ISLAMABAD on 08-Dec-2026. Avl Bal PKR 6,923.37", 960, "KFC G-13 ISLAMABAD", "?");
        check("Askari", "Avl Bal PKR 100. PKR 4,000.00 debited, purchase at ARAMCO", 4000, "ARAMCO", "?");
    }

    @Test public void sadapay() {
        check("SadaPay", "Money spent\nYou spent Rs. 5,332 at Claude By Anth", 5332, "Claude By Anth", "Subscriptions");
        check("SadaPay", "You sent Rs. 500 to Ali Khan", 500, "Ali Khan", "?");
        check("SadaPay", "You sent Rs. 500 to Sam Own Name", 500, "Sam Own Name", "Transfer");
    }

    @Test public void notExpenses() {
        for (String t : new String[]{"You have received money. Rs. 3500.00 from Sam", "Ali sent you Rs. 500",
                "PKR 500 credited to your account", "PKR 960 purchase at KFC declined: insufficient balance",
                "Win Rs. 5,000 this weekend!"})
            assertEquals(t, "Ignored", Alert.read("Easypaisa", t, OWN).category);
    }

    @Test public void loginCodesAreNeverKept() {
        assertNull(Alert.read("Askari", "123456 is your OTP for PKR 500 at KFC", ""));
        assertNull(Alert.read("Askari", "Your OTP for purchase of PKR 500 is 123456", ""));
        assertNotNull(Alert.read("Askari", "PKR 500 spent at KFC. Never share your OTP. Call 111000787", ""));
    }

    @Test public void c1CarriesOverAndResets() {
        LocalDate mon = LocalDate.of(2027, 1, 4), tue = mon.plusDays(1), jan1 = LocalDate.of(2027, 1, 1);
        Set<String> none = new HashSet<>();
        assertEquals(420_00, Rules.c1Left(tue, mon, 350_00, none, 280_00));   // 70 under on Monday
        assertEquals(-50_00, Rules.c1Left(tue, mon, 350_00, none, 750_00));   // overspent
        assertEquals(4 * 350_00, Rules.c1Left(mon.plusDays(6), mon, 350_00, none, 0)); // Friday to Sunday add nothing
        assertEquals(350_00, Rules.c1Left(tue, mon, 350_00, Collections.singleton("2027-01-04"), 0)); // a day off
        assertEquals(0, Rules.c1Left(jan1, Rules.c1Start(jan1, LocalDate.of(2026, 12, 25)), 350_00, none, 0)); // reset
        assertEquals(tue, Rules.c1Start(tue.plusDays(3), tue));               // installed mid-month
    }

    @Test public void kfcStreak() {
        LocalDate installed = LocalDate.of(2026, 12, 25), today = LocalDate.of(2027, 1, 13); // a Wednesday
        Set<LocalDate> days = new HashSet<>();
        days.add(LocalDate.of(2027, 1, 1));                                     // a Friday, allowed
        assertEquals(3, Rules.kfcStreak(today, installed, days));
        days.add(LocalDate.of(2026, 12, 30));                                   // a Wednesday breaks that week
        assertEquals(1, Rules.kfcStreak(today, installed, days));
        days.add(today);
        assertEquals(0, Rules.kfcStreak(today, installed, days));
    }

    @Test public void subscriptionsGoToTheirBudgetLine() {
        assertEquals("Claude", Budget.lineFor("Subscriptions", "Claude By Anth"));
        assertEquals("Proton", Budget.lineFor("Subscriptions", "Proton Vpn Sec Google Play"));
        assertEquals("YT Premium", Budget.lineFor("Subscriptions", "YouTube"));
        assertEquals("Google", Budget.lineFor("Subscriptions", "Google"));
        assertEquals("Other subscriptions", Budget.lineFor("Subscriptions", "Spotify"));
        assertEquals("Fuel", Budget.lineFor("Fuel", "Google"));
    }

    @Test public void newCategoryNames() {
        assertNull(Budget.nameProblem("Trips", Collections.singletonList("Clothes")));
        for (String bad : new String[]{"", "gym", "other", "Transfer", "clothes", "Claude"})
            assertNotNull(bad, Budget.nameProblem(bad, Collections.singletonList("Clothes")));
        assertFalse(Budget.isSubscription("Trips"));
    }

    @Test public void friday() {
        LocalDate fri = LocalDate.of(2026, 12, 25);
        for (int i = -4; i <= 2; i++) assertEquals(fri, Rules.thisFriday(fri.plusDays(i)));
        assertEquals(fri.plusDays(7), Rules.thisFriday(fri.plusDays(3)));
    }
}
