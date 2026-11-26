package com.gdsemr.dexa.core.rules;

import com.gdsemr.dexa.core.model.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class ScoreBasisDisplayTest {

    private static DxaScanData scan(Boolean postmenopausal) {
        DxaScanData scan = new DxaScanData();
        PatientInfo patient = new PatientInfo("000000-0000000", "환자A", LocalDate.of(1990, 1, 1), 36.0, "F", 160.0, 49.0, "Asian");
        patient.setPostmenopausal(postmenopausal);
        scan.setPatient(patient);
        scan.setExam(new DxaExamInfo(LocalDate.of(2026, 11, 23), "Lunar DPX", "GE Healthcare", "지디스내과"));
        LumbarSpineData spine = scan.getLumbarSpine();
        spine.setVertebraScore(SpineVertebra.L1, BoneScore.of("L1", 0.90, 0.2, 0.3));
        spine.setVertebraScore(SpineVertebra.L2, BoneScore.of("L2", 0.92, 0.4, 0.5));
        spine.setVertebraScore(SpineVertebra.L3, BoneScore.of("L3", 0.88, -0.2, 0.0));
        spine.setVertebraScore(SpineVertebra.L4, BoneScore.of("L4", 0.85, -1.0, -0.8));
        FemurData femur = scan.getFemur();
        femur.setNeck(BoneScore.of("Neck", 0.80, -0.8, -0.6));
        femur.setTotal(BoneScore.of("Total", 0.90, 0.1, 0.2));
        return scan;
    }

    @Test
    @DisplayName("SCORE-SEL-01: premenopausal result is reported on the Z-score basis with the lowest Z, no WHO class")
    void premenopausalShowsZBasis() {
        OverallDxaDiagnosis d = new DxaInterpretationEngine().interpret(scan(false), null, null, null, null);
        assertThat(DxaInterpretationEngine.scoreBasisLabel(d)).startsWith("Z-score");
        assertThat(d.getWhoClassification()).isNull();
        assertThat(d.getWorstZScore()).isEqualTo(-0.6);  // selected femoral neck Z (lowest T site); spine composite Z is 0.0
    }

    @Test
    @DisplayName("SCORE-SEL-01: unknown menopausal status is reported as a pending judgment, not as a T-score verdict")
    void unknownShowsPending() {
        DxaScanData s = scan(null);
        s.getPatient().setAgeYears(45.0);
        OverallDxaDiagnosis d = new DxaInterpretationEngine().interpret(s, null, null, null, null);
        assertThat(DxaInterpretationEngine.scoreBasisLabel(d)).startsWith("판정 보류");
        assertThat(d.getWhoClassification()).isNull();
    }

    @Test
    @DisplayName("SCORE-SEL-01: Z-score result report section 3 shows Z basis and no WHO class or T-score coverage verdict")
    void reportSection3UsesZBasis() {
        OverallDxaDiagnosis d = new DxaInterpretationEngine().interpret(scan(false), null, null, null, null);
        String report = d.getDraftReportText();
        assertThat(report).contains("판정 기준: Z-score")
                .contains("WHO 진단 분류  : 미적용")
                .doesNotContain("T-score > -2.5")
                .doesNotContain("보험 급여 인정 (T-score");
    }

    @Test
    @DisplayName("SCORE-SEL-01 / DIAG-SITE-01: Z basis uses the lowest Z among neck and total (Wards/Troch excluded)")
    void zBasisLowestSite() {
        DxaScanData s = scan(false);
        s.getFemur().setTotal(BoneScore.of("Total", 0.90, 0.1, -1.2));
        s.getFemur().setWards(BoneScore.of("Wards", 0.80, -3.0, -2.5));
        OverallDxaDiagnosis d = new DxaInterpretationEngine().interpret(s, null, null, null, null);
        assertThat(d.getWorstZScore()).isEqualTo(-1.2);
        assertThat(d.getWorstZRegion()).isEqualTo("Femur Total");
    }
}
