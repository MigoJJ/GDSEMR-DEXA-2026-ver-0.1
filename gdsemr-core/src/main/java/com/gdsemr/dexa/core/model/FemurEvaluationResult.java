package com.gdsemr.dexa.core.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Result of evaluating Femur according to HIRA guidelines.
 * Standard criteria: Lowest between Total and Neck.
 * (Ward's triangle and Trochanter single measurements are rejected).
 */
public class FemurEvaluationResult {
    private String selectedRegion; // "Neck" or "Total"
    private BoneScore selectedScore;
    private BoneScore neckScore;
    private BoneScore totalScore;
    private List<String> warnings = new ArrayList<>();
    private String rationale;

    public FemurEvaluationResult() {
    }

    public String getSelectedRegion() {
        return selectedRegion;
    }

    public void setSelectedRegion(String selectedRegion) {
        this.selectedRegion = selectedRegion;
    }

    public BoneScore getSelectedScore() {
        return selectedScore;
    }

    public void setSelectedScore(BoneScore selectedScore) {
        this.selectedScore = selectedScore;
    }

    public BoneScore getNeckScore() {
        return neckScore;
    }

    public void setNeckScore(BoneScore neckScore) {
        this.neckScore = neckScore;
    }

    public BoneScore getTotalScore() {
        return totalScore;
    }

    public void setTotalScore(BoneScore totalScore) {
        this.totalScore = totalScore;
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

    public String getRationale() {
        return rationale;
    }

    public void setRationale(String rationale) {
        this.rationale = rationale;
    }
}
