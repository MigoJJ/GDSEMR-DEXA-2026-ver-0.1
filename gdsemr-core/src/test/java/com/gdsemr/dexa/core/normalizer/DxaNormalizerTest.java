package com.gdsemr.dexa.core.normalizer;

import com.gdsemr.dexa.core.model.BoneScore;
import com.gdsemr.dexa.core.model.ConfidenceLevel;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class DxaNormalizerTest {

    @ParameterizedTest(name = "Raw score string \"{0}\" normalizes to {1}")
    @CsvSource({
            "-25, -2.5",
            "-24, -2.4",
            "-21, -2.1",
            "-22, -2.2",
            "-28, -2.8",
            "-23, -2.3",
            "-26, -2.6",
            "-10, -1.0",
            "-07, -0.7",
            "-13, -1.3",
            "15, 1.5",
            "-2.5, -2.5",
            "-0.7, -0.7",
            "0.5, 0.5"
    })
    @DisplayName("Dropped decimal point normalization for T-score/Z-score")
    void testScoreNormalization(String rawText, double expected) {
        BoneScore score = new BoneScore();
        Double normalized = DxaNormalizer.parseAndNormalizeScore(rawText, score, "T-score");

        assertThat(normalized).isEqualTo(expected);
        if (rawText.contains(".") || rawText.equals("0")) {
            assertThat(score.getConfidenceLevel()).isEqualTo(ConfidenceLevel.HIGH);
        } else {
            assertThat(score.getConfidenceLevel()).isEqualTo(ConfidenceLevel.MEDIUM);
            assertThat(score.getParsingNotes()).anyMatch(n -> n.contains("소수점 누락 보정"));
        }
    }

    @ParameterizedTest(name = "BMD string \"{0}\" normalizes to {1}")
    @CsvSource({
            "0.636, 0.636",
            "0.788, 0.788",
            "0523, 0.523",
            "0862, 0.862",
            "523, 0.523",
            "862, 0.862"
    })
    @DisplayName("BMD unit and decimal normalization")
    void testBmdNormalization(String rawText, double expected) {
        BoneScore score = new BoneScore();
        Double normalized = DxaNormalizer.parseAndNormalizeBmd(rawText, score);
        assertThat(normalized).isEqualTo(expected);
    }

    @Test
    @DisplayName("Height normalization handles OCR noise like '1s80cm' or '1580'")
    void testHeightNormalization() {
        assertThat(DxaNormalizer.parseAndNormalizeHeight("1s80cm")).isEqualTo(158.0);
        assertThat(DxaNormalizer.parseAndNormalizeHeight("158.0cm")).isEqualTo(158.0);
        assertThat(DxaNormalizer.parseAndNormalizeHeight("1580")).isEqualTo(158.0);
    }

    @Test
    @DisplayName("Weight normalization handles OCR noise like '410kg' or '41.0kg'")
    void testWeightNormalization() {
        assertThat(DxaNormalizer.parseAndNormalizeWeight("410kg")).isEqualTo(41.0);
        assertThat(DxaNormalizer.parseAndNormalizeWeight("41.0kg")).isEqualTo(41.0);
        assertThat(DxaNormalizer.parseAndNormalizeWeight("410")).isEqualTo(41.0);
    }
}
