package com.gdsemr.dexa.storage;

import com.gdsemr.dexa.core.model.*;
import com.gdsemr.dexa.core.rules.DxaInterpretationEngine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class SqliteDxaStorageServiceTest {

    private SqliteDxaStorageService storageService;
    private DatabaseManager dbManager;
    private java.io.File tempDbFile;

    @BeforeEach
    void setUp() throws Exception {
        tempDbFile = java.io.File.createTempFile("gdsemr_test_", ".db");
        tempDbFile.deleteOnExit();
        String jdbcUrl = "jdbc:sqlite:" + tempDbFile.getAbsolutePath();
        dbManager = new DatabaseManager(jdbcUrl);
        storageService = new SqliteDxaStorageService(dbManager);
        storageService.initializeDatabase();
    }

    @org.junit.jupiter.api.AfterEach
    void tearDown() throws Exception {
        if (dbManager != null) {
            dbManager.close();
        }
        if (tempDbFile != null && tempDbFile.exists()) {
            tempDbFile.delete();
        }
    }

    @Test
    @DisplayName("Patient can be saved, updated, and retrieved")
    void testPatientPersistence() throws Exception {
        PatientInfo p = new PatientInfo("000000-0000000", "환자A", LocalDate.of(1967, 1, 1), 59.8, "Female", 158.0, 41.0, "Asian");
        storageService.savePatient(p);

        Optional<PatientInfo> fetched = storageService.findPatientById("000000-0000000");
        assertThat(fetched).isPresent();
        assertThat(fetched.get().getName()).isEqualTo("환자A");
        assertThat(fetched.get().getAgeYears()).isEqualTo(59.8);
        assertThat(fetched.get().getHeightCm()).isEqualTo(158.0);
        assertThat(fetched.get().getWeightKg()).isEqualTo(41.0);
    }

    @Test
    @DisplayName("Complete DXA Exam, Scores, and Interpretation can be stored and queried")
    void testExamAndDiagnosisPersistence() throws Exception {
        // Prepare yay.pdf scan data
        DxaScanData scan = new DxaScanData();
        PatientInfo patient = new PatientInfo("000000-0000000", "환자A", LocalDate.of(1967, 1, 1), 59.8, "Female", 158.0, 41.0, "Asian");
        patient.setPostmenopausal(true);
        DxaExamInfo exam = new DxaExamInfo(LocalDate.of(2026, 11, 16), "Lunar DPX", "GE Healthcare", "지디스내과");
        scan.setPatient(patient);
        scan.setExam(exam);

        LumbarSpineData spine = scan.getLumbarSpine();
        spine.setVertebraScore(SpineVertebra.L1, BoneScore.of("L1", 0.788, -2.4, -0.7));
        spine.setVertebraScore(SpineVertebra.L2, BoneScore.of("L2", 0.874, -2.1, -0.4));
        spine.setVertebraScore(SpineVertebra.L3, BoneScore.of("L3", 0.931, -2.2, -0.7));
        spine.setVertebraScore(SpineVertebra.L4, BoneScore.of("L4", 0.845, -2.8, -1.5));
        spine.setCombinationScore(SpineCombination.L1_L4, BoneScore.of("L1-L4", 0.861, -2.4, -0.7));

        FemurData femur = scan.getFemur();
        femur.setNeck(BoneScore.of("Neck", 0.636, -2.5, -1.3));
        femur.setTotal(BoneScore.of("Total", 0.694, -2.3, -1.2));

        DxaInterpretationEngine interpEngine = new DxaInterpretationEngine();
        OverallDxaDiagnosis diagnosis = interpEngine.interpret(scan, null, null, null, LocalDate.of(2026, 11, 16));

        // Save exam
        long examId = storageService.saveExam("000000-0000000", scan, diagnosis);
        assertThat(examId).isPositive();

        // Query diagnosis
        Optional<OverallDxaDiagnosis> savedDiag = storageService.findDiagnosisByExamId(examId);
        assertThat(savedDiag).isPresent();
        assertThat(savedDiag.get().getWorstRegion()).isEqualTo("Femur Neck");
        assertThat(savedDiag.get().getWorstTScore()).isEqualTo(-2.5);
        assertThat(savedDiag.get().getWhoClassification()).isEqualTo(WhoClassification.OSTEOPOROSIS);
        assertThat(savedDiag.get().isHiraReimbursementEligible()).isTrue();
        assertThat(savedDiag.get().getDraftReportText()).contains("골다공증 (Osteoporosis)");

        // Latest exam date query
        Optional<LocalDate> latestDate = storageService.findLatestDxaExamDate("000000-0000000");
        assertThat(latestDate).isPresent();
        assertThat(latestDate.get()).isEqualTo(LocalDate.of(2026, 11, 16));
    }

    @Test
    @DisplayName("Denosumab records can be recorded and retrieved in descending date order")
    void testDenosumabRecords() throws Exception {
        PatientInfo p = new PatientInfo("P999", "테스트환자", LocalDate.of(1960, 5, 10), 66.0, "Female", 155.0, 50.0, "Asian");
        storageService.savePatient(p);

        DenosumabAdministrationRecord r1 = new DenosumabAdministrationRecord("P999", LocalDate.of(2026, 1, 15), -2.8);
        DenosumabAdministrationRecord r2 = new DenosumabAdministrationRecord("P999", LocalDate.of(2026, 7, 20), -2.6);

        storageService.saveDenosumabRecord(r1);
        storageService.saveDenosumabRecord(r2);

        List<DenosumabAdministrationRecord> list = storageService.findDenosumabRecordsByPatient("P999");
        assertThat(list).hasSize(2);
        assertThat(list.get(0).getAdministrationDate()).isEqualTo(LocalDate.of(2026, 7, 20)); // newest first
        assertThat(list.get(1).getAdministrationDate()).isEqualTo(LocalDate.of(2026, 1, 15));
    }
}
