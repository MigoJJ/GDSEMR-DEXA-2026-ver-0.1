package com.gdsemr.dexa.core.rules;

import com.gdsemr.dexa.core.model.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;

/**
 * Edge case tests for real-world scenarios that could occur in clinical practice.
 * Tests unusual but valid combinations that may confuse the algorithm.
 */
@DisplayName("Edge Case Tests — Real-World Clinical Scenarios")
class EdgeCaseTest {

    // ==================== Single Vertebra Cases ====================

    @Test
    @DisplayName("Only L1 available (1 vertebra) → spine not usable")
    void testOnlyOneVertebra() {
        LumbarSpineRuleEngine engine = new LumbarSpineRuleEngine();
        LumbarSpineData spine = new LumbarSpineData();
        spine.setVertebraScore(SpineVertebra.L1, BoneScore.of("L1", 0.8, -2.0, -0.5));

        LumbarEvaluationResult result = engine.evaluate(spine, null);
        assertThat(result.isSpineUsable()).isFalse()
                .withFailMessage("Single vertebra should not be usable (minimum 2 required)");
        assertThat(result.getIncludedVertebrae()).containsOnly(SpineVertebra.L1);
        assertThat(result.getWarnings()).anyMatch(w -> w.contains("최소 기준"));
    }

    // ==================== All Four Vertebrae Same T-score ====================

    @Test
    @DisplayName("All 4 vertebrae have identical T-scores (perfect symmetry)")
    void testAllVertebraeIdenticalScores() {
        LumbarSpineRuleEngine engine = new LumbarSpineRuleEngine();
        LumbarSpineData spine = new LumbarSpineData();

        double uniformT = -2.3;
        spine.setVertebraScore(SpineVertebra.L1, BoneScore.of("L1", 0.85, uniformT, -0.4));
        spine.setVertebraScore(SpineVertebra.L2, BoneScore.of("L2", 0.85, uniformT, -0.4));
        spine.setVertebraScore(SpineVertebra.L3, BoneScore.of("L3", 0.85, uniformT, -0.4));
        spine.setVertebraScore(SpineVertebra.L4, BoneScore.of("L4", 0.85, uniformT, -0.4));
        spine.setCombinationScore(SpineCombination.L1_L4, BoneScore.of("L1-L4", 0.85, uniformT, -0.4));

        LumbarEvaluationResult result = engine.evaluate(spine, null);
        assertThat(result.isSpineUsable()).isTrue();
        assertThat(result.getSelectedCombination()).isEqualTo(SpineCombination.L1_L4);
        assertThat(result.getIncludedVertebrae()).hasSize(4);
        assertThat(result.getExcludedVertebrae()).isEmpty();
    }

    // ==================== Extreme T-score Variance (1.5 difference) ====================

    @Test
    @DisplayName("Discrepancy L3 vs L4 (1.3) without user confirmation: not excluded, warning only")
    void testDiscrepancyWithoutConfirmationNotExcluded() {
        LumbarSpineRuleEngine engine = new LumbarSpineRuleEngine();
        LumbarEvaluationResult result = engine.evaluate(discrepancySpine(), null);

        assertThat(result.getExcludedVertebrae()).isEmpty();
        assertThat(result.getSelectedCombination()).isEqualTo(SpineCombination.L1_L4);
        assertThat(result.isSpineUsable()).isTrue();
        assertThat(result.getWarnings()).anyMatch(w -> w.contains("편차"));
    }

    @Test
    @DisplayName("Discrepancy L3 vs L4 (1.3) after user confirmation: L4 excluded, L1-L3 used")
    void testDiscrepancyExcludedAfterUserConfirmation() {
        LumbarSpineRuleEngine engine = new LumbarSpineRuleEngine();
        List<LumbarClinicalFlag> flags = List.of(
                new LumbarClinicalFlag(SpineVertebra.L4, LumbarExclusionReason.T_SCORE_DISCREPANCY, "판독의 확인: 편차 확인 후 제외", true));
        LumbarEvaluationResult result = engine.evaluate(discrepancySpine(), flags);

        assertThat(result.getExcludedVertebrae()).containsOnly(SpineVertebra.L4);
        assertThat(result.getSelectedCombination()).isEqualTo(SpineCombination.L1_L3);
        assertThat(result.isSpineUsable()).isTrue();
    }

