package com.example.theotokos;

import androidx.annotation.Keep;

import java.io.Serializable;
@Keep
public class Term implements Serializable {
    private float hymns, taks, agbya, coptic, attencance;

    public Term() {
        hymns = taks = agbya = coptic = 0;
    }

    public Term(float hymns, float taks, float agbya, float coptic, float attencance) {
        this.hymns = hymns;
        this.taks = taks;
        this.agbya = agbya;
        this.coptic = coptic;
        this.attencance = attencance;
    }
    public float getResult(){ return hymns + taks + agbya + coptic + attencance; }

    public float getHymns() {
        return hymns;
    }

    public void setHymns(float hymns) {
        this.hymns = hymns;
    }

    public float getTaks() {
        return taks;
    }

    public void setTaks(float taks) {
        this.taks = taks;
    }

    public float getAgbya() {
        return agbya;
    }

    public void setAgbya(float agbya) {
        this.agbya = agbya;
    }

    public float getCoptic() {
        return coptic;
    }

    public void setCoptic(float coptic) {
        this.coptic = coptic;
    }

    public float getAttencance() {
        return attencance;
    }

    public void setAttencance(float attencance) {
        this.attencance = attencance;
    }
}
