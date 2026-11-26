package com.gdsemr.dexa.parser;

import com.gdsemr.dexa.core.model.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Values below were read by eye from the 3x-zoomed DICOM report image (dicom003_001.dcm),
 * not taken from any OCR output.
 */
@DisplayName("Lunar DPX DICOM secondary capture extraction")
class DicomExtractionTest {

    private static final File SAMPLE = new File("/home/ittia/ittia/GDSEMR-DEXA-2026/DEXA_pdf_data/dicom003_001.dcm");

    private static DxaScanData parsed;

    private static DxaScanData scan() throws Exception {
        if (parsed == null) {
            assertThat(SAMPLE).as("DICOM sample must exist").exists();
            parsed = new LunarDpxPdfParser().parse(SAMPLE);
        }
        return parsed;
    }

    @Test
    @DisplayName("Header: height, weight, age and exam date come from DICOM tags")
    void header() throws Exception {
        DxaScanData d = scan();
        assertThat(d.getPatient().getHeightCm()).isCloseTo(151.0, within(0.01));
        assertThat(d.getPatient().getWeightKg()).isCloseTo(52.0, within(0.01));
        assertThat(d.getPatient().getAgeYears()).isCloseTo(70.0, within(0.01));
        assertThat(d.getExam().getExamDate()).hasToString("2026-11-25");
        assertThat(d.getExam().getHospitalName()).isEqualTo("지디스내과");
    }

    @Test
    @DisplayName("Lumbar vertebrae L1-L4 match the report image")
    void vertebrae() throws Exception {
        LumbarSpineData spine = scan().getLumbarSpine();
        assertVertebra(spine.getVertebraScore(SpineVertebra.L1), 0.874, -1.6, 82, 0.5, 107);
        assertVertebra(spine.getVertebraScore(SpineVertebra.L2), 0.779, -2.9, 69, -0.7, 90);
        assertVertebra(spine.getVertebraScore(SpineVertebra.L3), 0.951, -2.0, 79, 0.1, 101);
        assertVertebra(spine.getVertebraScore(SpineVertebra.L4), 1.057, -1.1, 89, 0.8, 110);
    }

    @Test
    @DisplayName("Lumbar combinations match the report image")
    void combinations() throws Exception {
        LumbarSpineData spine = scan().getLumbarSpine();
        assertVertebra(spine.getCombinationScore(SpineCombination.L1_L2), 0.825, -2.3, 75, -0.1, 98);
        assertVertebra(spine.getCombinationScore(SpineCombination.L1_L3), 0.872, -2.2, 77, 0.0, 99);
        assertVertebra(spine.getCombinationScore(SpineCombination.L1_L4), 0.927, -1.8, 81, 0.3, 104);
        assertVertebra(spine.getCombinationScore(SpineCombination.L2_L3), 0.870, -2.4, 75, -0.2, 97);
        assertVertebra(spine.getCombinationScore(SpineCombination.L2_L4), 0.942, -1.9, 80, 0.1, 101);
        assertVertebra(spine.getCombinationScore(SpineCombination.L3_L4), 1.008, -1.5, 85, 0.6, 107);
    }

    @Test
    @DisplayName("Femur rows match the report image")
    void femur() throws Exception {
        FemurData f = scan().getFemur();
        assertVertebra(f.getNeck(), 0.625, -2.6, 66, -1.0, 84);
        assertVertebra(f.getWards(), 0.394, -3.2, 47, -1.0, 74);
        assertVertebra(f.getTroch(), 0.645, -0.8, 88, 0.1, 102);
        assertVertebra(f.getTotal(), 0.724, -2.1, 74, -0.6, 91);
    }

    @Test
    @DisplayName("T and Z signs agree with the reference percentages in every row")
    void signsFollowReferencePercentages() throws Exception {
        DxaScanData d = scan();
        for (Map.Entry<SpineVertebra, BoneScore> e : d.getLumbarSpine().getVertebraScores().entrySet()) {
            assertSignRule(e.getKey().name(), e.getValue());
        }
        for (Map.Entry<SpineCombination, BoneScore> e : d.getLumbarSpine().getCombinationScores().entrySet()) {
            assertSignRule(e.getKey().name(), e.getValue());
        }
        assertSignRule("Neck", d.getFemur().getNeck());
        assertSignRule("Wards", d.getFemur().getWards());
        assertSignRule("Troch", d.getFemur().getTroch());
        assertSignRule("Total", d.getFemur().getTotal());
    }

    private static void assertVertebra(BoneScore s, double bmd, double t, double ya, double z, double am) {
        assertThat(s).isNotNull();
        assertThat(s.getBmd()).isCloseTo(bmd, within(0.0015));
        assertThat(s.getTScore()).isCloseTo(t, within(0.05));
        assertThat(s.getYoungAdultPercent()).isCloseTo(ya, within(0.5));
        assertThat(s.getZScore()).isCloseTo(z, within(0.05));
        assertThat(s.getAgeMatchedPercent()).isCloseTo(am, within(0.5));
    }

    private static void assertSignRule(String name, BoneScore s) {
        assertThat(s).as(name).isNotNull();
        assertThat(s.getTScore()).as(name + " T").isNotNull();
        assertThat(s.getZScore()).as(name + " Z").isNotNull();
        if (Math.abs(s.getTScore()) >= 0.05) {
            assertThat(s.getYoungAdultPercent() < 100).as(name + " T sign vs YA%").isEqualTo(s.getTScore() < 0);
        }
        if (Math.abs(s.getZScore()) >= 0.05) {
            assertThat(s.getAgeMatchedPercent() < 100).as(name + " Z sign vs AM%").isEqualTo(s.getZScore() < 0);
        }
    }
}
