package com.gdsemr.dexa.core.model;

import java.util.Objects;

/**
 * Encapsulates Femur scan scores (Neck, Total, Wards, Troch, Shaft).
 */
public class FemurData {
    private String laterality = "Left"; // "Left" or "Right"
    private BoneScore neck;
    private BoneScore total;
    private BoneScore wards;
    private BoneScore troch;
    private BoneScore shaft;

    public FemurData() {
    }

    public FemurData(String laterality, BoneScore neck, BoneScore total, BoneScore wards, BoneScore troch, BoneScore shaft) {
        this.laterality = laterality;
        this.neck = neck;
        this.total = total;
        this.wards = wards;
        this.troch = troch;
        this.shaft = shaft;
    }

    public String getLaterality() {
        return laterality;
    }

    public void setLaterality(String laterality) {
        this.laterality = laterality;
    }

    public BoneScore getNeck() {
        return neck;
    }

    public void setNeck(BoneScore neck) {
        this.neck = neck;
    }

    public BoneScore getTotal() {
        return total;
    }

    public void setTotal(BoneScore total) {
        this.total = total;
    }

    public BoneScore getWards() {
        return wards;
    }

    public void setWards(BoneScore wards) {
        this.wards = wards;
    }

    public BoneScore getTroch() {
        return troch;
    }

    public void setTroch(BoneScore troch) {
        this.troch = troch;
    }

    public BoneScore getShaft() {
        return shaft;
    }

    public void setShaft(BoneScore shaft) {
        this.shaft = shaft;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        FemurData femurData = (FemurData) o;
        return Objects.equals(laterality, femurData.laterality) &&
                Objects.equals(neck, femurData.neck) &&
                Objects.equals(total, femurData.total);
    }

    @Override
    public int hashCode() {
        return Objects.hash(laterality, neck, total);
    }

    @Override
    public String toString() {
        return "FemurData{" +
                "laterality='" + laterality + '\'' +
                ", neck=" + neck +
                ", total=" + total +
                ", wards=" + wards +
                ", troch=" + troch +
                ", shaft=" + shaft +
                '}';
    }
}
