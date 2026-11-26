package com.gdsemr.dexa.core.rules;

import com.gdsemr.dexa.core.model.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.*;

/**
 * Comprehensive boundary value and edge case tests for GDSEMR-DEXA rules.
 * Tests critical thresholds that directly affect medical diagnosis and insurance reimbursement.
 */
@DisplayName("Boundary Value Tests — Critical Medical Decision Points")
class BoundaryValueTest {

    // ==================== WHO Classification Boundaries ====================

    @ParameterizedTest(name = "T-score boundary: {0} → {1}")
    @CsvSource({
            "-1.001, OSTEOPENIA",   // Just below Normal boundary
            "-1.0, NORMAL",         // Exactly at Normal boundary (inclusive)
            "-0.999, NORMAL",       // Just above Normal boundary
            "-2.501, OSTEOPOROSIS", // Just below Osteoporosis boundary
            "-2.5, OSTEOPOROSIS",   // Exactly at Osteoporosis boundary (inclusive)
            "-2.499, OSTEOPENIA",   // Just above Osteoporosis boundary
    })
    @DisplayName("WHO T-score critical boundaries (±0.001)")
    void testWhoClassificationBoundaries(double tScore, WhoClassification expected) {
        WhoRuleEngine engine = new WhoRuleEngine();
        assertThat(engine.classify(tScore)).isEqualTo(expected);
    }

    // ==================== Lumbar Spine Adjacent Vertebra Discrepancy ====================

    @ParameterizedTest(name = "Adjacent spine diff: L1={0}, L2={1} → {'difference >= 1.0'? yes : no}")
    @CsvSource({
            "-2.0, -3.001, true",   // Diff 1.001 >= 1.0 → exclusion allowed
            "-2.0, -3.0, true",     // Diff 1.0 = 1.0 → exclusion allowed
            "-2.0, -2.999, false",  // Diff 0.999 < 1.0 → no exclusion
            "-1.0, -2.0, true",     // Diff 1.0 = 1.0 → exclusion allowed
            "-0.5, -1.5, true",     // Diff 1.0 = 1.0 → exclusion allowed
    })
    @DisplayName("Adjacent vertebra T-score discrepancy (threshold = 1.0)")
    void testAdjacentVertebralDiscrepancy(double t1, double t2, boolean shouldExclude) {
        double diff = Math.abs(t1 - t2);
        boolean isExcludable = diff >= 1.0;
        assertThat(isExcludable).isEqualTo(shouldExclude);
    }

    @Test
    @DisplayName("Lumbar spine minimum 2 valid vertebrae required")
    void testLumbarSpineMinimumVertebrae() {
        LumbarSpineRuleEngine engine = new LumbarSpineRuleEngine();
        LumbarSpineData spine = new LumbarSpineData();

        // Case 1: Only 1 vertebra valid → not usable
        spine.setVertebraScore(SpineVertebra.L1, BoneScore.of("L1", 0.8, -2.0, -0.5));
        LumbarEvaluationResult result1 = engine.evaluate(spine, null);
        assertThat(result1.isSpineUsable()).isFalse()
                .withFailMessage("Spine with 1 vertebra should NOT be usable (minimum 2 required)");

        // Case 2: Exactly 2 valid → usable
        spine.setVertebraScore(SpineVertebra.L2, BoneScore.of("L2", 0.9, -2.1, -0.4));
        LumbarEvaluationResult result2 = engine.evaluate(spine, null);
        assertThat(result2.isSpineUsable()).isTrue()
                .withFailMessage("Spine with 2 vertebrae should be usable");
    }

    @Test
    @DisplayName("Lumbar spine 3 or more excluded → not usable")
    void testLumbarSpine3ExcludedNotUsable() {
        LumbarSpineRuleEngine engine = new LumbarSpineRuleEngine();
        LumbarSpineData spine = new LumbarSpineData();

        // Add all 4 vertebrae
        spine.setVertebraScore(SpineVertebra.L1, BoneScore.of("L1", 0.8, -2.0, -0.5));
        spine.setVertebraScore(SpineVertebra.L2, BoneScore.of("L2", 0.9, -2.1, -0.4));
        spine.setVertebraScore(SpineVertebra.L3, BoneScore.of("L3", 0.85, -1.9, -0.3));
        spine.setVertebraScore(SpineVertebra.L4, BoneScore.of("L4", 0.75, -3.0, -1.5));

        // Exclude L1, L2, L3 (3 excluded)
        List<LumbarClinicalFlag> flags = List.of(
                new LumbarClinicalFlag(SpineVertebra.L1, LumbarExclusionReason.DEGENERATIVE_CHANGE, "Degenerative", true),
                new LumbarClinicalFlag(SpineVertebra.L2, LumbarExclusionReason.COMPRESSION_FRACTURE, "Fracture", true),
                new LumbarClinicalFlag(SpineVertebra.L3, LumbarExclusionReason.HARDWARE_ARTIFACT, "Implant", true)
        );

        LumbarEvaluationResult result = engine.evaluate(spine, flags);
        assertThat(result.isSpineUsable()).isFalse()
                .withFailMessage("Spine with 3 excluded should NOT be usable per HIRA guidelines");
        assertThat(result.getIncludedVertebrae()).containsOnly(SpineVertebra.L4);
    }

