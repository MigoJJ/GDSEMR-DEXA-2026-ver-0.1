package com.gdsemr.dexa.core.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Complete parsed and normalized data payload representing a DEXA scan sheet.
 */
public class DxaScanData {
    private PatientInfo patient = new PatientInfo();
    private DxaExamInfo exam = new DxaExamInfo();
    private LumbarSpineData lumbarSpine = new LumbarSpineData();
    private FemurData femur = new FemurData();
    private Map<String, String> rawExtractedFields = new HashMap<>();
    private List<String> warnings = new ArrayList<>();

    public DxaScanData() {
    }

    public PatientInfo getPatient() {
        return patient;
    }

    public void setPatient(PatientInfo patient) {
        this.patient = patient;
    }

    public DxaExamInfo getExam() {
        return exam;
    }

    public void setExam(DxaExamInfo exam) {
        this.exam = exam;
    }

    public LumbarSpineData getLumbarSpine() {
        return lumbarSpine;
    }

    public void setLumbarSpine(LumbarSpineData lumbarSpine) {
        this.lumbarSpine = lumbarSpine;
    }

    public FemurData getFemur() {
        return femur;
    }

    public void setFemur(FemurData femur) {
        this.femur = femur;
    }

    public Map<String, String> getRawExtractedFields() {
        return rawExtractedFields;
    }

    public void setRawExtractedFields(Map<String, String> rawExtractedFields) {
        this.rawExtractedFields = rawExtractedFields != null ? rawExtractedFields : new HashMap<>();
    }

    public List<String> getWarnings() {
        return warnings;
    }

    public void setWarnings(List<String> warnings) {
        this.warnings = warnings != null ? warnings : new ArrayList<>();
    }

    public void addWarning(String warning) {
        if (this.warnings == null) {
            this.warnings = new ArrayList<>();
        }
        this.warnings.add(warning);
    }
}