    private static LumbarSpineData discrepancySpine() {
        LumbarSpineData spine = new LumbarSpineData();
        spine.setVertebraScore(SpineVertebra.L1, BoneScore.of("L1", 0.90, -2.0, -0.1));
        spine.setVertebraScore(SpineVertebra.L2, BoneScore.of("L2", 0.88, -2.1, -0.2));
        spine.setVertebraScore(SpineVertebra.L3, BoneScore.of("L3", 0.86, -2.2, -0.3));
        spine.setVertebraScore(SpineVertebra.L4, BoneScore.of("L4", 0.75, -3.5, -1.2));
        spine.setCombinationScore(SpineCombination.L1_L4, BoneScore.of("L1-L4", 0.84, -2.2, -0.6));
        spine.setCombinationScore(SpineCombination.L1_L3, BoneScore.of("L1-L3", 0.87, -2.1, -0.4));
        return spine;
    }

    // ==================== Femur Missing Regions ====================

    @Test
    @DisplayName("Femur: Only Neck available (Total missing) → use Neck")
    void testFemurOnlyNeck() {
        FemurRuleEngine engine = new FemurRuleEngine();
        FemurData femur = new FemurData();
        femur.setNeck(BoneScore.of("Neck", 0.636, -2.5, -1.3));
        femur.setTotal(null);  // Missing

        FemurEvaluationResult result = engine.evaluate(femur);
        assertThat(result.getSelectedRegion()).isEqualTo("Neck");
        assertThat(result.getRationale()).contains("Total 측정치가 없어");
    }

    @Test
    @DisplayName("Femur: Only Total available (Neck missing) → use Total")
    void testFemurOnlyTotal() {
        FemurRuleEngine engine = new FemurRuleEngine();
        FemurData femur = new FemurData();
        femur.setNeck(null);  // Missing
        femur.setTotal(BoneScore.of("Total", 0.694, -2.3, -1.2));

        FemurEvaluationResult result = engine.evaluate(femur);
        assertThat(result.getSelectedRegion()).isEqualTo("Total");
        assertThat(result.getRationale()).contains("Neck 측정치가 없어");
    }

    @Test
    @DisplayName("Femur: Both Neck and Total missing → warning only")
    void testFemurBothMissing() {
        FemurRuleEngine engine = new FemurRuleEngine();
        FemurData femur = new FemurData();
        femur.setNeck(null);
        femur.setTotal(null);

        FemurEvaluationResult result = engine.evaluate(femur);
        assertThat(result.getWarnings()).anyMatch(w -> w.contains("유효한 T-score가 모두 누락"));
    }

    // ==================== Ward's & Trochanter Lower Than Standard Regions ====================

    @Test
    @DisplayName("Ward's T-score lower than Neck/Total → warning (not diagnostic)")
    void testWardsLowerNotUsed() {
        FemurRuleEngine engine = new FemurRuleEngine();
        FemurData femur = new FemurData();

        femur.setNeck(BoneScore.of("Neck", 0.636, -2.0, -1.3));
        femur.setTotal(BoneScore.of("Total", 0.694, -1.9, -1.2));
        femur.setWards(BoneScore.of("Wards", 0.500, -3.5, -1.8));  // Much lower!

        FemurEvaluationResult result = engine.evaluate(femur);

        // Should select Neck (T-2.0, the lowest standard region)
        assertThat(result.getSelectedRegion()).isEqualTo("Neck");
        assertThat(result.getSelectedScore().getTScore()).isEqualTo(-2.0);

        // But warning about Ward's
        assertThat(result.getWarnings()).anyMatch(w -> w.contains("Ward's"))
                .withFailMessage("Should warn that Ward's (T-3.5) is lower but not diagnostic");
    }

    // ==================== Three Vertebrae Excluded Edge Cases ====================

