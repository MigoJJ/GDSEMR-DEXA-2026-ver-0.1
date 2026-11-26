package kr.co.gdsemr.dexa.engine;

import kr.co.gdsemr.dexa.engine.SpineAdjudicator.SpineEvaluationResult;
import com.gdsemr.dexa.core.rules.TherapyScheduleRules.ScheduleCheckResult;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class AdjudicationEngine {

    public enum WhoClassification {
        NORMAL("정상"),
        OSTEOPENIA("골감소증"),
        OSTEOPOROSIS("골다공증"),
        INDETERMINATE("판정 보류");

        private final String koreanLabel;

        WhoClassification(String koreanLabel) {
            this.koreanLabel = koreanLabel;
        }

        public String koreanLabel() {
            return koreanLabel;
        }
    }

    public enum ClaimRiskLevel {
        LOW,
        MEDIUM,
        HIGH
    }

    public record FemurMeasurement(
            String regionCode,      // TOTAL, NECK, WARDS, TROCH, SHAFT 등
            Double bmdGCm2,
            Double tScore,
            boolean needsManualFix
    ) {}

    public record FemurEvaluationResult(
            boolean validReferenceAvailable,
            String selectedRegion,    // "TOTAL", "NECK", "TOTAL/NECK", "NONE"
            Double selectedTScore,
            Double selectedBmd,
            List<String> errors,
            List<String> warnings
    ) {}

    public record AdjudicationOutput(
            String evaluatedSpineScope,
            Double spineTScore,
            String femurRefRegion,
            Double femurTScore,
            Double lowestDiagnosticTScore,
            WhoClassification whoClassification,
            ClaimRiskLevel claimRiskLevel,
            List<String> errors,
            List<String> warnings,
            List<String> reimbursementChecklist
    ) {}

    public FemurEvaluationResult evaluateFemur(List<FemurMeasurement> measurements) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        FemurMeasurement total = null;
        FemurMeasurement neck = null;
        boolean hasStandaloneWardOrTroch = false;

        if (measurements != null) {
            for (FemurMeasurement m : measurements) {
                if (m == null || m.regionCode() == null) {
                    continue;
                }
                if (m.needsManualFix()) {
                    warnings.add(m.regionCode() + " 부위 수치에 OCR/수동 검수 플래그가 있습니다.");
                }
                switch (m.regionCode().toUpperCase()) {
                    case "TOTAL", "LEFT_FEMUR_TOTAL", "RIGHT_FEMUR_TOTAL" -> {
                        if (m.tScore() != null) {
                            total = m;
                        }
                    }
                    case "NECK", "FEMUR_NECK", "LEFT_FEMUR_NECK", "RIGHT_FEMUR_NECK" -> {
                        if (m.tScore() != null) {
                            neck = m;
                        }
                    }
                    case "WARDS", "WARD'S", "TROCH", "TROCHANTER" -> {
                        if (m.tScore() != null) {
                            hasStandaloneWardOrTroch = true;
                        }
                    }
                    default -> {
                        // SHAFT 등 보조 부위는 기준 T-score 산출에서 제외
                    }
                }
            }
        }

        if (total == null && neck == null) {
            if (hasStandaloneWardOrTroch) {
                errors.add("Ward's triangle 또는 전자부(Trochanter) 단독 측정값은 대퇴 골밀도 평가 기준으로 인정되지 않습니다.");
            } else {
                warnings.add("대퇴 Total 또는 Neck T-score 측정값이 없습니다.");
            }
            return new FemurEvaluationResult(false, "NONE", null, null, errors, warnings);
        }

        String selectedRegion;
        Double selectedT;
        Double selectedBmd;

        if (total != null && neck != null) {
            if (Double.compare(total.tScore(), neck.tScore()) <= 0) {
                selectedRegion = "TOTAL";
                selectedT = total.tScore();
                selectedBmd = total.bmdGCm2();
            } else {
                selectedRegion = "NECK";
                selectedT = neck.tScore();
                selectedBmd = neck.bmdGCm2();
            }
        } else if (total != null) {
            selectedRegion = "TOTAL";
            selectedT = total.tScore();
            selectedBmd = total.bmdGCm2();
        } else {
            selectedRegion = "NECK";
            selectedT = neck.tScore();
            selectedBmd = neck.bmdGCm2();
        }

        return new FemurEvaluationResult(true, selectedRegion, selectedT, selectedBmd, errors, warnings);
    }

    public AdjudicationOutput adjudicate(
            SpineEvaluationResult spineResult,
            List<FemurMeasurement> femurMeasurements,
            ScheduleCheckResult scheduleResult
    ) {
        Objects.requireNonNull(spineResult, "spineResult must not be null");

        FemurEvaluationResult femurResult = evaluateFemur(femurMeasurements);

        List<String> allErrors = new ArrayList<>(spineResult.errors());
        allErrors.addAll(femurResult.errors());

        List<String> allWarnings = new ArrayList<>(spineResult.warnings());
        allWarnings.addAll(femurResult.warnings());

        boolean hasScheduleAlerts = false;
        boolean hasScheduleNotes = false;
        if (scheduleResult != null) {
            if (scheduleResult.claimRiskAlerts() != null && !scheduleResult.claimRiskAlerts().isEmpty()) {
                hasScheduleAlerts = true;
                allWarnings.addAll(scheduleResult.claimRiskAlerts());
            }
            if (scheduleResult.scheduleNotes() != null && !scheduleResult.scheduleNotes().isEmpty()) {
                hasScheduleNotes = true;
                allWarnings.addAll(scheduleResult.scheduleNotes());
            }
        }

        Double spineT = spineResult.usable() ? spineResult.meanTScore() : null;
        Double femurT = femurResult.validReferenceAvailable() ? femurResult.selectedTScore() : null;

        Double lowestT = null;
        if (spineT != null && femurT != null) {
            lowestT = Math.min(spineT, femurT);
        } else if (spineT != null) {
            lowestT = spineT;
        } else if (femurT != null) {
            lowestT = femurT;
        }

        WhoClassification classification = classifyWho(lowestT);
        List<String> checklist = buildChecklist(spineResult, femurResult, scheduleResult, classification);
        ClaimRiskLevel riskLevel = determineRiskLevel(
                spineResult, femurResult, classification, hasScheduleAlerts, hasScheduleNotes
        );

        return new AdjudicationOutput(
                spineResult.evaluatedScope(),
                spineT,
                femurResult.selectedRegion(),
                femurT,
                lowestT,
                classification,
                riskLevel,
                allErrors,
                allWarnings,
                checklist
        );
    }

    private WhoClassification classifyWho(Double tScore) {
        if (tScore == null) {
            return WhoClassification.INDETERMINATE;
        }
        if (tScore <= -2.5) {
            return WhoClassification.OSTEOPOROSIS;
        }
        if (tScore > -1.0) {
            return WhoClassification.NORMAL;
        }
        return WhoClassification.OSTEOPENIA;
    }

    private ClaimRiskLevel determineRiskLevel(
            SpineEvaluationResult spineResult,
            FemurEvaluationResult femurResult,
            WhoClassification classification,
            boolean hasScheduleAlerts,
            boolean hasScheduleNotes
    ) {
        if (!allWarningsContainManualFixOnly(spineResult, femurResult) && !spineResult.usable() && !spineResult.errors().isEmpty()) {
            return ClaimRiskLevel.HIGH;
        }
        if (!femurResult.errors().isEmpty() || hasScheduleAlerts) {
            return ClaimRiskLevel.HIGH;
        }
        boolean hasManualFixWarning = spineResult.warnings().stream().anyMatch(w -> w.contains("수동 검수"))
                || femurResult.warnings().stream().anyMatch(w -> w.contains("수동 검수"));
        if (hasManualFixWarning) {
            return ClaimRiskLevel.HIGH;
        }

        if (!spineResult.usable()
                || !spineResult.excludedLevels().isEmpty()
                || !spineResult.warnings().isEmpty()
                || !femurResult.warnings().isEmpty()
                || hasScheduleNotes
                || classification == WhoClassification.OSTEOPENIA) {
            return ClaimRiskLevel.MEDIUM;
        }

        return ClaimRiskLevel.LOW;
    }

    private boolean allWarningsContainManualFixOnly(SpineEvaluationResult spine, FemurEvaluationResult femur) {
        return spine.errors().isEmpty() && femur.errors().isEmpty();
    }

    private List<String> buildChecklist(
            SpineEvaluationResult spineResult,
            FemurEvaluationResult femurResult,
            ScheduleCheckResult scheduleResult,
            WhoClassification classification
    ) {
        List<String> list = new ArrayList<>();
        if (!spineResult.excludedLevels().isEmpty()) {
            list.add("요추 제외 부위(" + String.join(", ", spineResult.excludedLevels()) + ")에 대한 방사선 소견 및 배제 사유 기록 확인");
        }
        if (femurResult.validReferenceAvailable()) {
            list.add("대퇴 기준 부위(" + femurResult.selectedRegion() + ") 및 요추 범위(" + spineResult.evaluatedScope() + ") 중 최저 T-score 반영 여부 확인");
        }
        if (classification == WhoClassification.OSTEOPENIA) {
            list.add("골감소증 판정: 골다공증 위험인자 또는 골절 병력 및 약제 급여 기준 충족 여부 확인");
        } else if (classification == WhoClassification.OSTEOPOROSIS) {
            list.add("골다공증 판정: 약제 급여 기준 및 투여·추적검사 간격(투여 180일, 추적검사 365일 / 투여 후 6개월) 확인");
        }
        if (scheduleResult != null && scheduleResult.earliestRecommendedNextScanDate() != null) {
            list.add("권장 다음 골밀도 검사 기준일: " + scheduleResult.earliestRecommendedNextScanDate());
        }
        return list;
    }
}
