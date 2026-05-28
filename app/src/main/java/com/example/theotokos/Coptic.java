package com.example.theotokos;

import androidx.annotation.Keep;

import java.io.Serializable;
import java.util.List;

@Keep
public class Coptic implements Serializable, TitleContentHolder {
    private String bigLetter, letterName, smallLetter, title;
    private List<String> arabicCoptic, arabicWords, copticWords, images, letterRole;
    private int sortOrder, term;

    public Coptic() {
    }

    public String getBigLetter() {
        return bigLetter;
    }

    public String getLetterName() {
        return letterName;
    }

    public String getSmallLetter() {
        return smallLetter;
    }

    public List<String> getArabicCoptic() {
        return arabicCoptic;
    }

    public List<String> getArabicWords() {
        return arabicWords;
    }

    public List<String> getCopticWords() {
        return copticWords;
    }

    public List<String> getImages() {
        return images;
    }

    public List<String> getLetterRole() {
        return letterRole;
    }

    public int getSortOrder() {
        return sortOrder;
    }

    public int getTerm() {
        return term;
    }

    @Override
    public String getTitle() {
        return title;
    }

    @Override
    public String getContent() {
        return "";
    }
}
