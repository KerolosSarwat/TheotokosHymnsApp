package com.example.theotokos;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

public class CopticLessonItem implements Serializable {
    private String id;
    private String itemType;
    private String copticText;
    private String arabicText;
    private String transliteration;
    private String pronunciation;
    private String description;
    private List<CopticMedia> media = new ArrayList<>();

    public CopticLessonItem() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getItemType() { return itemType; }
    public void setItemType(String itemType) { this.itemType = itemType; }
    public String getCopticText() { return copticText; }
    public void setCopticText(String copticText) { this.copticText = copticText; }
    public String getArabicText() { return arabicText; }
    public void setArabicText(String arabicText) { this.arabicText = arabicText; }
    public String getTransliteration() { return transliteration; }
    public void setTransliteration(String transliteration) { this.transliteration = transliteration; }
    public String getPronunciation() { return pronunciation; }
    public void setPronunciation(String pronunciation) { this.pronunciation = pronunciation; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public List<CopticMedia> getMedia() { return media; }
    public void setMedia(List<CopticMedia> media) { this.media = media == null ? new ArrayList<>() : media; }
    public void addMedia(CopticMedia item) { if (item != null) media.add(item); }

    public static class CopticMedia implements Serializable {
        private String mediaType;
        private String url;
        private String altText;

        public CopticMedia() {}
        public CopticMedia(String mediaType, String url, String altText) {
            this.mediaType = mediaType;
            this.url = url;
            this.altText = altText;
        }
        public String getMediaType() { return mediaType; }
        public void setMediaType(String mediaType) { this.mediaType = mediaType; }
        public String getUrl() { return url; }
        public void setUrl(String url) { this.url = url; }
        public String getAltText() { return altText; }
        public void setAltText(String altText) { this.altText = altText; }
    }
}
