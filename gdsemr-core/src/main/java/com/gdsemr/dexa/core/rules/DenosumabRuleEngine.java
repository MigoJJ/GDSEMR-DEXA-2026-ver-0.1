package com.gdsemr.dexa.core.rules;

import com.gdsemr.dexa.core.model.DenosumabAdministrationRecord;
import com.gdsemr.dexa.core.model.DenosumabEvaluationResult;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Validates Denosumab (Prolia) administration intervals and DXA follow-up timing
 * in compliance with HIRA reimbursement guidelines.
 */
public class DenosumabRuleEngine {

    public static final int DENOSUMAB_INTERVAL_DAYS = 180; // 6 months
    public static final int DXA_FOLLOWUP_INTERVAL_DAYS = 365; // 1 year
    public static final int EARLY_WINDOW_DAYS = 28; // unavoidable early timing window (4 weeks)

    /**
     * Evaluates injection timing and next DXA schedule.
     *
     * @param lastRecord Historical last Denosumab administration record (nullable)
     * @param lastDxaDate Date of the last DXA exam (nullable)
     * @param currentDate Target evaluation date (e.g. today or clinic visit date)
     */
    public DenosumabEvaluationResult evaluate(DenosumabAdministrationRecord lastRecord, LocalDate lastDxaDate, LocalDate currentDate) {
        return evaluate(lastRecord, lastDxaDate, currentDate, false);
    }

