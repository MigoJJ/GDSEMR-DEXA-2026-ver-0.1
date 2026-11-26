package com.gdsemr.dexa.parser;

import com.gdsemr.dexa.core.model.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.File;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Second, independent sample (different patient). The glyph library was learned from dicom003 only.
 * Expected values were read by eye from the zoomed report image.
 */
@DisplayName("Lunar DPX DICOM second sample (glyph reader, cross-sample)")
class DicomSecondSampleTest {

    private static final File SAMPLE = new File("/home/ittia/ittia/GDSEMR-DEXA-2026/DEXA_pdf_data/dicom005_001.dcm");

    private static DxaScanData parsed;

    private static DxaScanData scan() throws Exception {
        if (parsed == null) {
            assertThat(SAMPLE).as("DICOM sample must exist").exists();
            parsed = new LunarDpxPdfParser().parse(SAMPLE);
        }
        return parsed;
    }

    @Test
    @DisplayName("Lumbar vertebrae L1-L4 match the report image")
    void vertebrae() throws Exception {
        LumbarSpineData spine = scan().getLumbarSpine();
        assertVertebra(spine.getVertebraScore(SpineVertebra.L1), 0.805, -2.2, 75, 0.1, 102);
        assertVertebra(spine.getVertebraScore(SpineVertebra.L2), 0.833, -2.5, 74, -0.1, 99);
        assertVertebra(spine.getVertebraScore(SpineVertebra.L3), 0.827, -3.1, 69, -0.7, 90);
        assertVertebra(spine.getVertebraScore(SpineVertebra.L4), 0.748, -3.6, 63, -1.6, 79);
    }

    @Test
    @DisplayName("Lumbar combinations match the report image")
    void combinations() throws Exception {
        LumbarSpineData spine = scan().getLumbarSpine();
        assertVertebra(spine.getCombinationScore(SpineCombination.L1_L2), 0.820, -2.3, 75, 0.0, 100);
        assertVertebra(spine.getCombinationScore(SpineCombination.L1_L3), 0.822, -2.6, 72, -0.3, 96);
        assertVertebra(spine.getCombinationScore(SpineCombination.L1_L4), 0.800, -2.9, 70, -0.6, 92);
        assertVertebra(spine.getCombinationScore(SpineCombination.L2_L3), 0.830, -2.8, 71, -0.4, 95);
        assertVertebra(spine.getCombinationScore(SpineCombination.L2_L4), 0.798, -3.1, 68, -0.9, 88);
        assertVertebra(spine.getCombinationScore(SpineCombination.L3_L4), 0.784, -3.4, 66, -1.1, 85);
    }

    @Test
    @DisplayName("Femur rows match the report image")
    void femur() throws Exception {
        FemurData f = scan().getFemur();
        assertVertebra(f.getNeck(), 0.722, -1.8, 77, 0.0, 100);
        assertVertebra(f.getWards(), 0.538, -2.2, 64, 0.1, 103);
        assertVertebra(f.getTroch(), 0.574, -1.5, 78, -0.3, 95);
        assertThat(f.getShaft().getBmd()).isCloseTo(0.827, within(0.0015));
        assertVertebra(f.getTotal(), 0.714, -2.2, 73, -0.4, 93);
    }

    @Test
    @DisplayName("Readable cells are never flagged for review")
    void noReviewFlagsOnReadableTable() throws Exception {
        DxaScanData d = scan();
        for (SpineVertebra v : SpineVertebra.allLevels()) {
            assertThat(d.getLumbarSpine().getVertebraScore(v).getConfidenceLevel()).isNotEqualTo(ConfidenceLevel.REQUIRES_REVIEW);
        }
        for (SpineCombination c : SpineCombination.values()) {
            assertThat(d.getLumbarSpine().getCombinationScore(c).getConfidenceLevel()).isNotEqualTo(ConfidenceLevel.REQUIRES_REVIEW);
        }
        assertThat(d.getFemur().getTotal().getConfidenceLevel()).isNotEqualTo(ConfidenceLevel.REQUIRES_REVIEW);
    }

    private static void assertVertebra(BoneScore s, double bmd, double t, double ya, double z, double am) {
        assertThat(s).isNotNull();
        assertThat(s.getBmd()).isCloseTo(bmd, within(0.0015));
        assertThat(s.getTScore()).isCloseTo(t, within(0.05));
        assertThat(s.getYoungAdultPercent()).isCloseTo(ya, within(0.5));
        assertThat(s.getZScore()).isCloseTo(z, within(0.05));
        assertThat(s.getAgeMatchedPercent()).isCloseTo(am, within(0.5));
    }
}
