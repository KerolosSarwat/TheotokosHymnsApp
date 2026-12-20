package com.example.theotokos;

import androidx.annotation.Keep;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/** A lesson in one class-specific Coptic curriculum. */
@Keep
public class Coptic implements Serializable, TitleContentHolder {
    private String id;
    private String title;
    private String description;
    private int sortOrder;
    private int term;
    private List<CopticLessonItem> items = new ArrayList<>();

    // Legacy fields retained so the existing letter-tracing screen remains compatible.
    private String bigLetter, letterName, smallLetter;
    private List<String> arabicCoptic, arabicWords, copticWords, images, letterRole;

    public Coptic() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    @Override public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    @Override public String getContent() { return description == null ? "" : description; }
    public int getSortOrder() { return sortOrder; }
    public void setSortOrder(int sortOrder) { this.sortOrder = sortOrder; }
    public int getTerm() { return term; }
    public void setTerm(int term) { this.term = term; }
    public List<CopticLessonItem> getItems() { return items; }
    public void setItems(List<CopticLessonItem> items) {
        this.items = items == null ? new ArrayList<>() : items;
    }

    public String getBigLetter() { return bigLetter; }
    public void setBigLetter(String bigLetter) { this.bigLetter = bigLetter; }
    public String getLetterName() { return letterName; }
    public void setLetterName(String letterName) { this.letterName = letterName; }
    public String getSmallLetter() { return smallLetter; }
    public void setSmallLetter(String smallLetter) { this.smallLetter = smallLetter; }
    public List<String> getArabicCoptic() { return arabicCoptic; }
    public void setArabicCoptic(List<String> arabicCoptic) { this.arabicCoptic = arabicCoptic; }
    public List<String> getArabicWords() { return arabicWords; }
    public void setArabicWords(List<String> arabicWords) { this.arabicWords = arabicWords; }
    public List<String> getCopticWords() { return copticWords; }
    public void setCopticWords(List<String> copticWords) { this.copticWords = copticWords; }
    public List<String> getImages() { return images; }
    public void setImages(List<String> images) { this.images = images; }
    public List<String> getLetterRole() { return letterRole; }
    public void setLetterRole(List<String> letterRole) { this.letterRole = letterRole; }
}
