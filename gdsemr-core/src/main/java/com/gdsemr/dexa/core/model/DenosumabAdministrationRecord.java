package com.gdsemr.dexa.core.model;

import java.time.LocalDate;

/**
 * Historical record of a Denosumab (Prolia) injection.
 */
public class DenosumabAdministrationRecord {
    private Long id;
    private String patientId;
    private LocalDate administrationDate;
    private String drugName = "Prolia (Denosumab 60mg)";
    private Double baselineTScore;
    private String notes;

    public DenosumabAdministrationRecord() {
    }

    public DenosumabAdministrationRecord(String patientId, LocalDate administrationDate, Double baselineTScore) {
        this.patientId = patientId;
        this.administrationDate = administrationDate;
        this.baselineTScore = baselineTScore;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getPatientId() {
        return patientId;
    }

    public void setPatientId(String patientId) {
        this.patientId = patientId;
    }

    public LocalDate getAdministrationDate() {
        return administrationDate;
    }

    public void setAdministrationDate(LocalDate administrationDate) {
        this.administrationDate = administrationDate;
    }

    public String getDrugName() {
        return drugName;
    }

    public void setDrugName(String drugName) {
        this.drugName = drugName;
    }

    public Double getBaselineTScore() {
        return baselineTScore;
    }

    public void setBaselineTScore(Double baselineTScore) {
        this.baselineTScore = baselineTScore;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }
}
