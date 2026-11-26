package com.gdsemr.dexa.storage;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Manages SQLite3 connections (version 3.46.1) and database schema initialization.
 */
public class DatabaseManager implements AutoCloseable {

    private static final Logger logger = LoggerFactory.getLogger(DatabaseManager.class);
    private final String jdbcUrl;
    private Connection keepAliveConnection;

    public DatabaseManager() {
        this("jdbc:sqlite:gdsemr_dexa.db");
    }

    public DatabaseManager(String jdbcUrl) {
        this.jdbcUrl = jdbcUrl;
        if (jdbcUrl.contains("mode=memory") || jdbcUrl.equals("jdbc:sqlite::memory:")) {
            try {
                this.keepAliveConnection = DriverManager.getConnection(jdbcUrl);
            } catch (SQLException e) {
                logger.error("Failed to establish keep-alive in-memory connection", e);
            }
        }
    }

    public Connection getConnection() throws SQLException {
        Connection conn = DriverManager.getConnection(jdbcUrl);
        try (Statement stmt = conn.createStatement()) {
            stmt.execute("PRAGMA foreign_keys = ON;");
            if (!jdbcUrl.contains(":memory:") && !jdbcUrl.contains("mode=memory")) {
                stmt.execute("PRAGMA journal_mode = WAL;");
            }
        }
        return conn;
    }

    @Override
    public void close() throws Exception {
        if (keepAliveConnection != null && !keepAliveConnection.isClosed()) {
            keepAliveConnection.close();
        }
    }

    public void initSchema() throws SQLException {
        try (Connection conn = getConnection(); Statement stmt = conn.createStatement()) {
            // Patients Table
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS patients (
                    patient_id TEXT PRIMARY KEY,
                    name TEXT NOT NULL,
                    birth_date TEXT,
                    age_years REAL,
                    sex TEXT,
                    height_cm REAL,
                    weight_kg REAL,
                    ethnic TEXT,
                    referring_physician TEXT,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
                );
            """);

            // DXA Exams Table
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS dxa_exams (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    patient_id TEXT NOT NULL,
                    exam_date TEXT NOT NULL,
                    measured_date_time TEXT,
                    analyzed_date_time TEXT,
                    equipment_model TEXT,
                    manufacturer TEXT,
                    hospital_name TEXT,
                    raw_json TEXT,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    FOREIGN KEY (patient_id) REFERENCES patients(patient_id) ON DELETE CASCADE
                );
            """);

            // Spine Scores Table
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS dxa_spine_scores (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    exam_id INTEGER NOT NULL,
                    region TEXT NOT NULL,
                    bmd REAL,
                    t_score REAL,
                    z_score REAL,
                    is_excluded INTEGER DEFAULT 0,
                    exclusion_reason TEXT,
                    FOREIGN KEY (exam_id) REFERENCES dxa_exams(id) ON DELETE CASCADE
                );
            """);

            // Femur Scores Table
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS dxa_femur_scores (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    exam_id INTEGER NOT NULL,
                    laterality TEXT DEFAULT 'Left',
                    region TEXT NOT NULL,
                    bmd REAL,
                    t_score REAL,
                    z_score REAL,
                    FOREIGN KEY (exam_id) REFERENCES dxa_exams(id) ON DELETE CASCADE
                );
            """);

            // Interpretations Table
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS dxa_interpretations (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    exam_id INTEGER NOT NULL,
                    worst_region TEXT,
                    worst_t_score REAL,
                    worst_bmd REAL,
                    who_classification TEXT,
                    is_spine_usable INTEGER DEFAULT 1,
                    selected_spine_combo TEXT,
                    selected_femur_region TEXT,
                    hira_reimbursement_eligible INTEGER DEFAULT 0,
                    audit_rationale TEXT,
                    draft_report TEXT,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    FOREIGN KEY (exam_id) REFERENCES dxa_exams(id) ON DELETE CASCADE
                );
            """);

            // Denosumab Administration History Table
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS denosumab_records (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    patient_id TEXT NOT NULL,
                    administration_date TEXT NOT NULL,
                    drug_name TEXT DEFAULT 'Prolia (Denosumab 60mg)',
                    baseline_t_score REAL,
                    notes TEXT,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    FOREIGN KEY (patient_id) REFERENCES patients(patient_id) ON DELETE CASCADE
                );
            """);

            // dexa_region_measurements Table
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS dexa_region_measurements (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    exam_id INTEGER NOT NULL,
                    region_code TEXT NOT NULL,
                    bmd_g_cm2 REAL,
                    t_score REAL,
                    z_score REAL,
                    needs_manual_fix INTEGER DEFAULT 0,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    FOREIGN KEY (exam_id) REFERENCES dxa_exams(id) ON DELETE CASCADE
                );
            """);

            // dexa_spine_exclusions Table
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS dexa_spine_exclusions (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    exam_id INTEGER NOT NULL,
                    region_code TEXT NOT NULL,
                    excluded INTEGER DEFAULT 1,
                    reason_code TEXT NOT NULL,
                    reason_detail TEXT,
                    neighbor_diff_max REAL,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    FOREIGN KEY (exam_id) REFERENCES dxa_exams(id) ON DELETE CASCADE
                );
            """);

            // osteoporosis_therapy_logs Table
            stmt.execute("""
                CREATE TABLE IF NOT EXISTS osteoporosis_therapy_logs (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    patient_id TEXT NOT NULL,
                    event_type TEXT NOT NULL,
                    event_date TEXT NOT NULL,
                    drug_name TEXT,
                    early_reason_noted INTEGER DEFAULT 0,
                    notes TEXT,
                    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
                    FOREIGN KEY (patient_id) REFERENCES patients(patient_id) ON DELETE CASCADE
                );
            """);

            addColumnIfMissing(conn, "patients", "postmenopausal", "INTEGER");
            addColumnIfMissing(conn, "patients", "bilateral_oophorectomy", "INTEGER NOT NULL DEFAULT 0");
            addColumnIfMissing(conn, "patients", "fracture_history", "INTEGER NOT NULL DEFAULT 0");
            addColumnIfMissing(conn, "patients", "kidney_stone", "INTEGER NOT NULL DEFAULT 0");
            addColumnIfMissing(conn, "patients", "tah_operation", "INTEGER NOT NULL DEFAULT 0");
            addColumnIfMissing(conn, "patients", "on_hrt", "INTEGER NOT NULL DEFAULT 0");
            logger.info("SQLite schema initialized successfully for GDSEMR-DEXA-2026.");
        }
    }

    private static void addColumnIfMissing(Connection conn, String table, String column, String definition) throws SQLException {
        try (Statement check = conn.createStatement();
             ResultSet rs = check.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rs.next()) {
                if (column.equalsIgnoreCase(rs.getString("name"))) return;
            }
        }
        try (Statement alter = conn.createStatement()) {
            alter.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
        }
    }
}
