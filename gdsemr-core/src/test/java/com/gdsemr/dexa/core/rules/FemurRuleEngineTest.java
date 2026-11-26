package com.gdsemr.dexa.core.rules;

import com.gdsemr.dexa.core.model.BoneScore;
import com.gdsemr.dexa.core.model.FemurData;
import com.gdsemr.dexa.core.model.FemurEvaluationResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class FemurRuleEngineTest {

    private final FemurRuleEngine engine = new FemurRuleEngine();

    @Test
    @DisplayName("Selects Neck when Neck T-score is lower than Total")
    void testSelectsNeckWhenLower() {
        FemurData data = new FemurData();
        data.setNeck(BoneScore.of("Neck", 0.636, -2.5, -1.3));
        data.setTotal(BoneScore.of("Total", 0.694, -2.3, -1.2));

        FemurEvaluationResult result = engine.evaluate(data);

        assertThat(result.getSelectedRegion()).isEqualTo("Neck");
        assertThat(result.getSelectedScore().getTScore()).isEqualTo(-2.5);
        assertThat(result.getRationale()).contains("Neck(T -2.5)이 Total(T -2.3)보다 낮거나 같아");
    }

    @Test
    @DisplayName("Selects Total when Total T-score is lower than Neck")
    void testSelectsTotalWhenLower() {
        FemurData data = new FemurData();
        data.setNeck(BoneScore.of("Neck", 0.720, -1.8, -0.9));
        data.setTotal(BoneScore.of("Total", 0.650, -2.4, -1.4));

        FemurEvaluationResult result = engine.evaluate(data);

        assertThat(result.getSelectedRegion()).isEqualTo("Total");
        assertThat(result.getSelectedScore().getTScore()).isEqualTo(-2.4);
    }

    @Test
    @DisplayName("Warns if non-standard regions (Wards or Troch) are lower but rejects them as sole criterion")
    void testWarnsOnLowerWardsOrTrochanter() {
        FemurData data = new FemurData();
        data.setNeck(BoneScore.of("Neck", 0.750, -1.8, -0.9));
        data.setTotal(BoneScore.of("Total", 0.740, -1.9, -1.0));
        data.setWards(BoneScore.of("Wards", 0.500, -2.7, -1.8)); // severely low, but cannot be used alone!
        data.setTroch(BoneScore.of("Troch", 0.520, -2.6, -1.5));

        FemurEvaluationResult result = engine.evaluate(data);

        // Standard selection must strictly be Neck or Total (Total: -1.9)
        assertThat(result.getSelectedRegion()).isEqualTo("Total");
        assertThat(result.getSelectedScore().getTScore()).isEqualTo(-1.9);

        // Must flag explicit warnings for Wards and Trochanter cut prevention
        assertThat(result.getWarnings()).anyMatch(w -> w.contains("Ward's triangle T-score(-2.7)는 Neck/Total보다 낮더라도 단독 진단 기준 부위로 인정되지 않습니다"));
        assertThat(result.getWarnings()).anyMatch(w -> w.contains("Trochanter T-score(-2.6)는 단독 진단 기준 부위로 인정되지 않습니다"));
    }
}
