package com.example.theotokos.model;

import java.io.Serializable;

public class Letter implements Serializable {
    private String id;
    private String copticChar;
    private String name;
    private String phonetic;
    private String audioUrl;
    private int progress; // 0 to 100
    private String strokeData; // For tracing logic

    public Letter() {}

    public Letter(String id, String copticChar, String name, String phonetic, String audioUrl) {
        this.id = id;
        this.copticChar = copticChar;
        this.name = name;
        this.phonetic = phonetic;
        this.audioUrl = audioUrl;
        this.progress = 0;
    }

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCopticChar() { return copticChar; }
    public void setCopticChar(String copticChar) { this.copticChar = copticChar; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getPhonetic() { return phonetic; }
    public void setPhonetic(String phonetic) { this.phonetic = phonetic; }
    public String getAudioUrl() { return audioUrl; }
    public void setAudioUrl(String audioUrl) { this.audioUrl = audioUrl; }
    public int getProgress() { return progress; }
    public void setProgress(int progress) { this.progress = progress; }
    public String getStrokeData() { return strokeData; }
    public void setStrokeData(String strokeData) { this.strokeData = strokeData; }
}
