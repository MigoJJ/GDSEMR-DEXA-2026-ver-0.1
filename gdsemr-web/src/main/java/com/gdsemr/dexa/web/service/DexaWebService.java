package com.gdsemr.dexa.web.service;

import com.gdsemr.dexa.core.contract.DxaParsingContract;
import com.gdsemr.dexa.core.contract.DxaStorageContract;
import com.gdsemr.dexa.core.model.*;
import com.gdsemr.dexa.core.rules.DxaInterpretationEngine;
import com.gdsemr.dexa.parser.LunarDpxDicomParser;
import com.gdsemr.dexa.storage.DatabaseManager;
import com.gdsemr.dexa.storage.SqliteDxaStorageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public class DexaWebService {

    private static final Logger logger = LoggerFactory.getLogger(DexaWebService.class);

    private final DxaParsingContract parser;
    private final DxaStorageContract storage;
    private final DxaInterpretationEngine interpretationEngine;

    public DexaWebService() {
        this(new LunarDpxDicomParser(), new SqliteDxaStorageService(new DatabaseManager()), new DxaInterpretationEngine());
    }

    public DexaWebService(DxaParsingContract parser, DxaStorageContract storage, DxaInterpretationEngine interpretationEngine) {
        this.parser = parser;
        this.storage = storage;
        this.interpretationEngine = interpretationEngine;
    }

    public void init() throws Exception {
        storage.initializeDatabase();
    }

    public DxaScanData parseDicom(InputStream inputStream, String fileName) throws Exception {
        File temp = Files.createTempFile("gdsemr_upload_", ".dcm").toFile();
        temp.deleteOnExit();
        try {
            try (OutputStream out = new FileOutputStream(temp)) {
                inputStream.transferTo(out);
            }
            return parser.parse(temp);
        } finally {
            if (temp.exists()) {
                temp.delete();
            }
        }
    }

    public OverallDxaDiagnosis interpret(DxaScanData scanData,
                                         List<LumbarClinicalFlag> clinicalFlags,
                                         LocalDate lastDenosumabDate,
                                         LocalDate priorDxaDate,
                                         LocalDate evaluationDate) {
        DenosumabAdministrationRecord lastRecord = null;
        if (lastDenosumabDate != null && scanData != null && scanData.getPatient() != null) {
            lastRecord = new DenosumabAdministrationRecord(
                    scanData.getPatient().getPatientId(),
                    lastDenosumabDate,
                    -2.5
            );
        }
        LocalDate evalDate = (evaluationDate != null) ? evaluationDate : LocalDate.now();
        return interpretationEngine.interpret(scanData, clinicalFlags, lastRecord, priorDxaDate, evalDate);
    }

    public long saveToEmr(DxaScanData scanData, OverallDxaDiagnosis diagnosis) throws Exception {
        if (scanData == null || scanData.getPatient() == null || scanData.getPatient().getPatientId() == null) {
            throw new IllegalArgumentException("환자 및 등록번호 정보가 필요합니다.");
        }
        String patientId = scanData.getPatient().getPatientId();
        return storage.saveExam(patientId, scanData, diagnosis);
    }

    public List<DenosumabAdministrationRecord> getDenosumabHistory(String patientId) throws Exception {
        return storage.findDenosumabRecordsByPatient(patientId);
    }

    public void recordDenosumab(String patientId, LocalDate date, Double tScore, String notes) throws Exception {
        DenosumabAdministrationRecord rec = new DenosumabAdministrationRecord(patientId, date, tScore != null ? tScore : -2.5);
        rec.setNotes(notes);
        storage.saveDenosumabRecord(rec);
    }

    public String loadCriteria(String lang) throws IOException {
        String res = "en".equalsIgnoreCase(lang)
                ? "/reference/diagnostic-criteria-en.txt"
                : "/reference/diagnostic-criteria-ko.txt";
        try (InputStream in = getClass().getResourceAsStream(res)) {
            if (in == null) throw new FileNotFoundException("판독 기준 리소스를 찾을 수 없습니다: " + res);
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
