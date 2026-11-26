package com.gdsemr.dexa.core.rules;

import com.gdsemr.dexa.core.model.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DecidedRulesTest {

    @Test
    @DisplayName("LUMBAR-ADJ-01: T-score difference >= 1.0 between any two levels (not only adjacent) raises a warning")
    void nonAdjacentDifferenceWarns() {
        LumbarSpineData spine = new LumbarSpineData();
        spine.setVertebraScore(SpineVertebra.L1, BoneScore.of("L1", 0.90, -1.0, -0.5));
        spine.setVertebraScore(SpineVertebra.L2, BoneScore.of("L2", 0.88, -1.5, -0.6));
        spine.setVertebraScore(SpineVertebra.L3, BoneScore.of("L3", 0.86, -2.1, -0.7));
        spine.setVertebraScore(SpineVertebra.L4, BoneScore.of("L4", 0.85, -2.0, -0.8));
        spine.setCombinationScore(SpineCombination.L1_L4, BoneScore.of("L1-L4", 0.86, -1.6, -0.6));

        LumbarEvaluationResult r = new LumbarSpineRuleEngine().evaluate(spine, null);

        assertThat(r.getWarnings()).anyMatch(w -> w.contains("L1") && w.contains("L3") && w.contains("1.1"));
    }

    @Test
    @DisplayName("LUMBAR-EXCL-02: exclusion without a documented detail is not applied")
    void exclusionWithoutDetailNotApplied() {
        LumbarSpineData spine = new LumbarSpineData();
        spine.setVertebraScore(SpineVertebra.L1, BoneScore.of("L1", 0.90, -2.0, -0.5));
        spine.setVertebraScore(SpineVertebra.L2, BoneScore.of("L2", 0.88, -2.1, -0.6));
        spine.setVertebraScore(SpineVertebra.L3, BoneScore.of("L3", 0.86, -2.2, -0.7));
        spine.setVertebraScore(SpineVertebra.L4, BoneScore.of("L4", 0.75, -3.5, -1.2));
        spine.setCombinationScore(SpineCombination.L1_L3, BoneScore.of("L1-L3", 0.87, -2.1, -0.4));
        List<LumbarClinicalFlag> flags = List.of(
                new LumbarClinicalFlag(SpineVertebra.L4, LumbarExclusionReason.DEGENERATIVE_CHANGE, "  ", true));

        LumbarEvaluationResult r = new LumbarSpineRuleEngine().evaluate(spine, flags);

        assertThat(r.getExcludedVertebrae()).isEmpty();
        assertThat(r.getWarnings()).anyMatch(w -> w.contains("배제 보류"));
    }

    @Test
    @DisplayName("DMAB-EARLY-01: denosumab 20 days early is accepted only with a documented reason")
    void denosumabEarlyWithinWindow() {
        DenosumabRuleEngine engine = new DenosumabRuleEngine();
        LocalDate last = LocalDate.of(2026, 1, 1);
        DenosumabAdministrationRecord rec = new DenosumabAdministrationRecord("P", last, -2.5);
        LocalDate today = last.plusDays(160);

        assertThat(engine.evaluate(rec, null, today, true).isEligibleForAdministration()).isTrue();
        assertThat(engine.evaluate(rec, null, today, false).isEligibleForAdministration()).isFalse();
    }

    @Test
    @DisplayName("DMAB-EARLY-01: denosumab 30 days early is not accepted even with a reason")
    void denosumabEarlyBeyondWindow() {
        DenosumabRuleEngine engine = new DenosumabRuleEngine();
        LocalDate last = LocalDate.of(2026, 1, 1);
        DenosumabAdministrationRecord rec = new DenosumabAdministrationRecord("P", last, -2.5);

        assertThat(engine.evaluate(rec, null, last.plusDays(150), true).isEligibleForAdministration()).isFalse();
    }

    @Test
    @DisplayName("SCAN-EARLY-01: DXA follow-up 25 days early is accepted only with a documented reason")
    void dxaEarlyWithinWindow() {
        DenosumabRuleEngine engine = new DenosumabRuleEngine();
        LocalDate lastDxa = LocalDate.of(2026, 1, 1);
        LocalDate today = lastDxa.plusDays(340);

        assertThat(engine.evaluate(null, lastDxa, today, true).isEligibleForFollowUpDxa()).isTrue();
        assertThat(engine.evaluate(null, lastDxa, today, false).isEligibleForFollowUpDxa()).isFalse();
    }

    @Test
    @DisplayName("Report: resident registration number is masked in the printed patient ID")
    void reportMasksResidentNumber() {
        assertThat(DxaInterpretationEngine.maskPatientId("000000-0000000")).isEqualTo("000000-*******");
        assertThat(DxaInterpretationEngine.maskPatientId("P999")).isEqualTo("P999");
    }

    @Test
    @DisplayName("Audit rationale states that discrepancies exist when warnings are raised, not 'no deviation'")
    void rationaleReflectsDiscrepancy() {
        LumbarSpineData spine = new LumbarSpineData();
        spine.setVertebraScore(SpineVertebra.L1, BoneScore.of("L1", 0.90, 0.2, 0.3));
        spine.setVertebraScore(SpineVertebra.L2, BoneScore.of("L2", 0.88, 0.4, 0.5));
        spine.setVertebraScore(SpineVertebra.L3, BoneScore.of("L3", 0.86, -0.2, 0.0));
        spine.setVertebraScore(SpineVertebra.L4, BoneScore.of("L4", 0.85, -1.0, -0.8));
        spine.setCombinationScore(SpineCombination.L1_L4, BoneScore.of("L1-L4", 0.86, -0.2, -0.2));
        LumbarEvaluationResult r = new LumbarSpineRuleEngine().evaluate(spine, null);
        assertThat(r.getAuditRationale()).contains("의사 확인이 필요").doesNotContain("골편차(>=1.0)나");
    }
}
