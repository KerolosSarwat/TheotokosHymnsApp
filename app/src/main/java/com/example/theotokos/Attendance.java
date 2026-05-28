package com.example.theotokos;

public class Attendance {
    private String date;
    private String status;
    private int term;

    public Attendance() {}

    public Attendance(String date, String status, int term) {
        this.date = date;
        this.status = status;
        this.term = term;
    }

    public Attendance(String date, String status) {
        this.date = date;
        this.status = status;
        this.term = 1; // Default term
    }

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public int getTerm() {
        return term;
    }

    public void setTerm(int term) {
        this.term = term;
    }
}