    /**
     * @param earlyReasonNoted whether an unavoidable early-timing reason is documented (DMAB-EARLY-01, SCAN-EARLY-01).
     *                         Early timing is accepted only within EARLY_WINDOW_DAYS and only with a documented reason.
     */
    public DenosumabEvaluationResult evaluate(DenosumabAdministrationRecord lastRecord, LocalDate lastDxaDate, LocalDate currentDate, boolean earlyReasonNoted) {
        DenosumabEvaluationResult result = new DenosumabEvaluationResult();
        if (currentDate == null) {
            currentDate = LocalDate.now();
        }

        // 1. Evaluate Denosumab injection timing
        if (lastRecord != null && lastRecord.getAdministrationDate() != null) {
            LocalDate lastAdmin = lastRecord.getAdministrationDate();
            result.setLastAdministrationDate(lastAdmin);

            LocalDate nextEligibleAdmin = lastAdmin.plusDays(DENOSUMAB_INTERVAL_DAYS);
            result.setNextEligibleAdministrationDate(nextEligibleAdmin);

            long daysSinceAdmin = ChronoUnit.DAYS.between(lastAdmin, currentDate);
            result.setDaysSinceLastAdministration(daysSinceAdmin);

            if (daysSinceAdmin < DENOSUMAB_INTERVAL_DAYS) {
                long remaining = DENOSUMAB_INTERVAL_DAYS - daysSinceAdmin;
                boolean withinWindow = remaining <= EARLY_WINDOW_DAYS;
                result.setEarlyAdministrationRisk(true);
                if (withinWindow && earlyReasonNoted) {
                    result.setEligibleForAdministration(true);
                    result.addAlert(String.format("[사유 기재] 데노수맙 조기 투여(%d일 부족, 28일 이내). 불가피한 사유 기재를 확인하세요.", remaining));
                } else {
                    result.setEligibleForAdministration(false);
                    result.addAlert(withinWindow
                            ? String.format("[심평원 삭감 주의] 데노수맙 투여 간격 미달(%d일 부족). 28일 이내 조기 투여는 불가피한 사유 기재가 필요합니다.", remaining)
                            : String.format("[심평원 삭감 경고] 데노수맙 투여 간격 6개월(180일) 미달(현재 %d일 경과, %d일 부족). 조기 투여 시 약제비 전액 삭감 위험이 있습니다.",
                                    daysSinceAdmin, remaining));
                }
            } else {
                result.setEligibleForAdministration(true);
                result.setEarlyAdministrationRisk(false);
            }
        } else {
            // First time administration or no prior record
            result.setEligibleForAdministration(true);
            result.setEarlyAdministrationRisk(false);
        }

        // 2. Evaluate DXA follow-up timing
        if (lastDxaDate != null) {
            result.setLastDxaDate(lastDxaDate);
            long daysSinceDxa = ChronoUnit.DAYS.between(lastDxaDate, currentDate);
            result.setDaysSinceLastDxa(daysSinceDxa);

            // Follow-up rule: at least 365 days from prior DXA AND at least 180 days from last injection
            LocalDate eligibleFromDxa = lastDxaDate.plusDays(DXA_FOLLOWUP_INTERVAL_DAYS);
            LocalDate eligibleFromAdmin = (lastRecord != null && lastRecord.getAdministrationDate() != null)
                    ? lastRecord.getAdministrationDate().plusDays(DENOSUMAB_INTERVAL_DAYS)
                    : eligibleFromDxa;

            LocalDate finalEligibleDxa = eligibleFromDxa.isAfter(eligibleFromAdmin) ? eligibleFromDxa : eligibleFromAdmin;
            result.setNextEligibleDxaFollowUpDate(finalEligibleDxa);

            boolean meetsDxaInterval = daysSinceDxa >= DXA_FOLLOWUP_INTERVAL_DAYS;
            boolean meetsAdminInterval = (lastRecord == null || lastRecord.getAdministrationDate() == null) ||
                    (result.getDaysSinceLastAdministration() != null && result.getDaysSinceLastAdministration() >= DENOSUMAB_INTERVAL_DAYS);

            if (!meetsDxaInterval) {
                long remaining = DXA_FOLLOWUP_INTERVAL_DAYS - daysSinceDxa;
                boolean withinWindow = remaining <= EARLY_WINDOW_DAYS;
                result.setEarlyDxaRisk(true);
                if (withinWindow && earlyReasonNoted && meetsAdminInterval) {
                    result.setEligibleForFollowUpDxa(true);
                    result.addAlert(String.format("[사유 기재] 골밀도 조기 검사(%d일 부족, 28일 이내). 불가피한 사유 기재를 확인하세요.", remaining));
                } else {
                    result.setEligibleForFollowUpDxa(false);
                    result.addAlert(withinWindow
                            ? String.format("[심평원 삭감 주의] 골밀도 추적검사 간격 미달(%d일 부족). 28일 이내 조기 검사는 불가피한 사유 기재가 필요합니다.", remaining)
                            : String.format("[심평원 삭감 경고] 골밀도 추적검사는 원칙적으로 1년(365일) 경과 시 인정됩니다(현재 %d일 경과, %d일 부족).",
                                    daysSinceDxa, remaining));
                }
            } else if (!meetsAdminInterval) {
                result.setEligibleForFollowUpDxa(false);
                result.setEarlyDxaRisk(true);
                result.addAlert("[심평원 삭감 경고] 데노수맙 투여 후 최소 6개월(180일)이 경과해야 추적 골밀도 검사의 급여 타당성이 인정됩니다.");
            } else {
                result.setEligibleForFollowUpDxa(true);
                result.setEarlyDxaRisk(false);
            }
        }

        // Summary message
        StringBuilder summary = new StringBuilder();
        if (result.getLastAdministrationDate() != null) {
            summary.append(String.format("마지막 투여일: %s (%d일 경과) / 차기 적정 투여일: %s",
                    result.getLastAdministrationDate(), result.getDaysSinceLastAdministration(), result.getNextEligibleAdministrationDate()));
        }
        if (result.getNextEligibleDxaFollowUpDate() != null) {
            if (summary.length() > 0) summary.append(" | ");
            summary.append(String.format("차기 DXA 급여 추적검사 가능일: %s", result.getNextEligibleDxaFollowUpDate()));
        }
        result.setTimelineSummary(summary.toString());

        return result;
    }
}
