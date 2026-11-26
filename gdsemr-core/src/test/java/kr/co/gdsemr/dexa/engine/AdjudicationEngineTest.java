package kr.co.gdsemr.dexa.engine;

import kr.co.gdsemr.dexa.engine.AdjudicationEngine.*;
import kr.co.gdsemr.dexa.engine.SpineAdjudicator.SpineEvaluationResult;
import kr.co.gdsemr.dexa.engine.TherapyScheduleChecker.ScheduleCheckResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AdjudicationEngineTest {

    private final AdjudicationEngine engine = new AdjudicationEngine();
    private final SpineAdjudicator spineAdjudicator = new SpineAdjudicator();

    @Test
    @DisplayName("yay.pdf OCR -25 (needsManualFix=true) elevates claimRiskLevel to HIGH for mandatory review")
    void testYayPdfWithNeedsManualFixSetsHighRisk() {
        // Spine: normal 4 levels (mean T = -2.4)
        List<SpineAdjudicator.SpineMeasurement> spineMeasurements = List.of(
                new SpineAdjudicator.SpineMeasurement("L1", 0.788, -2.4, false),
                new SpineAdjudicator.SpineMeasurement("L2", 0.874, -2.1, false),
                new SpineAdjudicator.SpineMeasurement("L3", 0.931, -2.2, false),
                new SpineAdjudicator.SpineMeasurement("L4", 0.845, -2.8, false)
        );
        SpineEvaluationResult spineResult = spineAdjudicator.evaluate(spineMeasurements, null);

        // Femur: Neck normalized from -25 to -2.5, flagged with needsManualFix = true
        List<FemurMeasurement> femurMeasurements = List.of(
                new FemurMeasurement("NECK", 0.636, -2.5, true), // needsManualFix = true
                new FemurMeasurement("TOTAL", 0.694, -2.3, false)
        );

        AdjudicationOutput output = engine.adjudicate(spineResult, femurMeasurements, null);

        // Verify diagnostic selection: lowest is Neck (-2.5) -> Osteoporosis
        assertThat(output.femurRefRegion()).isEqualTo("NECK");
        assertThat(output.femurTScore()).isEqualTo(-2.5);
        assertThat(output.lowestDiagnosticTScore()).isEqualTo(-2.5);
        assertThat(output.whoClassification()).isEqualTo(WhoClassification.OSTEOPOROSIS);

        // Verify risk escalation: needsManualFix triggers HIGH risk
        assertThat(output.claimRiskLevel()).isEqualTo(ClaimRiskLevel.HIGH);
        assertThat(output.warnings()).anyMatch(w -> w.contains("NECK 부위 수치에 OCR/수동 검수 플래그가 있습니다"));
    }

    @Test
    @DisplayName("yay.pdf verified by physician (needsManualFix=false) results in LOW claim risk")
    void testYayPdfVerifiedWithoutManualFixSetsLowRisk() {
        List<SpineAdjudicator.SpineMeasurement> spineMeasurements = List.of(
                new SpineAdjudicator.SpineMeasurement("L1", 0.788, -2.4, false),
                new SpineAdjudicator.SpineMeasurement("L2", 0.874, -2.1, false),
                new SpineAdjudicator.SpineMeasurement("L3", 0.931, -2.2, false),
                new SpineAdjudicator.SpineMeasurement("L4", 0.845, -2.8, false)
        );
        SpineEvaluationResult spineResult = spineAdjudicator.evaluate(spineMeasurements, null);

        // Both verified
        List<FemurMeasurement> femurMeasurements = List.of(
                new FemurMeasurement("NECK", 0.636, -2.5, false),
                new FemurMeasurement("TOTAL", 0.694, -2.3, false)
        );

        AdjudicationOutput output = engine.adjudicate(spineResult, femurMeasurements, null);

        assertThat(output.lowestDiagnosticTScore()).isEqualTo(-2.5);
        assertThat(output.whoClassification()).isEqualTo(WhoClassification.OSTEOPOROSIS);
        assertThat(output.claimRiskLevel()).isEqualTo(ClaimRiskLevel.LOW);
        assertThat(output.errors()).isEmpty();
        assertThat(output.reimbursementChecklist()).anyMatch(c -> c.contains("골다공증 판정"));
    }

    @Test
    @DisplayName("Standalone Wards/Troch rejected as reference, resulting in error and HIGH risk")
    void testFemurStandaloneWardsTrochRejected() {
        SpineEvaluationResult dummySpine = new SpineEvaluationResult(
                true, "L1-L4", List.of("L1", "L2", "L3", "L4"), List.of(), -1.5, 0.95, List.of(), List.of()
        );

        List<FemurMeasurement> standaloneMeasurements = List.of(
                new FemurMeasurement("WARDS", 0.500, -2.7, false),
                new FemurMeasurement("TROCH", 0.520, -2.6, false)
        );

        FemurEvaluationResult femurEval = engine.evaluateFemur(standaloneMeasurements);
        assertThat(femurEval.validReferenceAvailable()).isFalse();
        assertThat(femurEval.errors()).anyMatch(e -> e.contains("단독 측정값은 대퇴 골밀도 평가 기준으로 인정되지 않습니다"));

        AdjudicationOutput output = engine.adjudicate(dummySpine, standaloneMeasurements, null);
        assertThat(output.claimRiskLevel()).isEqualTo(ClaimRiskLevel.HIGH);
        assertThat(output.errors()).anyMatch(e -> e.contains("대퇴 골밀도 평가 기준으로 인정되지 않습니다"));
    }

    @Test
    @DisplayName("Osteopenia without manual fix is categorized as MEDIUM risk (requires fracture/risk factor review)")
    void testOsteopeniaResultsInMediumRisk() {
        SpineEvaluationResult spine = new SpineEvaluationResult(
                true, "L1-L4", List.of("L1", "L2", "L3", "L4"), List.of(), -1.8, 0.92, List.of(), List.of()
        );
        List<FemurMeasurement> femur = List.of(
                new FemurMeasurement("TOTAL", 0.780, -1.5, false),
                new FemurMeasurement("NECK", 0.750, -1.7, false)
        );

        AdjudicationOutput output = engine.adjudicate(spine, femur, null);

        assertThat(output.lowestDiagnosticTScore()).isEqualTo(-1.8);
        assertThat(output.whoClassification()).isEqualTo(WhoClassification.OSTEOPENIA);
        assertThat(output.claimRiskLevel()).isEqualTo(ClaimRiskLevel.MEDIUM);
        assertThat(output.reimbursementChecklist()).anyMatch(c -> c.contains("골감소증 판정: 골다공증 위험인자 또는 골절 병력"));
    }

    @Test
    @DisplayName("Therapy schedule alerts escalate claimRiskLevel to HIGH")
    void testScheduleAlertsEscalateToHighRisk() {
        SpineEvaluationResult spine = new SpineEvaluationResult(
                true, "L1-L4", List.of("L1", "L2", "L3", "L4"), List.of(), -2.6, 0.85, List.of(), List.of()
        );
        List<FemurMeasurement> femur = List.of(
                new FemurMeasurement("TOTAL", 0.680, -2.4, false),
                new FemurMeasurement("NECK", 0.640, -2.6, false)
        );

        // Schedule check result with early injection risk alert
        ScheduleCheckResult schedule = new ScheduleCheckResult(
                LocalDate.of(2026, 11, 16),
                200L,
                100L,
                false,
                false,
                LocalDate.of(2026, 12, 1),
                LocalDate.of(2027, 5, 1),
                List.of("데노수맙 투여 간격 180일 미만 조기투여 삭감 주의"),
                List.of()
        );

        AdjudicationOutput output = engine.adjudicate(spine, femur, schedule);

        assertThat(output.claimRiskLevel()).isEqualTo(ClaimRiskLevel.HIGH);
        assertThat(output.warnings()).anyMatch(w -> w.contains("조기투여 삭감 주의"));
    }
}
