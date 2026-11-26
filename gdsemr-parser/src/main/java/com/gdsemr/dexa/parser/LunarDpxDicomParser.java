package com.gdsemr.dexa.parser;

import com.gdsemr.dexa.core.contract.DxaParsingContract;
import com.gdsemr.dexa.core.model.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Parser for GE Healthcare Lunar DPX DICOM secondary-capture reports.
 * Header fields come from DICOM tags. Table values are read by glyph matching when the report layout
 * matches a verified configuration; anything that cannot be rebuilt exactly is flagged for review.
 */
public class LunarDpxDicomParser implements DxaParsingContract {

    private static final Logger logger = LoggerFactory.getLogger(LunarDpxDicomParser.class);

    private static final String MODEL = "Lunar DPX";
    private static final String SOFTWARE = "13.60.033";
    private static final String PROTOCOL = "All sites";
    private static final int PAGE_ROWS = 1100;
    private static final int PAGE_COLS = 852;

    private static final int[] SPINE_BOX = {446, 250, 806, 384};
    private static final int[] FEMUR_BOX = {446, 470, 806, 590};
    private static final int MIN_TEXT_BAND_HEIGHT = 5;
    private static final List<String> SPINE_ROWS = List.of(
            "L1", "L2", "L3", "L4", "L1-L2", "L1-L3", "L1-L4", "L2-L3", "L2-L4", "L3-L4");
    private static final List<String> FEMUR_ROWS = List.of("Neck", "Wards", "Troch", "Shaft", "Total");

    private static final Pattern BMD_TEXT = Pattern.compile("\\d\\.\\d{3}");
    private static final Pattern SCORE_TEXT = Pattern.compile("-?\\d\\.\\d");
    private static final Pattern PERCENT_TEXT = Pattern.compile("\\d{2,3}");
    private static final double COMBINATION_BMD_TOLERANCE = 0.03;

    private static GlyphTableReader glyphReader;

    @Override
    public boolean supports(String mimeTypeOrExtension) {
        return mimeTypeOrExtension != null && mimeTypeOrExtension.toLowerCase().endsWith(".dcm");
    }

    @Override
    public DxaScanData parse(File file) throws Exception {
        DicomFile dicom = DicomFile.read(file);
        DxaScanData scanData = new DxaScanData();
        applyDicomHeader(dicom, scanData);
        applyExamDefaults(scanData);

        if (!isVerifiedLayout(dicom)) {
            logger.warn("Report layout is not verified; table values not extracted: {}", file.getName());
            return scanData;
        }

        if (glyphReader == null) glyphReader = GlyphTableReader.loadDefault();
        boolean[][] ink = GlyphTableReader.inkMask(dicom.rows(), dicom.columns(), dicom.samplesPerPixel(), dicom.pixelData());
        readSpine(ink, scanData.getLumbarSpine());
        readFemur(ink, scanData.getFemur());
        flagInconsistentCombinations(scanData.getLumbarSpine());
        return scanData;
    }

    @Override
    public DxaScanData parse(InputStream inputStream, String fileName) throws Exception {
        File tempFile = File.createTempFile("dexa_upload_", ".dcm");
        tempFile.deleteOnExit();
        try (OutputStream out = new BufferedOutputStream(new FileOutputStream(tempFile))) {
            inputStream.transferTo(out);
        }
        return parse(tempFile);
    }

    private boolean isVerifiedLayout(DicomFile dicom) {
        return MODEL.equals(dicom.string(0x00081090))
                && SOFTWARE.equals(dicom.string(0x00181020))
                && PROTOCOL.equals(dicom.string(0x00181030))
                && dicom.rows() == PAGE_ROWS
                && dicom.columns() == PAGE_COLS
                && dicom.samplesPerPixel() == 3
                && dicom.bitsAllocated() == 8
                && dicom.planarConfiguration() == 0;
    }

    private void readSpine(boolean[][] ink, LumbarSpineData spine) {
        List<List<String>> rows = readTableRows(ink, SPINE_BOX, SPINE_ROWS.size());
        if (rows == null) {
            logger.warn("Spine table layout not found");
            return;
        }
        for (int i = 0; i < SPINE_ROWS.size(); i++) {
            String label = SPINE_ROWS.get(i);
            BoneScore score = buildScore(label, rows.get(i));
            if (label.contains("-")) {
                SpineCombination combo = SpineCombination.fromLabel(label);
                if (combo != null) spine.setCombinationScore(combo, score);
            } else {
                spine.setVertebraScore(SpineVertebra.valueOf(label), score);
            }
        }
    }

