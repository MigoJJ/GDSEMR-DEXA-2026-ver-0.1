package com.gdsemr.dexa.core.contract;

import com.gdsemr.dexa.core.model.DenosumabAdministrationRecord;
import com.gdsemr.dexa.core.model.DxaScanData;
import com.gdsemr.dexa.core.model.OverallDxaDiagnosis;
import com.gdsemr.dexa.core.model.PatientInfo;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Contract for database persistence and querying in GDSEMR-DEXA-2026.
 */
public interface DxaStorageContract {

    void initializeDatabase() throws Exception;

    void savePatient(PatientInfo patient) throws Exception;

    Optional<PatientInfo> findPatientById(String patientId) throws Exception;

    long saveExam(String patientId, DxaScanData scanData, OverallDxaDiagnosis diagnosis) throws Exception;

    Optional<OverallDxaDiagnosis> findDiagnosisByExamId(long examId) throws Exception;

    List<DenosumabAdministrationRecord> findDenosumabRecordsByPatient(String patientId) throws Exception;

    void saveDenosumabRecord(DenosumabAdministrationRecord record) throws Exception;

    Optional<LocalDate> findLatestDxaExamDate(String patientId) throws Exception;
}
