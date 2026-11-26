package com.gdsemr.dexa.core.model;

import java.util.Objects;

/**
 * Clinical flag or rationale assigned to a lumbar vertebra for inclusion/exclusion.
 */
public class LumbarClinicalFlag {
    private SpineVertebra vertebra;
    private LumbarExclusionReason reason;
    private String detail;
    private boolean userSpecified;

    public LumbarClinicalFlag() {
    }

    public LumbarClinicalFlag(SpineVertebra vertebra, LumbarExclusionReason reason, String detail, boolean userSpecified) {
        this.vertebra = vertebra;
        this.reason = reason;
        this.detail = detail;
        this.userSpecified = userSpecified;
    }

    public SpineVertebra getVertebra() {
        return vertebra;
    }

    public void setVertebra(SpineVertebra vertebra) {
        this.vertebra = vertebra;
    }

    public LumbarExclusionReason getReason() {
        return reason;
    }

    public void setReason(LumbarExclusionReason reason) {
        this.reason = reason;
    }

    public String getDetail() {
        return detail;
    }

    public void setDetail(String detail) {
        this.detail = detail;
    }

    public boolean isUserSpecified() {
        return userSpecified;
    }

    public void setUserSpecified(boolean userSpecified) {
        this.userSpecified = userSpecified;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        LumbarClinicalFlag that = (LumbarClinicalFlag) o;
        return userSpecified == that.userSpecified &&
                vertebra == that.vertebra &&
                reason == that.reason;
    }

    @Override
    public int hashCode() {
        return Objects.hash(vertebra, reason, userSpecified);
    }

    @Override
    public String toString() {
        return "LumbarClinicalFlag{" +
                "vertebra=" + vertebra +
                ", reason=" + reason +
                ", detail='" + detail + '\'' +
                ", userSpecified=" + userSpecified +
                '}';
    }
}