    private void readFemur(boolean[][] ink, FemurData femur) {
        femur.setLaterality("Left");
        List<List<String>> rows = readTableRows(ink, FEMUR_BOX, FEMUR_ROWS.size());
        if (rows == null) {
            logger.warn("Femur table layout not found");
            return;
        }
        femur.setNeck(buildScore("Neck", rows.get(0)));
        femur.setWards(buildScore("Wards", rows.get(1)));
        femur.setTroch(buildScore("Troch", rows.get(2)));
        femur.setShaft(buildScore("Shaft", rows.get(3)));
        femur.setTotal(buildScore("Total", rows.get(4)));
    }

    /**
     * Returns the value cells of the last {@code expected} text rows in the box (the first token of each row is its label).
     * Null when fewer rows are present; a null cell means that token could not be rebuilt.
     */
    private List<List<String>> readTableRows(boolean[][] ink, int[] box, int expected) {
        List<GlyphTableReader.Band> bands = new ArrayList<>();
        for (GlyphTableReader.Band b : GlyphTableReader.textBands(ink, box[0], box[1], box[2], box[3])) {
            if (b.height() >= MIN_TEXT_BAND_HEIGHT) bands.add(b);
        }
        if (bands.size() < expected) return null;

        List<List<String>> rows = new ArrayList<>();
        for (GlyphTableReader.Band band : bands.subList(bands.size() - expected, bands.size())) {
            List<int[]> tokens = GlyphTableReader.tokens(ink, band, box[0], box[2]);
            List<String> cells = new ArrayList<>();
            for (int[] t : tokens.subList(1, tokens.size())) {
                boolean[][] tok = GlyphTableReader.crop(ink, band, box[0], t[0], t[1]);
                cells.add(glyphReader.decode(tok));
            }
            rows.add(cells);
        }
        return rows;
    }

    /** Cells in order: BMD, Young-Adult %, T-score, Age-matched %, Z-score. */
    private BoneScore buildScore(String label, List<String> cells) {
        BoneScore score = new BoneScore();
        score.setRegion(label);
        if (cells == null || cells.size() != 5) {
            flagReview(score, label + " 행 셀 수 불일치");
            return score;
        }

        Double bmd = readBmd(cells.get(0));
        if (bmd == null) flagReview(score, label + " BMD 판독 불가 ('" + cells.get(0) + "')");
        score.setBmd(bmd);

        Double ya = readPercent(cells.get(1), score, label + " Young-Adult %");
        Double tScore = readScore(cells.get(2), score, label + " T-score");
        Double am = readPercent(cells.get(3), score, label + " Age-matched %");
        Double zScore = readScore(cells.get(4), score, label + " Z-score");

        score.setYoungAdultPercent(ya);
        score.setTScore(tScore);
        score.setAgeMatchedPercent(am);
        score.setZScore(zScore);

        checkSign(score, tScore, ya, label + " T-score");
        checkSign(score, zScore, am, label + " Z-score");
        if (bmd != null && (bmd < 0.2 || bmd > 2.5)) flagReview(score, label + " BMD 범위 이탈: " + bmd);
        if (tScore != null && (tScore < -10.0 || tScore > 10.0)) flagReview(score, label + " T-score 범위 이탈: " + tScore);
        return score;
    }

    private Double readBmd(String text) {
        return text != null && BMD_TEXT.matcher(text).matches() ? Double.parseDouble(text) : null;
    }

    private Double readPercent(String text, BoneScore score, String field) {
        if ("-".equals(text)) return null;
        if (text == null || !PERCENT_TEXT.matcher(text).matches()) {
            flagReview(score, field + " 판독 불가 ('" + text + "')");
            return null;
        }
        return Double.parseDouble(text);
    }

    private Double readScore(String text, BoneScore score, String field) {
        if ("-".equals(text)) return null;
        if (text == null || !SCORE_TEXT.matcher(text).matches()) {
            flagReview(score, field + " 판독 불가 ('" + text + "')");
            return null;
        }
        return Double.parseDouble(text);
    }

