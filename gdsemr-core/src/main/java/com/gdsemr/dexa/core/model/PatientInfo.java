package com.gdsemr.dexa.core.model;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Patient demographic and anthropometric information extracted from DEXA sheet.
 */
public class PatientInfo {
    private String patientId;
    private String name;
    private LocalDate birthDate;
    private Double ageYears;
    private String sex;
    private Double heightCm;
    private Double weightKg;
    private String ethnic;
    private String referringPhysician;
    private Boolean postmenopausal;
    private boolean fractureHistory;
    private boolean kidneyStone;
    private boolean tahOperation;
    private boolean onHrt;
    private boolean bilateralOophorectomy;

    public PatientInfo() {
    }

    public PatientInfo(String patientId, String name, LocalDate birthDate, Double ageYears, String sex, Double heightCm, Double weightKg, String ethnic) {
        this.patientId = patientId;
        this.name = name;
        this.birthDate = birthDate;
        this.ageYears = ageYears;
        this.sex = sex;
        this.heightCm = heightCm;
        this.weightKg = weightKg;
        this.ethnic = ethnic;
    }

    public String getPatientId() {
        return patientId;
    }

    public void setPatientId(String patientId) {
        this.patientId = patientId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public LocalDate getBirthDate() {
        return birthDate;
    }

    public void setBirthDate(LocalDate birthDate) {
        this.birthDate = birthDate;
    }

    public Double getAgeYears() {
        return ageYears;
    }

    public void setAgeYears(Double ageYears) {
        this.ageYears = ageYears;
    }

    public String getSex() {
        return sex;
    }

    public void setSex(String sex) {
        this.sex = sex;
    }

    public Double getHeightCm() {
        return heightCm;
    }

    public void setHeightCm(Double heightCm) {
        this.heightCm = heightCm;
    }

    public Double getWeightKg() {
        return weightKg;
    }

    public void setWeightKg(Double weightKg) {
        this.weightKg = weightKg;
    }

    public String getEthnic() {
        return ethnic;
    }

    public void setEthnic(String ethnic) {
        this.ethnic = ethnic;
    }

    public String getReferringPhysician() {
        return referringPhysician;
    }

    public void setReferringPhysician(String referringPhysician) {
        this.referringPhysician = referringPhysician;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        PatientInfo that = (PatientInfo) o;
        return Objects.equals(patientId, that.patientId) &&
                Objects.equals(name, that.name) &&
                Objects.equals(birthDate, that.birthDate);
    }

    @Override
    public int hashCode() {
        return Objects.hash(patientId, name, birthDate);
    }

    @Override
    public String toString() {
        return "PatientInfo{" +
                "patientId='" + patientId + '\'' +
                ", name='" + name + '\'' +
                ", birthDate=" + birthDate +
                ", ageYears=" + ageYears +
                ", sex='" + sex + '\'' +
                ", heightCm=" + heightCm +
                ", weightKg=" + weightKg +
                ", ethnic='" + ethnic + '\'' +
                '}';
    }

    public Boolean getPostmenopausal() {
        return postmenopausal;
    }

    public void setPostmenopausal(Boolean postmenopausal) {
        this.postmenopausal = postmenopausal;
    }

    public boolean isFractureHistory() {
        return fractureHistory;
    }

    public void setFractureHistory(boolean fractureHistory) {
        this.fractureHistory = fractureHistory;
    }

    public boolean isKidneyStone() {
        return kidneyStone;
    }

    public void setKidneyStone(boolean kidneyStone) {
        this.kidneyStone = kidneyStone;
    }

    public boolean isTahOperation() {
        return tahOperation;
    }

    public void setTahOperation(boolean tahOperation) {
        this.tahOperation = tahOperation;
    }

    public boolean isOnHrt() {
        return onHrt;
    }

    public void setOnHrt(boolean onHrt) {
        this.onHrt = onHrt;
    }

    public boolean isBilateralOophorectomy() {
        return bilateralOophorectomy;
    }

    public void setBilateralOophorectomy(boolean bilateralOophorectomy) {
        this.bilateralOophorectomy = bilateralOophorectomy;
    }
}
