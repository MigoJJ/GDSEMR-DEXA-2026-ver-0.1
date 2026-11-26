package com.gdsemr.dexa.core.rules;

import com.gdsemr.dexa.core.model.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class LumbarSpineRuleEngineTest {

    private LumbarSpineRuleEngine engine;
    private LumbarSpineData yaySpineData;

    @BeforeEach
    void setUp() {
        engine = new LumbarSpineRuleEngine();

        // yay.pdf AP Spine data:
        // L1: 0.788, T -2.4 / L2: 0.874, T -2.1 / L3: 0.931, T -2.2 / L4: 0.845, T -2.8
        // L1-L4 combo: 0.861, T -2.4
        // L1-L3 combo: 0.869, T -2.2
        // L3-L4 combo: 0.883, T -2.6
        yaySpineData = new LumbarSpineData();
        yaySpineData.setVertebraScore(SpineVertebra.L1, BoneScore.of("L1", 0.788, -2.4, -0.7));
        yaySpineData.setVertebraScore(SpineVertebra.L2, BoneScore.of("L2", 0.874, -2.1, -0.4));
        yaySpineData.setVertebraScore(SpineVertebra.L3, BoneScore.of("L3", 0.931, -2.2, -0.7));
        yaySpineData.setVertebraScore(SpineVertebra.L4, BoneScore.of("L4", 0.845, -2.8, -1.5));

        yaySpineData.setCombinationScore(SpineCombination.L1_L4, BoneScore.of("L1-L4", 0.861, -2.4, -0.7));
        yaySpineData.setCombinationScore(SpineCombination.L1_L3, BoneScore.of("L1-L3", 0.869, -2.2, -0.6));
        yaySpineData.setCombinationScore(SpineCombination.L3_L4, BoneScore.of("L3-L4", 0.883, -2.6, -1.0));
    }

    @Test
    @DisplayName("Normal evaluation without flags selects standard L1-L4 combination")
    void testStandardEvaluation() {
        LumbarEvaluationResult result = engine.evaluate(yaySpineData, null);

        assertThat(result.isSpineUsable()).isTrue();
        assertThat(result.getIncludedVertebrae()).containsExactlyInAnyOrder(SpineVertebra.L1, SpineVertebra.L2, SpineVertebra.L3, SpineVertebra.L4);
        assertThat(result.getExcludedVertebrae()).isEmpty();
        assertThat(result.getSelectedCombination()).isEqualTo(SpineCombination.L1_L4);
        assertThat(result.getSelectedScore().getTScore()).isEqualTo(-2.4);
        assertThat(result.getSelectedScore().getBmd()).isEqualTo(0.861);
        assertThat(result.getAuditRationale()).contains("편차 1.0 이상이 없고 배제 사유도 없어");
    }

    @Test
    @DisplayName("Detects adjacent T-score discrepancy >= 1.0 and generates audit warning")
    void testDiscrepancyDetection() {
        LumbarSpineData data = new LumbarSpineData();
        data.setVertebraScore(SpineVertebra.L1, BoneScore.of("L1", 0.788, -2.4, -0.7));
        data.setVertebraScore(SpineVertebra.L2, BoneScore.of("L2", 1.050, -1.1, 0.2)); // diff |(-2.4) - (-1.1)| = 1.3 >= 1.0
        data.setVertebraScore(SpineVertebra.L3, BoneScore.of("L3", 0.931, -2.2, -0.7));
        data.setVertebraScore(SpineVertebra.L4, BoneScore.of("L4", 0.845, -2.5, -1.0));

        LumbarEvaluationResult result = engine.evaluate(data, null);

        assertThat(result.getWarnings()).anyMatch(w -> w.contains("편차 1.3 >= 1.0"));
    }

    @Test
    @DisplayName("Excludes L4 when compression fracture or discrepancy flag is confirmed, recommending L1-L3")
    void testExclusionOfL4() {
        List<LumbarClinicalFlag> flags = List.of(
                new LumbarClinicalFlag(SpineVertebra.L4, LumbarExclusionReason.COMPRESSION_FRACTURE, "L4 압박 골절 소견", true)
        );

        LumbarEvaluationResult result = engine.evaluate(yaySpineData, flags);

        assertThat(result.isSpineUsable()).isTrue();
        assertThat(result.getExcludedVertebrae()).containsExactly(SpineVertebra.L4);
        assertThat(result.getIncludedVertebrae()).containsExactlyInAnyOrder(SpineVertebra.L1, SpineVertebra.L2, SpineVertebra.L3);
        assertThat(result.getSelectedCombination()).isEqualTo(SpineCombination.L1_L3);
        assertThat(result.getSelectedScore().getTScore()).isEqualTo(-2.2);
        assertThat(result.getAuditRationale()).contains("L4[압박 골절 (Compression Fracture) (L4 압박 골절 소견)]");
    }

    @Test
    @DisplayName("When 3 vertebrae are excluded, spine is marked unusable (< 2 valid vertebrae remaining)")
    void testUnusableWhenThreeExcluded() {
        List<LumbarClinicalFlag> flags = List.of(
                new LumbarClinicalFlag(SpineVertebra.L1, LumbarExclusionReason.HARDWARE_ARTIFACT, "L1-L2 유합술 보형물", true),
                new LumbarClinicalFlag(SpineVertebra.L2, LumbarExclusionReason.HARDWARE_ARTIFACT, "L1-L2 유합술 보형물", true),
                new LumbarClinicalFlag(SpineVertebra.L3, LumbarExclusionReason.DEGENERATIVE_CHANGE, "L3 심한 골극 형성", true)
        );

        LumbarEvaluationResult result = engine.evaluate(yaySpineData, flags);

        assertThat(result.isSpineUsable()).isFalse();
        assertThat(result.getExcludedVertebrae()).hasSize(3);
        assertThat(result.getWarnings()).anyMatch(w -> w.contains("적합 분절이 1개로 최소 기준(2부위) 미달"));
        assertThat(result.getAuditRationale()).contains("요추 판독 불가 판정");
    }

    @Test
    @DisplayName("Cherry-picking prevention: flags cutRiskAlert if arbitrary combination selected without clinical flags")
    void testCherryPickingPrevention() {
        LumbarEvaluationResult eval = engine.evaluate(yaySpineData, null);

        // User attempts to pick L3-L4 arbitrarily (because T is -2.6 vs L1-L4's -2.4)
        boolean valid = engine.validateCustomSelection(SpineCombination.L3_L4, eval);

        assertThat(valid).isFalse();
        assertThat(eval.isCutRiskAlert()).isTrue();
        assertThat(eval.getWarnings()).anyMatch(w -> w.contains("배제 사유(편차 >= 1.0, 골절, 퇴행성 등) 없이 임의 배제되었습니다"));
    }
}
