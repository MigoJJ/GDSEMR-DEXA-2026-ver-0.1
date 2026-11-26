package com.gdsemr.dexa.core.rules;

import com.gdsemr.dexa.core.model.PatientInfo;
import com.gdsemr.dexa.core.rules.ScoreBasisRules.Basis;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class ScoreBasisRulesTest {

    private final ScoreBasisRules rules = new ScoreBasisRules();

    private static PatientInfo patient(double age, String sex, Boolean postmenopausal) {
        PatientInfo p = new PatientInfo("000000-0000000", "환자", null, age, sex, 160.0, 55.0, "Asian");
        p.setPostmenopausal(postmenopausal);
        return p;
    }

    @ParameterizedTest(name = "SCORE-SEL-01 male age {0} -> {1}")
    @CsvSource({"50, WHO_T_SCORE", "72, WHO_T_SCORE", "49.9, Z_SCORE_AGE_RANGE", "36, Z_SCORE_AGE_RANGE"})
    @DisplayName("SCORE-SEL-01: men use T-score from 50 and Z-score below 50")
    void maleByAge(double age, Basis expected) {
        assertThat(rules.evaluate(patient(age, "M", null)).basis()).isEqualTo(expected);
    }

    @Test
    @DisplayName("SCORE-SEL-01: premenopausal woman (36, not postmenopausal) uses Z-score")
    void premenopausalWomanUsesZ() {
        assertThat(rules.evaluate(patient(36, "F", false)).basis()).isEqualTo(Basis.Z_SCORE_AGE_RANGE);
    }

    @Test
    @DisplayName("SCORE-SEL-01: postmenopausal woman uses T-score")
    void postmenopausalWomanUsesT() {
        assertThat(rules.evaluate(patient(68, "F", true)).basis()).isEqualTo(Basis.WHO_T_SCORE);
    }

    @Test
    @DisplayName("SCORE-SEL-01: woman 36 with unknown menopausal status is premenopausal by age (under 40) -> Z-score")
    void under40UnknownIsPremenopausal() {
        assertThat(rules.evaluate(patient(36, "F", null)).basis()).isEqualTo(Basis.Z_SCORE_AGE_RANGE);
    }

    @Test
    @DisplayName("SCORE-SEL-01: woman 36 checked as postmenopausal uses T-score regardless of age")
    void under40PostmenopausalUsesT() {
        assertThat(rules.evaluate(patient(36, "F", true)).basis()).isEqualTo(Basis.WHO_T_SCORE);
    }

    @Test
    @DisplayName("SCORE-SEL-01: woman 45 with unknown menopausal status is sent for review, never guessed")
    void unknownMenopauseRequiresReview() {
        ScoreBasisRules.Decision d = rules.evaluate(patient(45, "F", null));
        assertThat(d.basis()).isEqualTo(Basis.REVIEW_REQUIRED);
        assertThat(d.requiresReview()).isTrue();
    }

    @Test
    @DisplayName("SCORE-SEL-01: missing age requires review")
    void missingAgeRequiresReview() {
        PatientInfo noAge = new PatientInfo("000000-0000000", "환자", null, null, "F", null, null, null);
        assertThat(rules.evaluate(noAge).basis()).isEqualTo(Basis.REVIEW_REQUIRED);
    }

    @Test
    @DisplayName("ZSCORE-LOW-01: under 18 uses Z-score only")
    void pediatricUsesZ() {
        assertThat(rules.evaluate(patient(15, "M", null)).basis()).isEqualTo(Basis.Z_SCORE_AGE_RANGE);
    }

    @Test
    @DisplayName("SCORE-SEL-01: unknown sex requires review")
    void unknownSexRequiresReview() {
        assertThat(rules.evaluate(patient(60, null, null)).basis()).isEqualTo(Basis.REVIEW_REQUIRED);
    }

    @Test
    @DisplayName("SCORE-SEL-01: bilateral oophorectomy (surgical menopause) uses T-score even at age 36")
    void oophorectomyUsesT() {
        PatientInfo p = patient(36, "F", null);
        p.setBilateralOophorectomy(true);
        assertThat(rules.evaluate(p).basis()).isEqualTo(Basis.WHO_T_SCORE);
    }
}
