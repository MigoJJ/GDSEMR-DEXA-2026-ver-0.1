package com.gdsemr.dexa.core.rules;

import com.gdsemr.dexa.core.model.DenosumabAdministrationRecord;
import com.gdsemr.dexa.core.model.DenosumabEvaluationResult;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class DenosumabRuleEngineTest {

    private final DenosumabRuleEngine engine = new DenosumabRuleEngine();

    @Test
    @DisplayName("Administering Denosumab earlier than 180 days flags cut risk alert")
    void testEarlyAdministrationRisk() {
        LocalDate lastAdmin = LocalDate.of(2026, 5, 20);
        DenosumabAdministrationRecord record = new DenosumabAdministrationRecord("P123", lastAdmin, -2.7);

        // Evaluated at day 123 (< 180)
        LocalDate evaluationDate = LocalDate.of(2026, 9, 20);
        DenosumabEvaluationResult result = engine.evaluate(record, null, evaluationDate);

        assertThat(result.isEligibleForAdministration()).isFalse();
        assertThat(result.isEarlyAdministrationRisk()).isTrue();
        assertThat(result.getDaysSinceLastAdministration()).isEqualTo(123L);
        assertThat(result.getNextEligibleAdministrationDate()).isEqualTo(lastAdmin.plusDays(180));
        assertThat(result.getAlerts()).anyMatch(a -> a.contains("데노수맙 투여 간격 6개월(180일) 미달") && a.contains("전액 삭감 위험"));
    }

    @Test
    @DisplayName("Administering Denosumab at or after 180 days is approved")
    void testEligibleAdministration() {
        LocalDate lastAdmin = LocalDate.of(2026, 5, 1);
        DenosumabAdministrationRecord record = new DenosumabAdministrationRecord("P123", lastAdmin, -2.7);

        // Exactly 184 days
        LocalDate evaluationDate = LocalDate.of(2026, 11, 1);
        DenosumabEvaluationResult result = engine.evaluate(record, null, evaluationDate);

        assertThat(result.isEligibleForAdministration()).isTrue();
        assertThat(result.isEarlyAdministrationRisk()).isFalse();
    }

    @Test
    @DisplayName("DXA follow-up prior to 365 days triggers early screening warning")
    void testEarlyDxaFollowUpRisk() {
        LocalDate priorDxa = LocalDate.of(2026, 3, 1);
        LocalDate evaluationDate = LocalDate.of(2026, 11, 1); // 245 days (< 365)

        DenosumabEvaluationResult result = engine.evaluate(null, priorDxa, evaluationDate);

        assertThat(result.isEligibleForFollowUpDxa()).isFalse();
        assertThat(result.isEarlyDxaRisk()).isTrue();
        assertThat(result.getAlerts()).anyMatch(a -> a.contains("골밀도 추적검사는 원칙적으로 1년(365일) 경과 시 인정"));
    }

    @Test
    @DisplayName("DXA follow-up requires both 365 days from prior DXA AND 180 days from last Denosumab injection")
    void testDxaFollowUpRequiresBothConditions() {
        LocalDate priorDxa = LocalDate.of(2025, 10, 1); // > 365 days ago
        LocalDate lastAdmin = LocalDate.of(2026, 8, 1);  // only ~90 days ago (< 180 days)
        DenosumabAdministrationRecord record = new DenosumabAdministrationRecord("P123", lastAdmin, -2.8);

        LocalDate evaluationDate = LocalDate.of(2026, 11, 1);
        DenosumabEvaluationResult result = engine.evaluate(record, priorDxa, evaluationDate);

        assertThat(result.isEligibleForFollowUpDxa()).isFalse();
        assertThat(result.isEarlyDxaRisk()).isTrue();
        assertThat(result.getAlerts()).anyMatch(a -> a.contains("데노수맙 투여 후 최소 6개월(180일)이 경과해야 추적 골밀도 검사의 급여 타당성이 인정"));
    }
}
