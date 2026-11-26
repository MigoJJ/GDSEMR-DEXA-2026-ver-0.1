package kr.co.gdsemr.dexa.engine;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SpineAdjudicatorTest {

    private final SpineAdjudicator adjudicator = new SpineAdjudicator();

    @Test
    @DisplayName("yay.pdf AP spine baseline: evaluates all 4 levels without exclusions")
    void testYayPdfBaselineEvaluation() {
        List<SpineAdjudicator.SpineMeasurement> measurements = List.of(
                new SpineAdjudicator.SpineMeasurement("L1", 0.788, -2.4, false),
                new SpineAdjudicator.SpineMeasurement("L2", 0.874, -2.1, false),
                new SpineAdjudicator.SpineMeasurement("L3", 0.931, -2.2, false),
                new SpineAdjudicator.SpineMeasurement("L4", 0.845, -2.8, false)
        );

        SpineAdjudicator.SpineEvaluationResult result = adjudicator.evaluate(measurements, null);

        assertThat(result.usable()).isTrue();
        assertThat(result.evaluatedScope()).isEqualTo("L1-L2-L3-L4");
        assertThat(result.includedLevels()).containsExactly("L1", "L2", "L3", "L4");
        assertThat(result.excludedLevels()).isEmpty();
        assertThat(result.meanTScore()).isEqualTo(-2.4);
        assertThat(result.meanBmd()).isEqualTo(0.859);
        assertThat(result.errors()).isEmpty();
    }

    @Test
    @DisplayName("Flags warning when OCR / needsManualFix is true")
    void testOcrFlagWarning() {
        List<SpineAdjudicator.SpineMeasurement> measurements = List.of(
                new SpineAdjudicator.SpineMeasurement("L1", 0.788, -2.4, true), // needsManualFix = true
                new SpineAdjudicator.SpineMeasurement("L2", 0.874, -2.1, false)
        );

        SpineAdjudicator.SpineEvaluationResult result = adjudicator.evaluate(measurements, null);

        assertThat(result.warnings()).anyMatch(w -> w.contains("L1 부위 수치에 OCR/수동 검수 플래그가 있습니다"));
    }

    @Test
    @DisplayName("Valid exclusion of L4 due to compression fracture calculates L1-L3 mean")
    void testValidExclusionOfL4() {
        List<SpineAdjudicator.SpineMeasurement> measurements = List.of(
                new SpineAdjudicator.SpineMeasurement("L1", 0.788, -2.4, false),
                new SpineAdjudicator.SpineMeasurement("L2", 0.874, -2.1, false),
                new SpineAdjudicator.SpineMeasurement("L3", 0.931, -2.2, false),
                new SpineAdjudicator.SpineMeasurement("L4", 0.845, -2.8, false)
        );

        List<SpineAdjudicator.ExclusionInput> exclusions = List.of(
                new SpineAdjudicator.ExclusionInput("L4", true, "FRACTURE", "L4 단순방사선상 압박골절 소견", null)
        );

        SpineAdjudicator.SpineEvaluationResult result = adjudicator.evaluate(measurements, exclusions);

        assertThat(result.usable()).isTrue();
        assertThat(result.evaluatedScope()).isEqualTo("L1-L2-L3");
        assertThat(result.includedLevels()).containsExactly("L1", "L2", "L3");
        assertThat(result.excludedLevels()).containsExactly("L4");
        assertThat(result.meanTScore()).isEqualTo(-2.2);
        assertThat(result.errors()).isEmpty();
        assertThat(result.warnings()).anyMatch(w -> w.contains("요추 배제 분절(L4)이 반영되었습니다"));
    }

    @Test
    @DisplayName("Exclusion rejected when reasonDetail is blank")
    void testRejectsExclusionWithoutDetail() {
        List<SpineAdjudicator.SpineMeasurement> measurements = List.of(
                new SpineAdjudicator.SpineMeasurement("L1", 0.788, -2.4, false),
                new SpineAdjudicator.SpineMeasurement("L2", 0.874, -2.1, false),
                new SpineAdjudicator.SpineMeasurement("L3", 0.931, -2.2, false),
                new SpineAdjudicator.SpineMeasurement("L4", 0.845, -2.8, false)
        );

        List<SpineAdjudicator.ExclusionInput> exclusions = List.of(
                new SpineAdjudicator.ExclusionInput("L4", true, "DEGENERATIVE", "   ", null) // blank detail!
        );

        SpineAdjudicator.SpineEvaluationResult result = adjudicator.evaluate(measurements, exclusions);

        assertThat(result.usable()).isFalse();
        assertThat(result.errors()).anyMatch(e -> e.contains("L4 배제 시 상세 사유(퇴행성 변화, 골절, 보형물, 영상 근거 등)를 반드시 기재해야 합니다"));
    }

    @Test
    @DisplayName("When 3 vertebrae are excluded (< 2 remaining), spine result is marked UNUSABLE")
    void testUnusableWhenLessThanTwoLevels() {
        List<SpineAdjudicator.SpineMeasurement> measurements = List.of(
                new SpineAdjudicator.SpineMeasurement("L1", 0.788, -2.4, false),
                new SpineAdjudicator.SpineMeasurement("L2", 0.874, -2.1, false),
                new SpineAdjudicator.SpineMeasurement("L3", 0.931, -2.2, false),
                new SpineAdjudicator.SpineMeasurement("L4", 0.845, -2.8, false)
        );

        List<SpineAdjudicator.ExclusionInput> exclusions = List.of(
                new SpineAdjudicator.ExclusionInput("L1", true, "IMPLANT", "수술 기구 고정술", null),
                new SpineAdjudicator.ExclusionInput("L2", true, "IMPLANT", "수술 기구 고정술", null),
                new SpineAdjudicator.ExclusionInput("L3", true, "DEGENERATIVE", "심한 퇴행성 골극", null)
        );

        SpineAdjudicator.SpineEvaluationResult result = adjudicator.evaluate(measurements, exclusions);

        assertThat(result.usable()).isFalse();
        assertThat(result.evaluatedScope()).isEqualTo("UNUSABLE");
        assertThat(result.errors()).anyMatch(e -> e.contains("3부위 이상 배제 시 요추 골밀도 결과를 사용할 수 없습니다"));
    }
}
