package com.gdsemr.dexa.core.rules;

import com.gdsemr.dexa.core.model.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class PatientHistorySummaryTest {

    @Test
    @DisplayName("Clinical history inputs are recorded in the clinical summary without changing the classification")
    void historyRecordedAsSummaryOnly() {
        DxaScanData scan = new DxaScanData();
        PatientInfo patient = new PatientInfo("000000-0000000", "환자A", LocalDate.of(1960, 1, 1), 66.0, "Female", 158.0, 50.0, "Asian");
        patient.setPostmenopausal(true);
        patient.setFractureHistory(true);
        patient.setKidneyStone(true);
        patient.setTahOperation(true);
        patient.setOnHrt(true);
        scan.setPatient(patient);
        scan.setExam(new DxaExamInfo(LocalDate.of(2026, 11, 16), "Lunar DPX", "GE Healthcare", "지디스내과"));

        LumbarSpineData spine = scan.getLumbarSpine();
        spine.setVertebraScore(SpineVertebra.L1, BoneScore.of("L1", 0.80, -2.0, -0.5));
        spine.setVertebraScore(SpineVertebra.L2, BoneScore.of("L2", 0.81, -2.1, -0.4));
        spine.setVertebraScore(SpineVertebra.L3, BoneScore.of("L3", 0.82, -2.2, -0.3));
        spine.setVertebraScore(SpineVertebra.L4, BoneScore.of("L4", 0.83, -2.3, -0.2));
        FemurData femur = scan.getFemur();
        femur.setNeck(BoneScore.of("Neck", 0.64, -2.5, -1.0));
        femur.setTotal(BoneScore.of("Total", 0.72, -2.1, -0.6));

        OverallDxaDiagnosis d = new DxaInterpretationEngine().interpret(scan, null, null, null, LocalDate.of(2026, 11, 16));

        assertThat(d.getClinicalSummaryPoints()).anyMatch(p -> p.contains("골절"))
                .anyMatch(p -> p.contains("신장결석"))
                .anyMatch(p -> p.contains("TAH"))
                .anyMatch(p -> p.contains("HRT"));
        assertThat(d.getWhoClassification()).isEqualTo(WhoClassification.OSTEOPOROSIS);
    }
}
