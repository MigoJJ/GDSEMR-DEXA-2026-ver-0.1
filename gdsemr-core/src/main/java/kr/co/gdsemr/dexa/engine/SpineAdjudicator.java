package kr.co.gdsemr.dexa.engine;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

public class SpineAdjudicator {

    private static final List<String> SPINE_ORDER = List.of("L1", "L2", "L3", "L4");
    private static final Set<String> VALID_EXCLUSION_REASONS = Set.of(
            "DEGENERATIVE", "FRACTURE", "IMPLANT", "T_SCORE_DIFF_GE_1", "OTHER"
    );
    private static final double MIN_NEIGHBOR_DIFF_FOR_EXCLUSION = 1.0;
    private static final int MIN_INCLUDED_LEVELS = 2;

    public record SpineMeasurement(
            String regionCode,      // L1, L2, L3, L4
            Double bmdGCm2,
            Double tScore,
            boolean needsManualFix
    ) {}

    public record ExclusionInput(
            String regionCode,      // L1, L2, L3, L4
            boolean excluded,
            String reasonCode,      // DEGENERATIVE, FRACTURE, IMPLANT, T_SCORE_DIFF_GE_1, OTHER
            String reasonDetail,    // 방사선 소견/영상 첨부 여부 등
            Double neighborDiffMax
    ) {}

    public record SpineEvaluationResult(
            boolean usable,
            String evaluatedScope,          // 예: "L1-L4", "L1-L3", "UNUSABLE"
            List<String> includedLevels,
            List<String> excludedLevels,
            Double meanTScore,
            Double meanBmd,
            List<String> errors,            // 심사 부적합/불가 사유
            List<String> warnings           // 확인 필요 사항
    ) {}

    public SpineEvaluationResult evaluate(
            List<SpineMeasurement> measurements,
            List<ExclusionInput> exclusions
    ) {
        Objects.requireNonNull(measurements, "measurements must not be null");
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        Map<String, SpineMeasurement> byCode = new LinkedHashMap<>();
        for (SpineMeasurement m : measurements) {
            if (SPINE_ORDER.contains(m.regionCode())) {
                byCode.put(m.regionCode(), m);
                if (m.needsManualFix()) {
                    warnings.add(m.regionCode() + " 부위 수치에 OCR/수동 검수 플래그가 있습니다.");
                }
            }
        }

        Map<String, ExclusionInput> exclusionMap = new LinkedHashMap<>();
        if (exclusions != null) {
            for (ExclusionInput ex : exclusions) {
                if (SPINE_ORDER.contains(ex.regionCode())) {
                    exclusionMap.put(ex.regionCode(), ex);
                }
            }
        }

        List<String> included = new ArrayList<>();
        List<String> excluded = new ArrayList<>();

        for (String code : SPINE_ORDER) {
            SpineMeasurement m = byCode.get(code);
            if (m == null || m.tScore() == null) {
                continue; // 미측정 분절은 평가 대상에서 제외
            }

            ExclusionInput ex = exclusionMap.get(code);
            if (ex != null && ex.excluded()) {
                validateExclusionReason(code, ex, m, byCode, errors, warnings);
                excluded.add(code);
            } else {
                // 배제 플래그가 없더라도 주변 분절과 T-score 차이가 >= 1.0이면 경고 표시
                double maxDiff = computeMaxDiffWithOthers(code, m.tScore(), byCode);
                if (maxDiff >= MIN_NEIGHBOR_DIFF_FOR_EXCLUSION) {
                    warnings.add(String.format(
                            "%s(T=%.1f)와 타 요추 분절 간 T-score 차이가 %.1f(>=1.0)입니다. 구조적 변화/퇴행성 여부를 확인하세요.",
                            code, m.tScore(), maxDiff
                    ));
                }
                included.add(code);
            }
        }

        if (included.size() < MIN_INCLUDED_LEVELS) {
            errors.add(String.format(
                    "적합 요추 부위가 %d곳뿐입니다. 최소 %d부위 이상이어야 하며, 3부위 이상 배제 시 요추 골밀도 결과를 사용할 수 없습니다.",
                    included.size(), MIN_INCLUDED_LEVELS
            ));
            return new SpineEvaluationResult(
                    false, "UNUSABLE", included, excluded, null, null, errors, warnings
            );
        }

        double sumT = 0.0;
        double sumBmd = 0.0;
        int bmdCount = 0;

        for (String code : included) {
            SpineMeasurement m = byCode.get(code);
            sumT += m.tScore();
            if (m.bmdGCm2() != null) {
                sumBmd += m.bmdGCm2();
                bmdCount++;
            }
        }

        double meanT = round1(sumT / included.size());
        Double meanBmd = bmdCount > 0 ? round3(sumBmd / bmdCount) : null;
        String scope = String.join("-", included);

        // 임의로 낮은 2부위만 골라낸 조합인지 의심할 수 있도록 주의 문구 제공
        if (!excluded.isEmpty() && errors.isEmpty()) {
            warnings.add("요추 배제 분절(" + String.join(", ", excluded) + ")이 반영되었습니다. 방사선 소견 및 근거 기록을 확인하세요.");
        }

        return new SpineEvaluationResult(
                errors.isEmpty(), scope, included, excluded, meanT, meanBmd, errors, warnings
        );
    }

    private void validateExclusionReason(
            String code,
            ExclusionInput ex,
            SpineMeasurement target,
            Map<String, SpineMeasurement> allMeasurements,
            List<String> errors,
            List<String> warnings
    ) {
        if (ex.reasonCode() == null || !VALID_EXCLUSION_REASONS.contains(ex.reasonCode())) {
            errors.add(code + " 배제 사유 코드가 유효하지 않습니다. 임의 배제는 인정되지 않습니다.");
            return;
        }
        if (ex.reasonDetail() == null || ex.reasonDetail().isBlank()) {
            errors.add(code + " 배제 시 상세 사유(퇴행성 변화, 골절, 보형물, 영상 근거 등)를 반드시 기재해야 합니다.");
        }
        if ("T_SCORE_DIFF_GE_1".equals(ex.reasonCode()) && target.tScore() != null) {
            double actualDiff = ex.neighborDiffMax() != null
                    ? ex.neighborDiffMax()
                    : computeMaxDiffWithOthers(code, target.tScore(), allMeasurements);
            if (actualDiff < MIN_NEIGHBOR_DIFF_FOR_EXCLUSION) {
                warnings.add(String.format(
                        "%s T-score 차이(%.1f)가 1.0 미만입니다. 배제 사유 근거를 재확인하세요.",
                        code, actualDiff
                ));
            }
        }
    }

    private double computeMaxDiffWithOthers(
            String targetCode,
            double targetT,
            Map<String, SpineMeasurement> allMeasurements
    ) {
        double maxDiff = 0.0;
        for (Map.Entry<String, SpineMeasurement> entry : allMeasurements.entrySet()) {
            if (entry.getKey().equals(targetCode) || entry.getValue().tScore() == null) {
                continue;
            }
            maxDiff = Math.max(maxDiff, Math.abs(targetT - entry.getValue().tScore()));
        }
        return round1(maxDiff);
    }

    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }

    private double round3(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }
}