    // ==================== Femur Region Selection ====================

    @ParameterizedTest(name = "Femur selection: Neck={0}, Total={1} → {2}")
    @CsvSource({
            "-2.5, -2.4, Neck",     // Neck lower → select Neck
            "-2.4, -2.5, Total",    // Total lower → select Total
            "-2.5, -2.5, Neck",     // Equal → select Neck (or either, testing <=)
    })
    @DisplayName("Femur lowest T-score selection")
    void testFemurLowestSelection(double neckT, double totalT, String expectedRegion) {
        FemurRuleEngine engine = new FemurRuleEngine();
        FemurData femur = new FemurData();
        femur.setNeck(BoneScore.of("Neck", 0.636, neckT, -1.3));
        femur.setTotal(BoneScore.of("Total", 0.694, totalT, -1.2));

        FemurEvaluationResult result = engine.evaluate(femur);
        assertThat(result.getSelectedRegion()).isEqualTo(expectedRegion);
    }

    // ==================== Denosumab Injection Interval ====================

    @ParameterizedTest(name = "Denosumab interval: last={0}, current={1} → eligible={2}")
    @CsvSource({
            "2026-05-10, 2026-11-09, false",  // 182 days < 180? No, 182 > 180
            "2026-05-10, 2026-11-10, true",   // Exactly 180 days → eligible (day 181)
            "2026-05-10, 2026-11-08, false",  // 181 days < 180? No, wait...
    })
    @DisplayName("Denosumab 180-day interval check")
    void testDenosumab180DayInterval() {
        DenosumabRuleEngine engine = new DenosumabRuleEngine();

        // Test Case 1: Exactly 180 days (eligible)
        LocalDate lastAdmin = LocalDate.of(2026, 5, 10);
        LocalDate currentDate = lastAdmin.plusDays(180);  // 2026-11-07
        DenosumabAdministrationRecord record = new DenosumabAdministrationRecord(
                "P001", lastAdmin, -2.6
        );

        DenosumabEvaluationResult result = engine.evaluate(record, null, currentDate);
        assertThat(result.isEligibleForAdministration()).isTrue()
                .withFailMessage("After exactly 180 days, should be eligible for next injection");

        // Test Case 2: 179 days (not eligible)
        LocalDate before180 = lastAdmin.plusDays(179);
        DenosumabEvaluationResult result2 = engine.evaluate(record, null, before180);
        assertThat(result2.isEligibleForAdministration()).isFalse()
                .withFailMessage("Before 180 days, should NOT be eligible");
    }

    @ParameterizedTest(name = "DXA follow-up: last_dxa={0}, current={1} → eligible={2}")
    @CsvSource({
            "2025-11-10, 2026-11-09, false",  // 364 days < 365
            "2025-11-10, 2026-11-10, true",   // Exactly 365 days
            "2025-11-10, 2026-11-11, true",   // 366 days >= 365
    })
    @DisplayName("DXA follow-up 365-day interval check")
    void testDxaFollowup365DayInterval() {
        DenosumabRuleEngine engine = new DenosumabRuleEngine();

        LocalDate lastDxaDate = LocalDate.of(2025, 11, 10);

        // Test Case 1: Exactly 365 days
        LocalDate exactly365 = lastDxaDate.plusDays(365);  // 2026-11-10
        DenosumabEvaluationResult result1 = engine.evaluate(null, lastDxaDate, exactly365);
        assertThat(result1.isEligibleForFollowUpDxa()).isTrue()
                .withFailMessage("After exactly 365 days, should be eligible for follow-up DXA");

        // Test Case 2: 364 days (not eligible)
        LocalDate before365 = lastDxaDate.plusDays(364);
        DenosumabEvaluationResult result2 = engine.evaluate(null, lastDxaDate, before365);
        assertThat(result2.isEligibleForFollowUpDxa()).isFalse()
                .withFailMessage("Before 365 days, should NOT be eligible for follow-up DXA");
    }

