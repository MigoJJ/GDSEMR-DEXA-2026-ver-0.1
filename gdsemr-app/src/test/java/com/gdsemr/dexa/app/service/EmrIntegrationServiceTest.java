package com.gdsemr.dexa.app.service;

import com.gdsemr.dexa.core.model.*;
import com.gdsemr.dexa.core.rules.DxaInterpretationEngine;
import com.gdsemr.dexa.parser.LunarDpxDicomParser;
import com.gdsemr.dexa.storage.DatabaseManager;
import com.gdsemr.dexa.storage.SqliteDxaStorageService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class EmrIntegrationServiceTest {

    private EmrIntegrationService emrService;
    private DatabaseManager dbManager;
    private File tempDb;
    private final File yayPdf = new File(System.getenv().getOrDefault("GDSEMR_SAMPLE_DIR", "."), "dicom003_001.dcm");

    @BeforeEach
    void setUp() throws Exception {
        tempDb = File.createTempFile("emr_test_", ".db");
        tempDb.deleteOnExit();
        dbManager = new DatabaseManager("jdbc:sqlite:" + tempDb.getAbsolutePath());
        SqliteDxaStorageService storageService = new SqliteDxaStorageService(dbManager);
        LunarDpxDicomParser parser = new LunarDpxDicomParser();
        DxaInterpretationEngine engine = new DxaInterpretationEngine();

        emrService = new EmrIntegrationService(parser, storageService, engine);
        emrService.init();
    }

    @AfterEach
    void tearDown() throws Exception {
        if (dbManager != null) {
            dbManager.close();
        }
        if (tempDb != null && tempDb.exists()) {
            tempDb.delete();
        }
    }

    @Disabled("Needs table values; pixel-based reader is not implemented")
    @Test
    @DisplayName("Full workflow: parse yay.pdf, interpret, persist to EMR, and query saved diagnosis")
    void testEndToEndEmrWorkflow() throws Exception {
        // 1. Load & Parse
        DxaScanData scanData = emrService.loadAndParsePdf(yayPdf);
        assertThat(scanData.getPatient().getName()).isEqualTo("환자A");

        // 2. Interpret
        OverallDxaDiagnosis diagnosis = emrService.interpret(scanData, null, null, LocalDate.of(2026, 11, 16));
        assertThat(diagnosis.getWhoClassification()).isEqualTo(WhoClassification.OSTEOPOROSIS);
        assertThat(diagnosis.getWorstRegion()).isEqualTo("Femur Neck");
        assertThat(diagnosis.getWorstTScore()).isEqualTo(-2.5);
        assertThat(diagnosis.isHiraReimbursementEligible()).isTrue();

        // 3. Save to EMR
        long examId = emrService.saveToEmr(scanData, diagnosis);
        assertThat(examId).isPositive();

        // 4. Retrieve saved patient and diagnosis
        Optional<PatientInfo> patient = emrService.getPatient("000000-0000000");
        assertThat(patient).isPresent();
        assertThat(patient.get().getName()).isEqualTo("환자A");

        Optional<OverallDxaDiagnosis> savedDiag = emrService.getSavedDiagnosis(examId);
        assertThat(savedDiag).isPresent();
        assertThat(savedDiag.get().getWorstTScore()).isEqualTo(-2.5);
        assertThat(savedDiag.get().getDraftReportText()).contains("환자A").contains("골다공증 (Osteoporosis)");
    }

    @Disabled("Needs table values; pixel-based reader is not implemented")
    @Test
    @DisplayName("Interactive lumbar exclusion re-calculation updates combination and draft report")
    void testDynamicLumbarExclusion() throws Exception {
        DxaScanData scanData = emrService.loadAndParsePdf(yayPdf);

        // Exclude L4 due to compression fracture
        List<LumbarClinicalFlag> flags = List.of(
                new LumbarClinicalFlag(SpineVertebra.L4, LumbarExclusionReason.COMPRESSION_FRACTURE, "L4 압박 골절", true)
        );

        OverallDxaDiagnosis diagnosis = emrService.interpret(scanData, flags, null, LocalDate.of(2026, 11, 16));

        // Spine evaluation should now recommend L1-L3
        LumbarEvaluationResult lumbar = diagnosis.getLumbarEvaluation();
        assertThat(lumbar.getSelectedCombination()).isEqualTo(SpineCombination.L1_L3);
        assertThat(lumbar.getSelectedScore().getTScore()).isEqualTo(-2.2);
        assertThat(lumbar.getExcludedVertebrae()).containsExactly(SpineVertebra.L4);

        // Overall lowest is still Femur Neck (-2.5)
        assertThat(diagnosis.getWorstRegion()).isEqualTo("Femur Neck");
        assertThat(diagnosis.getDraftReportText()).contains("선택 조합 (L1-L3)");
    }

    @Disabled("Needs table values; pixel-based reader is not implemented")
    @Test
    @DisplayName("Denosumab history tracking and follow-up timeline integration")
    void testDenosumabTracking() throws Exception {
        String patientId = "000000-0000000";
        LocalDate priorDose = LocalDate.of(2026, 5, 10);
        emrService.recordDenosumabInjection(patientId, priorDose, -2.6, "1차 투여 완료");

        List<DenosumabAdministrationRecord> history = emrService.getDenosumabHistory(patientId);
        assertThat(history).hasSize(1);
        assertThat(history.get(0).getAdministrationDate()).isEqualTo(priorDose);

        // Interpret with previous dose record evaluated on 2026-11-16 (190 days later -> eligible)
        DxaScanData scanData = emrService.loadAndParsePdf(yayPdf);
        OverallDxaDiagnosis diagnosis = emrService.interpret(scanData, null, history.get(0), LocalDate.of(2026, 11, 16));

        DenosumabEvaluationResult denosumab = diagnosis.getDenosumabEvaluation();
        assertThat(denosumab.isEligibleForAdministration()).isTrue();
        assertThat(denosumab.isEarlyAdministrationRisk()).isFalse();
        assertThat(diagnosis.getDraftReportText()).contains("차기 적정 투여일");
    }
}