    /** The printed sign must agree with the reference percentage (below 100 means negative). Values are never rewritten. */
    private void checkSign(BoneScore score, Double value, Double percent, String field) {
        if (value == null || percent == null || value == 0.0 || percent == 100.0) return;
        boolean expectedNegative = percent < 100.0;
        if ((value < 0) != expectedNegative) {
            flagReview(score, field + " 부호가 기준 % 와 불일치 (value " + value + ", % " + percent + ")");
        }
    }

    /** A combination BMD is close to the mean of its vertebrae; a large gap means a misread digit. */
    private void flagInconsistentCombinations(LumbarSpineData spine) {
        for (SpineCombination combo : SpineCombination.values()) {
            BoneScore c = spine.getCombinationScore(combo);
            if (c == null || c.getBmd() == null) continue;
            List<Double> members = new ArrayList<>();
            for (SpineVertebra v : combo.getIncludedVertebrae()) {
                BoneScore s = spine.getVertebraScore(v);
                if (s == null || s.getBmd() == null) {
                    members.clear();
                    break;
                }
                members.add(s.getBmd());
            }
            if (members.isEmpty()) continue;
            double mean = members.stream().mapToDouble(Double::doubleValue).average().orElse(Double.NaN);
            if (Math.abs(c.getBmd() - mean) > COMBINATION_BMD_TOLERANCE) {
                flagReview(c, combo.getLabel() + " BMD 구성 척추 평균과 불일치 (" + c.getBmd() + " vs " + Math.round(mean * 1000) / 1000.0 + ")");
                for (SpineVertebra v : combo.getIncludedVertebrae()) {
                    flagReview(spine.getVertebraScore(v), v.getLabel() + " BMD 복합 행과 불일치");
                }
            }
        }
    }

    private void flagReview(BoneScore score, String note) {
        score.setConfidenceLevel(ConfidenceLevel.REQUIRES_REVIEW);
        score.addNote(note);
    }

    private void applyDicomHeader(DicomFile dicom, DxaScanData scanData) {
        PatientInfo p = scanData.getPatient();
        p.setName(dicom.string(0x00100010));
        p.setPatientId(dicom.string(0x00100020));
        p.setSex(dicom.string(0x00100040));
        p.setEthnic(dicom.string(0x00102160));

        String birth = dicom.string(0x00100030);
        if (birth != null && birth.matches("\\d{8}")) {
            p.setBirthDate(LocalDate.parse(birth, DateTimeFormatter.BASIC_ISO_DATE));
        }
        String age = dicom.string(0x00101010);
        if (age != null && age.matches("\\d+Y")) {
            p.setAgeYears(Double.parseDouble(age.substring(0, age.length() - 1)));
        }
        String heightM = dicom.string(0x00101020);
        if (heightM != null) p.setHeightCm(Double.parseDouble(heightM) * 100.0);
        String weight = dicom.string(0x00101030);
        if (weight != null) p.setWeightKg(Double.parseDouble(weight));

        DxaExamInfo exam = scanData.getExam();
        String studyDate = dicom.string(0x00080020);
        String studyTime = dicom.string(0x00080030);
        if (studyDate != null && studyDate.matches("\\d{8}")) {
            LocalDate date = LocalDate.parse(studyDate, DateTimeFormatter.BASIC_ISO_DATE);
            exam.setExamDate(date);
            if (studyTime != null && studyTime.length() >= 6) {
                exam.setMeasuredDateTime(LocalDateTime.of(date, LocalTime.parse(studyTime.substring(0, 6), DateTimeFormatter.ofPattern("HHmmss"))));
            }
        }
        exam.setHospitalName(dicom.string(0x00080080));
        exam.setEquipmentModel(dicom.string(0x00081090));
        exam.setManufacturer(dicom.string(0x00080070));
    }

    private void applyExamDefaults(DxaScanData scanData) {
        DxaExamInfo exam = scanData.getExam();
        if (exam.getEquipmentModel() == null) exam.setEquipmentModel("Lunar DPX");
        if (exam.getManufacturer() == null) exam.setManufacturer("GE Healthcare");
        if (exam.getHospitalName() == null || exam.getHospitalName().isBlank()) exam.setHospitalName("지디스내과");
    }
}
