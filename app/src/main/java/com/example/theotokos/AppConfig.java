package com.example.theotokos;

import androidx.annotation.Keep;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.Map;

@Keep
public class AppConfig {
    private DegreesConfig degrees;
    private TermsConfig terms;

    public AppConfig() {}

    public DegreesConfig getDegrees() {
        return degrees;
    }

    public void setDegrees(DegreesConfig degrees) {
        this.degrees = degrees;
    }

    public TermsConfig getTerms() {
        return terms;
    }

    public void setTerms(TermsConfig terms) {
        this.terms = terms;
    }

    public int getCurrentTermValue() {
        return terms != null ? terms.getCurrent_term() : 1;
    }

    public float calculateAttendanceDegree(int attendanceCount, int termNumber) {
        if (terms == null || degrees == null) return 0;
        
        TermPeriod period = null;
        switch (termNumber) {
            case 1: period = terms.getFirst_term(); break;
            case 2: period = terms.getSecond_term(); break;
            case 3: period = terms.getThird_term(); break;
        }
        
        if (period == null || period.getWeek_count() == 0) return 0;
        
        return (float) attendanceCount * degrees.getAttendance() / period.getWeek_count();
    }

    @Keep
    public static class DegreesConfig {
        private float agbya;
        private float attendance;
        private float coptic;
        private float hymns;
        private float taks;

        public DegreesConfig() {}

        public float getAgbya() { return agbya; }
        public void setAgbya(float agbya) { this.agbya = agbya; }
        public float getAttendance() { return attendance; }
        public void setAttendance(float attendance) { this.attendance = attendance; }
        public float getCoptic() { return coptic; }
        public void setCoptic(float coptic) { this.coptic = coptic; }
        public float getHymns() { return hymns; }
        public void setHymns(float hymns) { this.hymns = hymns; }
        public float getTaks() { return taks; }
        public void setTaks(float taks) { this.taks = taks; }
    }

    @Keep
    public static class TermsConfig {
        private int current_term;
        private TermPeriod first_term;
        private TermPeriod second_term;
        private TermPeriod third_term;

        public TermsConfig() {}

        public int getCurrent_term() { return current_term; }
        public void setCurrent_term(int current_term) { this.current_term = current_term; }
        public TermPeriod getFirst_term() { return first_term; }
        public void setFirst_term(TermPeriod first_term) { this.first_term = first_term; }
        public TermPeriod getSecond_term() { return second_term; }
        public void setSecond_term(TermPeriod second_term) { this.second_term = second_term; }
        public TermPeriod getThird_term() { return third_term; }
        public void setThird_term(TermPeriod third_term) { this.third_term = third_term; }
    }

    @Keep
    public static class TermPeriod {
        private String start_date;
        private String end_date;
        private int week_count;

        public TermPeriod() {}

        public String getStart_date() { return start_date; }
        public void setStart_date(String start_date) { this.start_date = start_date; }
        public String getEnd_date() { return end_date; }
        public void setEnd_date(String end_date) { this.end_date = end_date; }
        public int getWeek_count() { return week_count; }
        public void setWeek_count(int week_count) { this.week_count = week_count; }
    }

    public int getTermForDate(String dateStr) {
        if (terms == null) return 1;
        
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        SimpleDateFormat alternateSdf = new SimpleDateFormat("MM/dd/yyyy", Locale.getDefault());
        SimpleDateFormat attendanceSdf = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        
        try {
            Date date = null;
            if (dateStr.contains("-")) {
                try { date = attendanceSdf.parse(dateStr); } catch (ParseException ignored) {}
            }
            if (date == null) {
                try { date = sdf.parse(dateStr); } catch (ParseException ignored) {}
            }
            if (date == null) {
                try { date = alternateSdf.parse(dateStr); } catch (ParseException ignored) {}
            }
            
            if (date == null) return terms.getCurrent_term();

            if (isWithinTerm(date, terms.getFirst_term())) return 1;
            if (isWithinTerm(date, terms.getSecond_term())) return 2;
            if (isWithinTerm(date, terms.getThird_term())) return 3;
            
        } catch (Exception e) {
            e.printStackTrace();
        }
        return terms.getCurrent_term();
    }

    private boolean isWithinTerm(Date date, TermPeriod term) {
        if (term == null) return false;
        SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
        SimpleDateFormat alternateSdf = new SimpleDateFormat("MM/dd/yyyy", Locale.getDefault());
        try {
            Date start = null;
            try { start = sdf.parse(term.getStart_date()); } catch (ParseException e) { start = alternateSdf.parse(term.getStart_date()); }
            
            Date end = null;
            try { end = sdf.parse(term.getEnd_date()); } catch (ParseException e) { end = alternateSdf.parse(term.getEnd_date()); }
            
            return (date.after(start) && date.before(end)) || isSameDay(date, start) || isSameDay(date, end);
        } catch (ParseException e) {
            return false;
        }
    }

    private boolean isSameDay(Date date1, Date date2) {
        SimpleDateFormat fmt = new SimpleDateFormat("yyyyMMdd", Locale.getDefault());
        return fmt.format(date1).equals(fmt.format(date2));
    }
}
