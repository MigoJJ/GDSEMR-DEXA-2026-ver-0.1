package com.gdsemr.dexa.storage;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.gdsemr.dexa.core.contract.DxaStorageContract;
import com.gdsemr.dexa.core.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * SQLite3 implementation of DxaStorageContract.
 */
public class SqliteDxaStorageService implements DxaStorageContract {

    private static final Logger logger = LoggerFactory.getLogger(SqliteDxaStorageService.class);
    private final DatabaseManager dbManager;
    private final ObjectMapper objectMapper;

    public SqliteDxaStorageService(DatabaseManager dbManager) {
        this.dbManager = dbManager;
        this.objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    }

    @Override
    public void initializeDatabase() throws SQLException {
        dbManager.initSchema();
    }

    @Override
    public void savePatient(PatientInfo patient) throws SQLException {
        if (patient == null || patient.getPatientId() == null) {
            throw new IllegalArgumentException("Patient and patientId cannot be null");
        }

        String sql = """
            INSERT INTO patients (patient_id, name, birth_date, age_years, sex, height_cm, weight_kg, ethnic, referring_physician,
                                  postmenopausal, bilateral_oophorectomy, fracture_history, kidney_stone, tah_operation, on_hrt)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(patient_id) DO UPDATE SET
                name = excluded.name,
                birth_date = excluded.birth_date,
                age_years = excluded.age_years,
                sex = excluded.sex,
                height_cm = excluded.height_cm,
                weight_kg = excluded.weight_kg,
                ethnic = excluded.ethnic,
                referring_physician = excluded.referring_physician,
                postmenopausal = excluded.postmenopausal,
                bilateral_oophorectomy = excluded.bilateral_oophorectomy,
                fracture_history = excluded.fracture_history,
                kidney_stone = excluded.kidney_stone,
                tah_operation = excluded.tah_operation,
                on_hrt = excluded.on_hrt;
        """;

        try (Connection conn = dbManager.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, patient.getPatientId());
            stmt.setString(2, patient.getName());
            stmt.setString(3, patient.getBirthDate() != null ? patient.getBirthDate().toString() : null);
            setDoubleOrNull(stmt, 4, patient.getAgeYears());
            stmt.setString(5, patient.getSex());
            setDoubleOrNull(stmt, 6, patient.getHeightCm());
            setDoubleOrNull(stmt, 7, patient.getWeightKg());
            stmt.setString(8, patient.getEthnic());
            stmt.setString(9, patient.getReferringPhysician());
            if (patient.getPostmenopausal() == null) {
                stmt.setNull(10, java.sql.Types.INTEGER);
            } else {
                stmt.setInt(10, patient.getPostmenopausal() ? 1 : 0);
            }
            stmt.setInt(11, patient.isBilateralOophorectomy() ? 1 : 0);
            stmt.setInt(12, patient.isFractureHistory() ? 1 : 0);
            stmt.setInt(13, patient.isKidneyStone() ? 1 : 0);
            stmt.setInt(14, patient.isTahOperation() ? 1 : 0);
            stmt.setInt(15, patient.isOnHrt() ? 1 : 0);
            stmt.executeUpdate();
        }
    }

    @Override
    public Optional<PatientInfo> findPatientById(String patientId) throws SQLException {
        String sql = "SELECT * FROM patients WHERE patient_id = ?";
        try (Connection conn = dbManager.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, patientId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    PatientInfo p = new PatientInfo();
                    p.setPatientId(rs.getString("patient_id"));
                    p.setName(rs.getString("name"));
                    String bd = rs.getString("birth_date");
                    if (bd != null && !bd.isBlank()) p.setBirthDate(LocalDate.parse(bd));
                    p.setAgeYears(getDoubleOrNull(rs, "age_years"));
                    p.setSex(rs.getString("sex"));
                    p.setHeightCm(getDoubleOrNull(rs, "height_cm"));
                    p.setWeightKg(getDoubleOrNull(rs, "weight_kg"));
                    p.setEthnic(rs.getString("ethnic"));
                    p.setReferringPhysician(rs.getString("referring_physician"));
                    int pm = rs.getInt("postmenopausal");
                    p.setPostmenopausal(rs.wasNull() ? null : pm == 1);
                    p.setBilateralOophorectomy(rs.getInt("bilateral_oophorectomy") == 1);
                    p.setFractureHistory(rs.getInt("fracture_history") == 1);
                    p.setKidneyStone(rs.getInt("kidney_stone") == 1);
                    p.setTahOperation(rs.getInt("tah_operation") == 1);
                    p.setOnHrt(rs.getInt("on_hrt") == 1);
                    return Optional.of(p);
                }
            }
        }
        return Optional.empty();
    }

    @Override
    public long saveExam(String patientId, DxaScanData scanData, OverallDxaDiagnosis diagnosis) throws Exception {
        if (patientId == null || scanData == null) {
            throw new IllegalArgumentException("patientId and scanData cannot be null");
        }

        savePatient(scanData.getPatient());

        String examSql = """
            INSERT INTO dxa_exams (patient_id, exam_date, measured_date_time, analyzed_date_time, equipment_model, manufacturer, hospital_name, raw_json)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?);
        """;

        long examId;
        try (Connection conn = dbManager.getConnection()) {
            conn.setAutoCommit(false);
            try {
                // 1. Insert Exam
                try (PreparedStatement stmt = conn.prepareStatement(examSql, Statement.RETURN_GENERATED_KEYS)) {
                    DxaExamInfo e = scanData.getExam();
                    stmt.setString(1, patientId);
                    stmt.setString(2, e.getExamDate() != null ? e.getExamDate().toString() : LocalDate.now().toString());
                    stmt.setString(3, e.getMeasuredDateTime() != null ? e.getMeasuredDateTime().toString() : null);
                    stmt.setString(4, e.getAnalyzedDateTime() != null ? e.getAnalyzedDateTime().toString() : null);
                    stmt.setString(5, e.getEquipmentModel());
                    stmt.setString(6, e.getManufacturer());
                    stmt.setString(7, e.getHospitalName());
                    stmt.setString(8, objectMapper.writeValueAsString(scanData));
                    stmt.executeUpdate();

                    try (ResultSet keys = stmt.getGeneratedKeys()) {
                        if (keys.next()) {
                            examId = keys.getLong(1);
                        } else {
                            throw new SQLException("Failed to obtain generated key for dxa_exams");
                        }
                    }
                }

                // 2. Insert Spine Scores
                String spineSql = "INSERT INTO dxa_spine_scores (exam_id, region, bmd, t_score, z_score, is_excluded, exclusion_reason) VALUES (?, ?, ?, ?, ?, ?, ?);";
                try (PreparedStatement sStmt = conn.prepareStatement(spineSql)) {
                    LumbarSpineData spine = scanData.getLumbarSpine();
                    for (SpineVertebra v : SpineVertebra.allLevels()) {
                        BoneScore s = spine.getVertebraScore(v);
                        if (s != null) {
                            sStmt.setLong(1, examId);
                            sStmt.setString(2, v.getLabel());
                            setDoubleOrNull(sStmt, 3, s.getBmd());
                            setDoubleOrNull(sStmt, 4, s.getTScore());
                            setDoubleOrNull(sStmt, 5, s.getZScore());
                            boolean isExcluded = diagnosis != null && diagnosis.getLumbarEvaluation() != null
                                    && diagnosis.getLumbarEvaluation().getExcludedVertebrae().contains(v);
                            sStmt.setInt(6, isExcluded ? 1 : 0);
                            String reason = null;
                            if (isExcluded && diagnosis.getLumbarEvaluation().getExclusionFlags().containsKey(v)) {
                                reason = diagnosis.getLumbarEvaluation().getExclusionFlags().get(v).getReason().getDescription();
                            }
                            sStmt.setString(7, reason);
                            sStmt.addBatch();
                        }
                    }
                    sStmt.executeBatch();
                }

                // 3. Insert Femur Scores
                String femurSql = "INSERT INTO dxa_femur_scores (exam_id, laterality, region, bmd, t_score, z_score) VALUES (?, ?, ?, ?, ?, ?);";
                try (PreparedStatement fStmt = conn.prepareStatement(femurSql)) {
                    FemurData femur = scanData.getFemur();
                    insertFemurRegion(fStmt, examId, femur.getLaterality(), "Neck", femur.getNeck());
                    insertFemurRegion(fStmt, examId, femur.getLaterality(), "Total", femur.getTotal());
                    insertFemurRegion(fStmt, examId, femur.getLaterality(), "Wards", femur.getWards());
                    insertFemurRegion(fStmt, examId, femur.getLaterality(), "Troch", femur.getTroch());
                    insertFemurRegion(fStmt, examId, femur.getLaterality(), "Shaft", femur.getShaft());
                    fStmt.executeBatch();
                }

                // 4. Insert into dexa_region_measurements (unified schema)
                String regionSql = "INSERT INTO dexa_region_measurements (exam_id, region_code, bmd_g_cm2, t_score, z_score, needs_manual_fix) VALUES (?, ?, ?, ?, ?, ?);";
                try (PreparedStatement rStmt = conn.prepareStatement(regionSql)) {
                    LumbarSpineData spine = scanData.getLumbarSpine();
                    for (SpineVertebra v : SpineVertebra.allLevels()) {
                        BoneScore s = spine.getVertebraScore(v);
                        if (s != null) {
                            rStmt.setLong(1, examId);
                            rStmt.setString(2, v.getLabel());
                            setDoubleOrNull(rStmt, 3, s.getBmd());
                            setDoubleOrNull(rStmt, 4, s.getTScore());
                            setDoubleOrNull(rStmt, 5, s.getZScore());
                            rStmt.setInt(6, s.getConfidenceLevel() != ConfidenceLevel.HIGH ? 1 : 0);
                            rStmt.addBatch();
                        }
                    }
                    FemurData femur = scanData.getFemur();
                    addRegionMeasurementBatch(rStmt, examId, "Neck", femur.getNeck());
                    addRegionMeasurementBatch(rStmt, examId, "Total", femur.getTotal());
                    addRegionMeasurementBatch(rStmt, examId, "Wards", femur.getWards());
                    addRegionMeasurementBatch(rStmt, examId, "Troch", femur.getTroch());
                    addRegionMeasurementBatch(rStmt, examId, "Shaft", femur.getShaft());
                    rStmt.executeBatch();
                }

                // 5. Insert into dexa_spine_exclusions
                if (diagnosis != null && diagnosis.getLumbarEvaluation() != null) {
                    LumbarEvaluationResult lumbar = diagnosis.getLumbarEvaluation();
                    if (!lumbar.getExcludedVertebrae().isEmpty()) {
                        String exclSql = "INSERT INTO dexa_spine_exclusions (exam_id, region_code, excluded, reason_code, reason_detail, neighbor_diff_max) VALUES (?, ?, 1, ?, ?, ?);";
                        try (PreparedStatement eStmt = conn.prepareStatement(exclSql)) {
                            for (SpineVertebra ex : lumbar.getExcludedVertebrae()) {
                                LumbarClinicalFlag flag = lumbar.getExclusionFlags().get(ex);
                                eStmt.setLong(1, examId);
                                eStmt.setString(2, ex.getLabel());
                                eStmt.setString(3, flag != null && flag.getReason() != null ? mapReasonToCode(flag.getReason()) : "OTHER");
                                eStmt.setString(4, flag != null ? flag.getDetail() : "임상적 배제");
                                setDoubleOrNull(eStmt, 5, 1.0);
                                eStmt.addBatch();
                            }
                            eStmt.executeBatch();
                        }
                    }
                }

                // 4. Insert Interpretation
                if (diagnosis != null) {
                    String interpSql = """
                        INSERT INTO dxa_interpretations (
                            exam_id, worst_region, worst_t_score, worst_bmd, who_classification,
                            is_spine_usable, selected_spine_combo, selected_femur_region,
                            hira_reimbursement_eligible, audit_rationale, draft_report
                        ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?);
                    """;
                    try (PreparedStatement iStmt = conn.prepareStatement(interpSql)) {
                        iStmt.setLong(1, examId);
                        iStmt.setString(2, diagnosis.getWorstRegion());
                        setDoubleOrNull(iStmt, 3, diagnosis.getWorstTScore());
                        setDoubleOrNull(iStmt, 4, diagnosis.getWorstBmd());
                        iStmt.setString(5, diagnosis.getWhoClassification() != null ? diagnosis.getWhoClassification().name() : null);

                        LumbarEvaluationResult l = diagnosis.getLumbarEvaluation();
                        iStmt.setInt(6, (l != null && l.isSpineUsable()) ? 1 : 0);
                        iStmt.setString(7, (l != null && l.getSelectedCombination() != null) ? l.getSelectedCombination().getLabel() : null);

                        FemurEvaluationResult f = diagnosis.getFemurEvaluation();
                        iStmt.setString(8, (f != null) ? f.getSelectedRegion() : null);

                        iStmt.setInt(9, diagnosis.isHiraReimbursementEligible() ? 1 : 0);
                        iStmt.setString(10, l != null ? l.getAuditRationale() : null);
                        iStmt.setString(11, diagnosis.getDraftReportText());
                        iStmt.executeUpdate();
                    }
                }

                conn.commit();
                return examId;
            } catch (Exception ex) {
                conn.rollback();
                throw ex;
            }
        }
    }

    private void addRegionMeasurementBatch(PreparedStatement stmt, long examId, String reg, BoneScore score) throws SQLException {
        if (score == null) return;
        stmt.setLong(1, examId);
        stmt.setString(2, reg);
        setDoubleOrNull(stmt, 3, score.getBmd());
        setDoubleOrNull(stmt, 4, score.getTScore());
        setDoubleOrNull(stmt, 5, score.getZScore());
        stmt.setInt(6, score.getConfidenceLevel() != ConfidenceLevel.HIGH ? 1 : 0);
        stmt.addBatch();
    }

    private String mapReasonToCode(LumbarExclusionReason reason) {
        if (reason == null) return "OTHER";
        return switch (reason) {
            case DEGENERATIVE_CHANGE -> "DEGENERATIVE";
            case COMPRESSION_FRACTURE -> "FRACTURE";
            case HARDWARE_ARTIFACT -> "IMPLANT";
            case T_SCORE_DISCREPANCY -> "T_SCORE_DIFF_GE_1";
            default -> "OTHER";
        };
    }

    private void insertFemurRegion(PreparedStatement stmt, long examId, String lat, String reg, BoneScore score) throws SQLException {
        if (score == null) return;
        stmt.setLong(1, examId);
        stmt.setString(2, lat != null ? lat : "Left");
        stmt.setString(3, reg);
        setDoubleOrNull(stmt, 4, score.getBmd());
        setDoubleOrNull(stmt, 5, score.getTScore());
        setDoubleOrNull(stmt, 6, score.getZScore());
        stmt.addBatch();
    }

    @Override
    public Optional<OverallDxaDiagnosis> findDiagnosisByExamId(long examId) throws SQLException {
        String sql = "SELECT * FROM dxa_interpretations WHERE exam_id = ?";
        try (Connection conn = dbManager.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setLong(1, examId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    OverallDxaDiagnosis diag = new OverallDxaDiagnosis();
                    diag.setWorstRegion(rs.getString("worst_region"));
                    diag.setWorstTScore(getDoubleOrNull(rs, "worst_t_score"));
                    diag.setWorstBmd(getDoubleOrNull(rs, "worst_bmd"));
                    String who = rs.getString("who_classification");
                    if (who != null) diag.setWhoClassification(WhoClassification.valueOf(who));
                    diag.setHiraReimbursementEligible(rs.getInt("hira_reimbursement_eligible") == 1);
                    diag.setDraftReportText(rs.getString("draft_report"));
                    return Optional.of(diag);
                }
            }
        }
        return Optional.empty();
    }

    @Override
    public List<DenosumabAdministrationRecord> findDenosumabRecordsByPatient(String patientId) throws SQLException {
        List<DenosumabAdministrationRecord> list = new ArrayList<>();
        String sql = "SELECT * FROM denosumab_records WHERE patient_id = ? ORDER BY administration_date DESC";
        try (Connection conn = dbManager.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, patientId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    DenosumabAdministrationRecord r = new DenosumabAdministrationRecord();
                    r.setId(rs.getLong("id"));
                    r.setPatientId(rs.getString("patient_id"));
                    r.setAdministrationDate(LocalDate.parse(rs.getString("administration_date")));
                    r.setDrugName(rs.getString("drug_name"));
                    r.setBaselineTScore(getDoubleOrNull(rs, "baseline_t_score"));
                    r.setNotes(rs.getString("notes"));
                    list.add(r);
                }
            }
        }
        return list;
    }

    @Override
    public void saveDenosumabRecord(DenosumabAdministrationRecord record) throws SQLException {
        String sql = """
            INSERT INTO denosumab_records (patient_id, administration_date, drug_name, baseline_t_score, notes)
            VALUES (?, ?, ?, ?, ?);
        """;
        try (Connection conn = dbManager.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, record.getPatientId());
            stmt.setString(2, record.getAdministrationDate().toString());
            stmt.setString(3, record.getDrugName());
            setDoubleOrNull(stmt, 4, record.getBaselineTScore());
            stmt.setString(5, record.getNotes());
            stmt.executeUpdate();
        }

        // Also record in osteoporosis_therapy_logs
        String therapySql = """
            INSERT INTO osteoporosis_therapy_logs (patient_id, event_type, event_date, drug_name, early_reason_noted, notes)
            VALUES (?, 'DENOSUMAB_INJECTION', ?, ?, 0, ?);
        """;
        try (Connection conn = dbManager.getConnection(); PreparedStatement stmt = conn.prepareStatement(therapySql)) {
            stmt.setString(1, record.getPatientId());
            stmt.setString(2, record.getAdministrationDate().toString());
            stmt.setString(3, record.getDrugName());
            stmt.setString(4, record.getNotes());
            stmt.executeUpdate();
        }
    }

    public void saveTherapyLog(String patientId, com.gdsemr.dexa.core.rules.TherapyScheduleRules.TherapyLogEntry entry) throws SQLException {
        String sql = """
            INSERT INTO osteoporosis_therapy_logs (patient_id, event_type, event_date, drug_name, early_reason_noted, notes)
            VALUES (?, ?, ?, ?, ?, ?);
        """;
        try (Connection conn = dbManager.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, patientId);
            stmt.setString(2, entry.eventType().name());
            stmt.setString(3, entry.eventDate().toString());
            stmt.setString(4, entry.drugName());
            stmt.setInt(5, entry.earlyReasonNoted() ? 1 : 0);
            stmt.setString(6, entry.notes());
            stmt.executeUpdate();
        }
    }

    public List<com.gdsemr.dexa.core.rules.TherapyScheduleRules.TherapyLogEntry> findTherapyLogsByPatient(String patientId) throws SQLException {
        List<com.gdsemr.dexa.core.rules.TherapyScheduleRules.TherapyLogEntry> list = new ArrayList<>();
        String sql = "SELECT * FROM osteoporosis_therapy_logs WHERE patient_id = ? ORDER BY event_date ASC";
        try (Connection conn = dbManager.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, patientId);
            try (ResultSet rs = stmt.executeQuery()) {
                while (rs.next()) {
                    com.gdsemr.dexa.core.rules.TherapyScheduleRules.EventType type =
                            com.gdsemr.dexa.core.rules.TherapyScheduleRules.EventType.valueOf(rs.getString("event_type"));
                    LocalDate date = LocalDate.parse(rs.getString("event_date"));
                    String drug = rs.getString("drug_name");
                    boolean earlyNoted = rs.getInt("early_reason_noted") == 1;
                    String notes = rs.getString("notes");
                    list.add(new com.gdsemr.dexa.core.rules.TherapyScheduleRules.TherapyLogEntry(type, date, drug, earlyNoted, notes));
                }
            }
        }
        return list;
    }

    @Override
    public Optional<LocalDate> findLatestDxaExamDate(String patientId) throws SQLException {
        String sql = "SELECT MAX(exam_date) as max_date FROM dxa_exams WHERE patient_id = ?";
        try (Connection conn = dbManager.getConnection(); PreparedStatement stmt = conn.prepareStatement(sql)) {
            stmt.setString(1, patientId);
            try (ResultSet rs = stmt.executeQuery()) {
                if (rs.next()) {
                    String dateStr = rs.getString("max_date");
                    if (dateStr != null && !dateStr.isBlank()) {
                        return Optional.of(LocalDate.parse(dateStr));
                    }
                }
            }
        }
        return Optional.empty();
    }

    private void setDoubleOrNull(PreparedStatement stmt, int idx, Double val) throws SQLException {
        if (val == null) {
            stmt.setNull(idx, Types.REAL);
        } else {
            stmt.setDouble(idx, val);
        }
    }

    private Double getDoubleOrNull(ResultSet rs, String col) throws SQLException {
        double v = rs.getDouble(col);
        return rs.wasNull() ? null : v;
    }
}
