package com.nobleseven.expenses;

import java.math.BigDecimal;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Turns the text of one bank alert into an amount, a place and a category. */
class Alert {
    static final String ASK = "?", C1 = "C1", KFC = "KFC", FUEL = "Fuel", OTHER = "Other",
            SUBSCRIPTIONS = "Subscriptions", GYM = "Gym", TRANSFER = "Transfer", IGNORED = "Ignored";

    long paisa;          // 0 when no amount was found
    String place = "";
    String category = ASK;

    private static final Pattern LOGIN_CODE = re(
            "\\b(otp|one[- ]time|verification code|passcode)\\W+(?:\\w+\\W+){0,8}?\\d{4,8}\\b"
            + "|\\b\\d{4,8}\\W+(is|as)\\W+(?:\\w+\\W+){0,3}?(otp|one[- ]time|verification|passcode)");
    private static final Pattern AMOUNT = re("(?:\\bPKR|\\bRs|₨)[.:]?\\s*(\\d[\\d,]*(?:\\.\\d{1,2})?)");
    private static final Pattern FAILED = re(
            "\\b(failed|declined|unsuccessful|insufficient|rejected|not successful|could not|reversed|refund(ed)?)\\b");
    private static final Pattern SENT_TO_ME = re(
            "\\b(sent|paid) you\\b|\\b(sent|transferred|added|deposited) (in)?to your\\b");
    private static final Pattern MONEY_IN = re("\\b(received|credited|deposited|cashback)\\b");
    private static final Pattern MONEY_OUT = re(
            "\\b(sent|paid|spent|debited|deducted|charged|purchased?|payment|withdrawn|withdrawal|transferred|transfer|transaction)\\b");
    private static final Pattern MONEY_OUT_FOR_SURE = re(
            "\\b(sent|paid|spent|debited|deducted|charged|purchased?|withdrawn|withdrawal)\\b");
    private static final Pattern LOOKS_LIKE_TRANSFER = re(
            "\\b(sent|transfer|transferred|withdrawn|withdrawal|raast|ibft)\\b");
    private static final Pattern PLACE = re(
            "\\b(?:to|at)\\s+(?!your\\b)([A-Za-z0-9]*[A-Za-z].*?)"
            + "(?=\\s+(?:raast id|iban|a/c|account|from|on|via|using|with|for|of|was|is|has|successfully)\\b|\\s*\\*{2}|[.,;!](?:\\s|$)|\\n|$)");
    private static final Pattern RECIPIENT_END = re("\\b(from|on|via|tx|trx|tid|transaction)\\b");
    private static final Pattern TX_ID = re("\\b(?:tx|trx|tid|transaction)\\W*(?:id|no|number)?\\W*(\\d{8,})");

    /**
     * @param own names or account endings of my own accounts, separated by commas
     * @return null for login codes, which must never be stored
     */
    static Alert read(String source, String text, String own) {
        if (LOGIN_CODE.matcher(text).find()) return null;

        Alert a = new Alert();
        a.paisa = findAmount(text);
        Matcher place = PLACE.matcher(text);
        String recipient = "";
        if (place.find()) {
            a.place = place.group(1).trim();
            recipient = text.substring(place.start(1));
            Matcher end = RECIPIENT_END.matcher(recipient);
            if (end.find()) recipient = recipient.substring(0, end.start());
        }

        boolean moneyIn = SENT_TO_ME.matcher(text).find()
                || (MONEY_IN.matcher(text).find() && !MONEY_OUT_FOR_SURE.matcher(text).find());
        boolean moneyOut = MONEY_OUT.matcher(text).find() || (a.paisa > 0 && !a.place.isEmpty());

        if (FAILED.matcher(text).find() || moneyIn || !moneyOut) a.category = IGNORED;
        else if (isMine(a.place, recipient, own)) a.category = TRANSFER;
        else if (source.equals("SadaPay") && a.paisa > 0 && !LOOKS_LIKE_TRANSFER.matcher(text).find())
            a.category = SUBSCRIPTIONS;
        return a;
    }

    /** The bank's own transaction number, or "" if the alert has none. */
    static String transactionId(String text) {
        Matcher m = TX_ID.matcher(text);
        return m.find() ? m.group(1) : "";
    }

    static long toPaisa(String number) {
        try {
            return new BigDecimal(number.replace(",", "").trim()).movePointRight(2).longValue();
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static long findAmount(String text) {
        Matcher m = AMOUNT.matcher(text);
        while (m.find()) {
            String before = text.substring(Math.max(0, m.start() - 20), m.start()).toLowerCase();
            if (!before.matches("(?s).*\\bbal(ance)?\\W*(is\\W*)?")) return toPaisa(m.group(1)); // skip "Balance: Rs ..."
        }
        return 0;
    }

    private static boolean isMine(String place, String recipient, String own) {
        for (String entry : own.split(",")) {
            entry = entry.trim().toLowerCase();
            if (entry.length() < 3) continue;
            if (entry.matches("\\d+")) {
                if (Pattern.compile(entry + "(?!\\d)").matcher(recipient).find()) return true;
            } else if (place.toLowerCase().startsWith(entry)) return true;
        }
        return false;
    }

    private static Pattern re(String s) {
        return Pattern.compile(s, Pattern.CASE_INSENSITIVE);
    }
}