    @Test
    @DisplayName("Exactly 3 excluded out of 4 → spine not usable (boundary condition)")
    void testExactly3ExcludedNotUsable() {
        LumbarSpineRuleEngine engine = new LumbarSpineRuleEngine();
        LumbarSpineData spine = new LumbarSpineData();

        spine.setVertebraScore(SpineVertebra.L1, BoneScore.of("L1", 0.8, -2.0, -0.5));
        spine.setVertebraScore(SpineVertebra.L2, BoneScore.of("L2", 0.9, -2.1, -0.4));
        spine.setVertebraScore(SpineVertebra.L3, BoneScore.of("L3", 0.85, -1.9, -0.3));
        spine.setVertebraScore(SpineVertebra.L4, BoneScore.of("L4", 0.75, -3.0, -1.5));

        // Exclude L2, L3, L4 (3 excluded)
        List<LumbarClinicalFlag> flags = List.of(
                new LumbarClinicalFlag(SpineVertebra.L2, LumbarExclusionReason.DEGENERATIVE_CHANGE, "Deg", true),
                new LumbarClinicalFlag(SpineVertebra.L3, LumbarExclusionReason.COMPRESSION_FRACTURE, "Frac", true),
                new LumbarClinicalFlag(SpineVertebra.L4, LumbarExclusionReason.HARDWARE_ARTIFACT, "Implant", true)
        );

        LumbarEvaluationResult result = engine.evaluate(spine, flags);
        assertThat(result.isSpineUsable()).isFalse()
                .withFailMessage("3 excluded (boundary) should make spine not usable");
    }

    @Test
    @DisplayName("Exactly 2 excluded out of 4 → spine usable with L1-L3 or L2-L4")
    void testExactly2ExcludedUsable() {
        LumbarSpineRuleEngine engine = new LumbarSpineRuleEngine();
        LumbarSpineData spine = new LumbarSpineData();

        spine.setVertebraScore(SpineVertebra.L1, BoneScore.of("L1", 0.8, -2.0, -0.5));
        spine.setVertebraScore(SpineVertebra.L2, BoneScore.of("L2", 0.9, -2.1, -0.4));
        spine.setVertebraScore(SpineVertebra.L3, BoneScore.of("L3", 0.85, -2.0, -0.3));
        spine.setVertebraScore(SpineVertebra.L4, BoneScore.of("L4", 0.75, -3.0, -1.5));

        spine.setCombinationScore(SpineCombination.L1_L2, BoneScore.of("L1-L2", 0.85, -2.05, -0.4));

        // Exclude L3, L4 (2 excluded)
        List<LumbarClinicalFlag> flags = List.of(
                new LumbarClinicalFlag(SpineVertebra.L3, LumbarExclusionReason.COMPRESSION_FRACTURE, "Frac", true),
                new LumbarClinicalFlag(SpineVertebra.L4, LumbarExclusionReason.HARDWARE_ARTIFACT, "Implant", true)
        );

        LumbarEvaluationResult result = engine.evaluate(spine, flags);
        assertThat(result.isSpineUsable()).isTrue()
                .withFailMessage("2 excluded should allow spine to be usable with L1-L2");
        assertThat(result.getIncludedVertebrae()).containsExactlyInAnyOrder(SpineVertebra.L1, SpineVertebra.L2);
    }

    // ==================== Denosumab: Multiple Prior Doses ====================

    @Test
    @DisplayName("Denosumab: 3rd dose eligible after 2nd dose 180+ days ago")
    void testMultipleDenosumabDoses() {
        DenosumabRuleEngine engine = new DenosumabRuleEngine();

        LocalDate dose1 = LocalDate.of(2026, 1, 1);
        LocalDate dose2 = dose1.plusDays(180);  // 2026-07-01
        LocalDate dose3Check = dose2.plusDays(180);  // 2026-12-30

        DenosumabAdministrationRecord lastRecord = new DenosumabAdministrationRecord("P001", dose2, -2.6);

        DenosumabEvaluationResult result = engine.evaluate(lastRecord, null, dose3Check);
        assertThat(result.isEligibleForAdministration()).isTrue()
                .withFailMessage("3rd dose should be eligible 180 days after 2nd dose");
        assertThat(result.getDaysSinceLastAdministration()).isEqualTo(180L);
    }

    // ==================== DXA Timing: Combined Constraints ====================

