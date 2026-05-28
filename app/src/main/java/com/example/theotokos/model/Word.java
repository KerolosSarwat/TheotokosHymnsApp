package com.example.theotokos.model;

import java.io.Serializable;
import java.util.Date;

public class Word implements Serializable {
    private String id;
    private String coptic;
    private String arabic;
    private String imageUrl;
    private String audioUrl;
    
    // SM-2 Spaced Repetition Fields
    private int repetitions = 0;
    private float easinessFactor = 2.5f;
    private int interval = 0;
    private long nextReviewDate;

    public Word() {
        this.nextReviewDate = new Date().getTime();
    }

    // Getters and Setters
    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getCoptic() { return coptic; }
    public void setCoptic(String coptic) { this.coptic = coptic; }
    public String getArabic() { return arabic; }
    public void setArabic(String arabic) { this.arabic = arabic; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public String getAudioUrl() { return audioUrl; }
    public void setAudioUrl(String audioUrl) { this.audioUrl = audioUrl; }
    public int getRepetitions() { return repetitions; }
    public void setRepetitions(int repetitions) { this.repetitions = repetitions; }
    public float getEasinessFactor() { return easinessFactor; }
    public void setEasinessFactor(float easinessFactor) { this.easinessFactor = easinessFactor; }
    public int getInterval() { return interval; }
    public void setInterval(int interval) { this.interval = interval; }
    public long getNextReviewDate() { return nextReviewDate; }
    public void setNextReviewDate(long nextReviewDate) { this.nextReviewDate = nextReviewDate; }
}
