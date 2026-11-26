package com.gdsemr.dexa.core.rules;

import com.gdsemr.dexa.core.model.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class DxaInterpretationEngineTest {

    private final DxaInterpretationEngine engine = new DxaInterpretationEngine();

    @Test
    @DisplayName("Full interpretation test with yay.pdf exact clinical values")
    void testYayPdfInterpretation() {
        DxaScanData scanData = new DxaScanData();

        // 1. Patient & Exam Info
        PatientInfo patient = new PatientInfo("000000-0000000", "환자A", LocalDate.of(1967, 1, 1), 59.8, "Female", 158.0, 41.0, "Asian");
        DxaExamInfo exam = new DxaExamInfo(LocalDate.of(2026, 11, 16), "Lunar DPX", "GE Healthcare", "지디스내과");
        patient.setPostmenopausal(true);  // SCORE-SEL-01: T-score basis requires menopausal status
        scanData.setPatient(patient);
        scanData.setExam(exam);

        // 2. AP Spine (L1-L4)
        LumbarSpineData spine = scanData.getLumbarSpine();
        spine.setVertebraScore(SpineVertebra.L1, BoneScore.of("L1", 0.788, -2.4, -0.7));
        spine.setVertebraScore(SpineVertebra.L2, BoneScore.of("L2", 0.874, -2.1, -0.4));
        spine.setVertebraScore(SpineVertebra.L3, BoneScore.of("L3", 0.931, -2.2, -0.7));
        spine.setVertebraScore(SpineVertebra.L4, BoneScore.of("L4", 0.845, -2.8, -1.5));
        spine.setCombinationScore(SpineCombination.L1_L4, BoneScore.of("L1-L4", 0.861, -2.4, -0.7));

        // 3. Left Femur
        FemurData femur = scanData.getFemur();
        femur.setLaterality("Left");
        femur.setNeck(BoneScore.of("Neck", 0.636, -2.5, -1.3));
        femur.setTotal(BoneScore.of("Total", 0.694, -2.3, -1.2));
        femur.setWards(BoneScore.of("Wards", 0.523, -2.3, -0.7));
        femur.setTroch(BoneScore.of("Troch", 0.520, -2.0, -1.2));
        femur.setShaft(BoneScore.of("Shaft", 0.862, null, null));

        // Interpret without previous Denosumab record
        OverallDxaDiagnosis diag = engine.interpret(scanData, null, null, null, LocalDate.of(2026, 11, 16));

        // Verifications:
        // 1. Lumbar selection: L1-L4 (T -2.4)
        assertThat(diag.getLumbarEvaluation().isSpineUsable()).isTrue();
        assertThat(diag.getLumbarEvaluation().getSelectedCombination()).isEqualTo(SpineCombination.L1_L4);
        assertThat(diag.getLumbarEvaluation().getSelectedScore().getTScore()).isEqualTo(-2.4);

        // 2. Femur selection: Neck (T -2.5) because Neck (-2.5) <= Total (-2.3)
        assertThat(diag.getFemurEvaluation().getSelectedRegion()).isEqualTo("Neck");
        assertThat(diag.getFemurEvaluation().getSelectedScore().getTScore()).isEqualTo(-2.5);

        // 3. Lowest between Spine (-2.4) and Femur (-2.5) is Femur Neck (-2.5)
        assertThat(diag.getWorstRegion()).isEqualTo("Femur Neck");
        assertThat(diag.getWorstTScore()).isEqualTo(-2.5);
        assertThat(diag.getWorstBmd()).isEqualTo(0.636);

        // 4. WHO Classification & HIRA reimbursement
        assertThat(diag.getWhoClassification()).isEqualTo(WhoClassification.OSTEOPOROSIS);
        assertThat(diag.isHiraReimbursementEligible()).isTrue();

        // 5. Formatted Draft Report check
        String report = diag.getDraftReportText();
        assertThat(report)
                .contains("환자A")
                .contains("지디스내과")
                .contains("L1-L4")
                .contains("Femur Neck")
                .contains("골다공증 (Osteoporosis)")
                .contains("보험 급여 인정 (T-score ≤ -2.5)");
    }
}