    @Test
    @DisplayName("DXA follow-up: 365 days from prior, but only 160 days since last denosumab → not eligible")
    void testDxaFollowupTwoConstraints() {
        DenosumabRuleEngine engine = new DenosumabRuleEngine();

        LocalDate lastDxa = LocalDate.of(2025, 11, 10);
        LocalDate lastDenosumab = LocalDate.of(2026, 6, 10);  // 182 days before check
        LocalDate checkDate = LocalDate.of(2026, 11, 10);     // 365 days after DXA

        DenosumabAdministrationRecord record = new DenosumabAdministrationRecord("P001", lastDenosumab, -2.5);

        DenosumabEvaluationResult result = engine.evaluate(record, lastDxa, checkDate);

        // 365 days since DXA? YES (11/10/25 → 11/10/26)
        // 180 days since denosumab? YES (6/10 → 12/8)... wait, let me recalculate
        // 6/10 + 180 days = 12/8, so 11/10 is BEFORE that
        // So: meets DXA interval but NOT denosumab interval...

        // Actually, let me recalculate:
        // lastDenosumab = 2026-06-10
        // checkDate = 2026-11-10
        // Days between = 153 days (June 10 to Nov 10)
        // This is LESS than 180 days!

        assertThat(result.isEligibleForFollowUpDxa()).isFalse()
                .withFailMessage("DXA not eligible because only 153 days since denosumab (need 180)");
        assertThat(result.getAlerts()).anyMatch(a -> a.contains("최소 6개월"));
    }

    // ==================== WHO Classification Edge: T = -2.5 Exactly ====================

    @Test
    @DisplayName("T-score exactly -2.5: threshold between osteopenia and osteoporosis")
    void testTScore_Exact_Minus2_5() {
        WhoRuleEngine engine = new WhoRuleEngine();

        Double tScore = -2.5;
        WhoClassification classification = engine.classify(tScore);

        assertThat(classification).isEqualTo(WhoClassification.OSTEOPOROSIS)
                .withFailMessage("T-score exactly -2.5 should be classified as OSTEOPOROSIS per WHO/다334가");
    }

    // ==================== Null/Empty Denosumab History ====================

    @Test
    @DisplayName("Denosumab: First dose (no prior history) is always eligible")
    void testDenosumabFirstDoseAlwaysEligible() {
        DenosumabRuleEngine engine = new DenosumabRuleEngine();

        DenosumabEvaluationResult result = engine.evaluate(null, null, LocalDate.now());

        assertThat(result.isEligibleForAdministration()).isTrue()
                .withFailMessage("First denosumab dose should always be eligible");
        assertThat(result.isEarlyAdministrationRisk()).isFalse();
    }

    // ==================== Lumbar Combination Selection Logic ====================

    @Test
    @DisplayName("HIRA Notice 2025-132: After excluding L2 and L4 with valid reasons, non-contiguous L1 and L3 are evaluated by T-score average")
    void testLumbarCombinationAfterExclusion() {
        LumbarSpineRuleEngine engine = new LumbarSpineRuleEngine();
        LumbarSpineData spine = new LumbarSpineData();

        spine.setVertebraScore(SpineVertebra.L1, BoneScore.of("L1", 0.8, -2.0, -0.5));
        spine.setVertebraScore(SpineVertebra.L2, BoneScore.of("L2", 0.9, -2.1, -0.4));
        spine.setVertebraScore(SpineVertebra.L3, BoneScore.of("L3", 0.85, -2.0, -0.3));
        spine.setVertebraScore(SpineVertebra.L4, BoneScore.of("L4", 0.75, -3.0, -1.5));

        List<LumbarClinicalFlag> flags = List.of(
                new LumbarClinicalFlag(SpineVertebra.L2, LumbarExclusionReason.DEGENERATIVE_CHANGE, "Deg", true),
                new LumbarClinicalFlag(SpineVertebra.L4, LumbarExclusionReason.HARDWARE_ARTIFACT, "Implant", true)
        );

        LumbarEvaluationResult result = engine.evaluate(spine, flags);

        assertThat(result.getIncludedVertebrae()).containsExactlyInAnyOrder(SpineVertebra.L1, SpineVertebra.L3);
        assertThat(result.isSpineUsable()).isTrue();
        assertThat(result.getSelectedCombination()).isNull();
        assertThat(result.getSelectedScore().getTScore()).isEqualTo(-2.0);
        assertThat(result.getMeanTScore()).isEqualTo(-2.0);
        assertThat(result.getReferenceCompositeScore()).isNull();
    }
}
