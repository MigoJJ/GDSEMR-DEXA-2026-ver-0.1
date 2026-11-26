package com.gdsemr.dexa.core.rules;

import com.gdsemr.dexa.core.model.WhoClassification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WhoRuleEngineTest {

    private final WhoRuleEngine engine = new WhoRuleEngine();

    @ParameterizedTest(name = "T-score {0} should be classified as {1}")
    @CsvSource({
            "0.5, NORMAL",
            "0.0, NORMAL",
            "-1.0, NORMAL",
            "-1.1, OSTEOPENIA",
            "-2.0, OSTEOPENIA",
            "-2.4, OSTEOPENIA",
            "-2.49, OSTEOPENIA",
            "-2.5, OSTEOPOROSIS",
            "-2.6, OSTEOPOROSIS",
            "-3.5, OSTEOPOROSIS"
    })
    @DisplayName("WHO T-score boundary classification")
    void testWhoClassification(double tScore, WhoClassification expected) {
        assertThat(engine.classify(tScore)).isEqualTo(expected);
    }

    @Test
    @DisplayName("Null T-score throws IllegalArgumentException")
    void testNullScoreThrows() {
        assertThatThrownBy(() -> engine.classify(null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("Helper predicates verify exact boolean flags")
    void testHelperPredicates() {
        assertThat(engine.isNormal(-0.9)).isTrue();
        assertThat(engine.isNormal(-1.0)).isTrue();
        assertThat(engine.isNormal(-1.1)).isFalse();

        assertThat(engine.isOsteopenia(-1.5)).isTrue();
        assertThat(engine.isOsteopenia(-2.4)).isTrue();
        assertThat(engine.isOsteopenia(-2.5)).isFalse();

        assertThat(engine.isOsteoporosis(-2.5)).isTrue();
        assertThat(engine.isOsteoporosis(-3.0)).isTrue();
        assertThat(engine.isOsteoporosis(-2.4)).isFalse();
    }
}
