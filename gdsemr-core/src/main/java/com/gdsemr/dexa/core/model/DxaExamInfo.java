package com.gdsemr.dexa.core.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Metadata about the DEXA examination itself.
 */
public class DxaExamInfo {
    private LocalDate examDate;
    private LocalDateTime measuredDateTime;
    private LocalDateTime analyzedDateTime;
    private String equipmentModel; // e.g. "Lunar DPX"
    private String manufacturer; // e.g. "GE Healthcare"
    private String softwareVersion; // e.g. "13.60"
    private String referencePopulation; // e.g. "Korea (ages 20-40) AP Spine Reference Population (v110)"
    private String hospitalName; // e.g. "지디스내과"

    public DxaExamInfo() {
    }

    public DxaExamInfo(LocalDate examDate, String equipmentModel, String manufacturer, String hospitalName) {
        this.examDate = examDate;
        this.equipmentModel = equipmentModel;
        this.manufacturer = manufacturer;
        this.hospitalName = hospitalName;
    }

    public LocalDate getExamDate() {
        return examDate;
    }

    public void setExamDate(LocalDate examDate) {
        this.examDate = examDate;
    }

    public LocalDateTime getMeasuredDateTime() {
        return measuredDateTime;
    }

    public void setMeasuredDateTime(LocalDateTime measuredDateTime) {
        this.measuredDateTime = measuredDateTime;
    }

    public LocalDateTime getAnalyzedDateTime() {
        return analyzedDateTime;
    }

    public void setAnalyzedDateTime(LocalDateTime analyzedDateTime) {
        this.analyzedDateTime = analyzedDateTime;
    }

    public String getEquipmentModel() {
        return equipmentModel;
    }

    public void setEquipmentModel(String equipmentModel) {
        this.equipmentModel = equipmentModel;
    }

    public String getManufacturer() {
        return manufacturer;
    }

    public void setManufacturer(String manufacturer) {
        this.manufacturer = manufacturer;
    }

    public String getSoftwareVersion() {
        return softwareVersion;
    }

    public void setSoftwareVersion(String softwareVersion) {
        this.softwareVersion = softwareVersion;
    }

    public String getReferencePopulation() {
        return referencePopulation;
    }

    public void setReferencePopulation(String referencePopulation) {
        this.referencePopulation = referencePopulation;
    }

    public String getHospitalName() {
        return hospitalName;
    }

    public void setHospitalName(String hospitalName) {
        this.hospitalName = hospitalName;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DxaExamInfo that = (DxaExamInfo) o;
        return Objects.equals(examDate, that.examDate) &&
                Objects.equals(equipmentModel, that.equipmentModel) &&
                Objects.equals(hospitalName, that.hospitalName);
    }

    @Override
    public int hashCode() {
        return Objects.hash(examDate, equipmentModel, hospitalName);
    }

    @Override
    public String toString() {
        return "DxaExamInfo{" +
                "examDate=" + examDate +
                ", equipmentModel='" + equipmentModel + '\'' +
                ", hospitalName='" + hospitalName + '\'' +
                '}';
    }
}
