package com.gdsemr.dexa.core.model;

import java.util.*;

/**
 * Result of evaluating AP Spine according to HIRA guidelines.
 */
public class LumbarEvaluationResult {
    private boolean isSpineUsable = true;
    private Set<SpineVertebra> includedVertebrae = new HashSet<>();
    private Set<SpineVertebra> excludedVertebrae = new HashSet<>();
    private Map<SpineVertebra, LumbarClinicalFlag> exclusionFlags = new EnumMap<>(SpineVertebra.class);
    private SpineCombination selectedCombination;
    private BoneScore selectedScore;
    private boolean cutRiskAlert = false;
    private List<String> warnings = new ArrayList<>();
    private String auditRationale = "";

    public LumbarEvaluationResult() {
    }

    public boolean isSpineUsable() {
        return isSpineUsable;
    }

    public void setSpineUsable(boolean spineUsable) {
        isSpineUsable = spineUsable;
    }

    public Set<SpineVertebra> getIncludedVertebrae() {
        return includedVertebrae;
    }

    public void setIncludedVertebrae(Set<SpineVertebra> includedVertebrae) {
        this.includedVertebrae = includedVertebrae != null ? includedVertebrae : new HashSet<>();
    }

    public Set<SpineVertebra> getExcludedVertebrae() {
        return excludedVertebrae;
    }

    public void setExcludedVertebrae(Set<SpineVertebra> excludedVertebrae) {
        this.excludedVertebrae = excludedVertebrae != null ? excludedVertebrae : new HashSet<>();
    }

    public Map<SpineVertebra, LumbarClinicalFlag> getExclusionFlags() {
        return exclusionFlags;
    }

    public void setExclusionFlags(Map<SpineVertebra, LumbarClinicalFlag> exclusionFlags) {
        this.exclusionFlags = exclusionFlags != null ? exclusionFlags : new EnumMap<>(SpineVertebra.class);
    }

    public SpineCombination getSelectedCombination() {
        return selectedCombination;
    }

    public void setSelectedCombination(SpineCombination selectedCombination) {
        this.selectedCombination = selectedCombination;
    }

    public BoneScore getSelectedScore() {
        return selectedScore;
    }

    public void setSelectedScore(BoneScore selectedScore) {
        this.selectedScore = selectedScore;
    }

    public boolean isCutRiskAlert() {
        return cutRiskAlert;
    }

    public void setCutRiskAlert(boolean cutRiskAlert) {
        this.cutRiskAlert = cutRiskAlert;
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

    public String getAuditRationale() {
        return auditRationale;
    }

    public void setAuditRationale(String auditRationale) {
        this.auditRationale = auditRationale;
    }
}
