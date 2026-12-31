package com.example.theotokos;

import java.util.Calendar;

/** Today's Coptic date written out in Arabic words. */
final class CopticDate {
    private static final long EPOCH_JDN = 1825030; // 1 Thout, year 1 of the Martyrs
    private static final String[] MONTHS = {
            "توت", "بابه", "هاتور", "كيهك", "طوبة", "أمشير", "برمهات",
            "برمودة", "بشنس", "بؤونة", "أبيب", "مسرى", "النسيء"};
    private static final String[] DAY_UNITS = {
            "", "الأول", "الثاني", "الثالث", "الرابع", "الخامس",
            "السادس", "السابع", "الثامن", "التاسع", "العاشر"};
    private static final String[] YEAR_UNITS = {
            "", "إحدى", "اثنتين", "ثلاث", "أربع", "خمس",
            "ست", "سبع", "ثمان", "تسع", "عشر"};
    private static final String[] TENS = {
            "", "", "عشرين", "ثلاثين", "أربعين", "خمسين",
            "ستين", "سبعين", "ثمانين", "تسعين"};
    private static final String[] HUNDREDS = {
            "", "مائة", "مائتين", "ثلاثمائة", "أربعمائة", "خمسمائة",
            "ستمائة", "سبعمائة", "ثمانمائة", "تسعمائة"};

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
        return dayInWords(dayOfYear % 30 + 1) + " من " + MONTHS[dayOfYear / 30]
                + " سنة " + yearInWords(copticYear) + " للشهداء";
    }

    private static String dayInWords(int day) {
        if (day <= 10) return DAY_UNITS[day];
        if (day == 11) return "الحادي عشر";
        if (day < 20) return DAY_UNITS[day - 10] + " عشر";
        String tens = day < 30 ? "العشرون" : "الثلاثون";
        int unit = day % 10;
        if (unit == 0) return tens;
        return (unit == 1 ? "الحادي" : DAY_UNITS[unit]) + " و" + tens;
    }

    /** Years 1000-2999, as they follow the word "سنة". */
    private static String yearInWords(int year) {
        StringBuilder words = new StringBuilder(year < 2000 ? "ألف" : "ألفين");
        int hundreds = year / 100 % 10, rest = year % 100;
        if (hundreds > 0) words.append(" و").append(HUNDREDS[hundreds]);
        if (rest == 0) return words.toString();
        words.append(" و");
        if (rest <= 10) words.append(YEAR_UNITS[rest]);
        else if (rest == 11) words.append("إحدى عشرة");
        else if (rest == 12) words.append("اثنتي عشرة");
        else if (rest < 20) words.append(YEAR_UNITS[rest - 10]).append(" عشرة");
        else {
            if (rest % 10 > 0) words.append(YEAR_UNITS[rest % 10]).append(" و");
            words.append(TENS[rest / 10]);
        }
        return words.toString();
    }

    private CopticDate() {}
}
