package com.gdsemr.dexa.core.normalizer;

import com.gdsemr.dexa.core.model.BoneScore;
import com.gdsemr.dexa.core.model.ConfidenceLevel;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class DxaNormalizerTest {

    @ParameterizedTest(name = "T/Z score \"{0}\" is accepted as {1}")
    @CsvSource({"-2.5, -2.5", "-0.7, -0.7", "0.5, 0.5", "1.6, 1.6", "-1.0, -1.0"})
    @DisplayName("Well-formed T/Z score is accepted unchanged")
    void wellFormedScoreAccepted(String text, double expected) {
        BoneScore score = new BoneScore();
        assertThat(DxaNormalizer.parseAndNormalizeScore(text, score, "T-score")).isEqualTo(expected);
        assertThat(score.getConfidenceLevel()).isEqualTo(ConfidenceLevel.HIGH);
    }

    @ParameterizedTest(name = "T/Z score \"{0}\" without a decimal point is rejected")
    @ValueSource(strings = {"-25", "-07", "15", "21", "-2"})
    @DisplayName("Score without a decimal point is not repaired and is flagged for review")
    void scoreWithoutDecimalRejected(String text) {
        BoneScore score = new BoneScore();
        assertThat(DxaNormalizer.parseAndNormalizeScore(text, score, "T-score")).isNull();
        assertThat(score.getConfidenceLevel()).isEqualTo(ConfidenceLevel.REQUIRES_REVIEW);
    }

    @Test
    @DisplayName("Score outside [-10, +10] keeps its value and is flagged for review")
    void scoreOutOfRangeFlagged() {
        BoneScore score = new BoneScore();
        assertThat(DxaNormalizer.normalizeScore(15.0, score, "T-score")).isEqualTo(15.0);
        assertThat(score.getConfidenceLevel()).isEqualTo(ConfidenceLevel.REQUIRES_REVIEW);
    }

    @ParameterizedTest(name = "BMD \"{0}\" is accepted as {1}")
    @CsvSource({"0.636, 0.636", "0.788, 0.788", "1.066, 1.066"})
    @DisplayName("Well-formed BMD is accepted unchanged")
    void wellFormedBmdAccepted(String text, double expected) {
        BoneScore score = new BoneScore();
        assertThat(DxaNormalizer.parseAndNormalizeBmd(text, score)).isEqualTo(expected);
        assertThat(score.getConfidenceLevel()).isEqualTo(ConfidenceLevel.HIGH);
    }

    @ParameterizedTest(name = "BMD \"{0}\" without the d.ddd format is rejected")
    @ValueSource(strings = {"0523", "523", "52.3", "0.52"})
    @DisplayName("BMD without the d.ddd format is not repaired and is flagged for review")
    void malformedBmdRejected(String text) {
        BoneScore score = new BoneScore();
        assertThat(DxaNormalizer.parseAndNormalizeBmd(text, score)).isNull();
        assertThat(score.getConfidenceLevel()).isEqualTo(ConfidenceLevel.REQUIRES_REVIEW);
    }
}