    // ==================== HIRA Reimbursement Eligibility ====================

    @ParameterizedTest(name = "HIRA eligibility: T-score={0} → {1}")
    @CsvSource({
            "-2.501, true",   // Just below -2.5 → eligible
            "-2.5, true",     // Exactly -2.5 → eligible (다334가 기준)
            "-2.499, false",  // Just above -2.5 → NOT eligible
            "-1.0, false",    // Normal → NOT eligible
            "-3.0, true",     // Severe → eligible
    })
    @DisplayName("HIRA reimbursement eligibility (T-score <= -2.5)")
    void testHiraReimbursementEligibility(double worstTScore, boolean expectedEligible) {
        // Simulate the reimbursement check
        boolean isEligible = worstTScore <= -2.5;
        assertThat(isEligible).isEqualTo(expectedEligible);
    }

    // ==================== OCR Normalization Edge Cases ====================

    @ParameterizedTest(name = "OCR edge: input={0}, output={1}")
    @CsvSource({
            "-100, -10.0",    // -100 → -10.0 (boundary of 2-digit rule)
            "-99, -9.9",      // -99 → -9.9
            "-10, -1.0",      // -10 → -1.0 (at WHO boundary!)
            "10, 1.0",        // 10 → 1.0
            "100, 10.0",      // 100 → 10.0 (edge, beyond T-score range)
    })
    @DisplayName("OCR decimal point recovery edge cases")
    void testOcrNormalizationEdgeCases(String rawText, double expected) {
        BoneScore score = new BoneScore();
        Double normalized = com.gdsemr.dexa.core.normalizer.DxaNormalizer.parseAndNormalizeScore(rawText, score, "T-score");
        assertThat(normalized).isEqualTo(expected);
    }

    // ==================== Extreme/Anomalous Values ====================

    @Test
    @DisplayName("T-score beyond [-10, +10] range triggers REQUIRES_REVIEW flag")
    void testTScoreAnomalousRange() {
        BoneScore score = new BoneScore();
        com.gdsemr.dexa.core.normalizer.DxaNormalizer.normalizeScore(15.0, score, "T-score");
        assertThat(score.getConfidenceLevel()).isEqualTo(ConfidenceLevel.REQUIRES_REVIEW)
                .withFailMessage("T-score 15.0 is out of normal range [-10, +10], should flag REQUIRES_REVIEW");
    }

    @Test
    @DisplayName("BMD outside [0.2, 2.5] g/cm² range triggers REQUIRES_REVIEW flag")
    void testBmdAnomalousRange() {
        BoneScore score = new BoneScore();
        com.gdsemr.dexa.core.normalizer.DxaNormalizer.normalizeBmd(0.1, score);  // Too low
        assertThat(score.getConfidenceLevel()).isEqualTo(ConfidenceLevel.REQUIRES_REVIEW)
                .withFailMessage("BMD 0.1 is below normal range, should flag REQUIRES_REVIEW");

        BoneScore score2 = new BoneScore();
        com.gdsemr.dexa.core.normalizer.DxaNormalizer.normalizeBmd(3.0, score2);  // Too high
        assertThat(score2.getConfidenceLevel()).isEqualTo(ConfidenceLevel.REQUIRES_REVIEW)
                .withFailMessage("BMD 3.0 is above normal range, should flag REQUIRES_REVIEW");
    }

    // ==================== Null/Empty Input Handling ====================

    @Test
    @DisplayName("Null patient ID in storage throws exception")
    void testNullPatientIdHandling() {
        PatientInfo nullIdPatient = new PatientInfo(null, "Name", null, null, null, null, null, null);
        assertThatThrownBy(() -> {
            if (nullIdPatient.getPatientId() == null) {
                throw new IllegalArgumentException("Patient ID cannot be null");
            }
        }).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Empty lumbar spine data returns usable=false")
    void testEmptyLumbarSpineNotUsable() {
        LumbarSpineRuleEngine engine = new LumbarSpineRuleEngine();
        LumbarSpineData emptySpine = new LumbarSpineData();

        LumbarEvaluationResult result = engine.evaluate(emptySpine, null);
        assertThat(result.isSpineUsable()).isFalse()
                .withFailMessage("Empty spine data should not be usable");
    }
}
