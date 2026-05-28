package com.example.theotokos.model;

import java.io.Serializable;
import java.util.List;

public class Sentence implements Serializable {
    private String id;
    private List<String> correctOrder;
    private List<String> shuffledWords;
    private String translation;
    private String audioUrl;

    public Sentence() {}

    public Sentence(String id, List<String> correctOrder, List<String> shuffledWords, String translation) {
        this.id = id;
        this.correctOrder = correctOrder;
        this.shuffledWords = shuffledWords;
        this.translation = translation;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public List<String> getCorrectOrder() { return correctOrder; }
    public void setCorrectOrder(List<String> correctOrder) { this.correctOrder = correctOrder; }
    public List<String> getShuffledWords() { return shuffledWords; }
    public void setShuffledWords(List<String> shuffledWords) { this.shuffledWords = shuffledWords; }
    public String getTranslation() { return translation; }
    public void setTranslation(String translation) { this.translation = translation; }
    public String getAudioUrl() { return audioUrl; }
    public void setAudioUrl(String audioUrl) { this.audioUrl = audioUrl; }
}
