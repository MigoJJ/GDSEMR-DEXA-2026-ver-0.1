package com.gdsemr.dexa.storage;

import com.gdsemr.dexa.core.model.PatientInfo;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.time.LocalDate;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

class SqliteClinicalHistoryTest {

    private DatabaseManager dbManager;
    private SqliteDxaStorageService service;
    private File dbFile;

    @BeforeEach
    void setUp() throws Exception {
        dbFile = File.createTempFile("gdsemr_clinical_", ".db");
        dbFile.deleteOnExit();
        dbManager = new DatabaseManager("jdbc:sqlite:" + dbFile.getAbsolutePath());
        service = new SqliteDxaStorageService(dbManager);
        service.initializeDatabase();
    }

    @AfterEach
    void tearDown() throws Exception {
        if (dbManager != null) dbManager.close();
    }

    @Test
    @DisplayName("Clinical history inputs (menopause tri-state and flags) are stored and reloaded")
    void clinicalHistoryRoundTrip() throws Exception {
        PatientInfo p = new PatientInfo("000000-0000000", "환자A", LocalDate.of(1990, 2, 28), 36.0, "F", 160.0, 49.0, "Asian");
        p.setPostmenopausal(false);
        p.setFractureHistory(true);
        p.setKidneyStone(true);
        p.setTahOperation(false);
        p.setOnHrt(true);
        p.setBilateralOophorectomy(false);
        service.savePatient(p);

        PatientInfo loaded = service.findPatientById("000000-0000000").orElseThrow();
        assertThat(loaded.getPostmenopausal()).isFalse();
        assertThat(loaded.isFractureHistory()).isTrue();
        assertThat(loaded.isKidneyStone()).isTrue();
        assertThat(loaded.isOnHrt()).isTrue();
        assertThat(loaded.isTahOperation()).isFalse();
        assertThat(loaded.isBilateralOophorectomy()).isFalse();
    }

    @Test
    @DisplayName("Unknown menopausal status stays unknown (null), not converted to premenopausal")
    void unknownMenopauseStaysNull() throws Exception {
        PatientInfo p = new PatientInfo("P-UNKNOWN", "환자B", LocalDate.of(1970, 1, 1), 56.0, "F", 158.0, 55.0, "Asian");
        service.savePatient(p);

        Optional<PatientInfo> loaded = service.findPatientById("P-UNKNOWN");
        assertThat(loaded).isPresent();
        assertThat(loaded.get().getPostmenopausal()).isNull();
    }
}
