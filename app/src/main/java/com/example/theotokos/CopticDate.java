package com.example.theotokos;

import java.util.Calendar;

/** Today's Coptic date as day, month name and year, e.g. ٢٢ كيهك ١٧٤٣. */
final class CopticDate {
    private static final long EPOCH_JDN = 1825030; // 1 Thout, year 1 of the Martyrs
    private static final String[] MONTHS = {
            "توت", "بابه", "هاتور", "كيهك", "طوبة", "أمشير", "برمهات",
            "برمودة", "بشنس", "بؤونة", "أبيب", "مسرى", "النسيء"};

    static String today() {
        Calendar now = Calendar.getInstance();
        return of(now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1, now.get(Calendar.DAY_OF_MONTH));
    }

    static String of(int year, int month, int day) {
        int a = (14 - month) / 12;
        long y = year + 4800 - a;
        long m = month + 12 * a - 3;
        long jdn = day + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045;
        long days = jdn - EPOCH_JDN;
        int copticYear = (int) ((4 * days + 1463) / 1461);
        int dayOfYear = (int) (days - (365L * (copticYear - 1) + copticYear / 4));
        return arabicDigits(dayOfYear % 30 + 1) + " " + MONTHS[dayOfYear / 30]
                + " " + arabicDigits(copticYear);
    }

    private static String arabicDigits(int number) {
        StringBuilder digits = new StringBuilder();
        for (char c : String.valueOf(number).toCharArray()) digits.append((char) ('\u0660' + c - '0'));
        return digits.toString();
    }

    private CopticDate() {}
}
