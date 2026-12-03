package com.gdsemr.dexa.core.rules;

import com.gdsemr.dexa.core.model.*;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

/**
 * HIRA (건강보험심사평가원 공고 제2025-132호) 요추(AP Spine L1-L4) 평가 및 삭감 방지 규칙 엔진.
 *
 * 핵심 규칙:
 * 1. 4부위(L1～L4) T-score의 평균값으로 평가하는 것을 원칙으로 함.
 * 2. 평가에 적합한 요추가 최소 2부위 이상이어야 하며, 3부위 이상 배제한 경우 요추 골밀도 측정결과를 사용할 수 없음.
 * 3. 명확한 배제 사유가 없는 요추는 반드시 평가 대상에 포함되어야 하며 임의로 배제할 수 없음.
 *    (배제 사유: 골절, 퇴행성 변화, 주변 요추와 T-score 차이 >= 1.0, 보형물 등 구조적 변화)
 * 4. 사유 충족 분절을 제외한 유효 분절의 T-score 평균값으로 최종 평가를 산출하며,
 *    장비 리포트의 연속 복합 행(Composite Row)이 존재하는 경우 참고치로 병행 첨부함.
 */
public class LumbarSpineRuleEngine {

    public LumbarEvaluationResult evaluate(LumbarSpineData spineData, List<LumbarClinicalFlag> clinicalFlags) {
        LumbarEvaluationResult result = new LumbarEvaluationResult();
        if (spineData == null) {
            result.setSpineUsable(false);
            result.addWarning("요추(AP Spine) 측정 데이터가 존재하지 않습니다.");
            return result;
        }

        // Map clinical flags
        Map<SpineVertebra, LumbarClinicalFlag> flagsMap = new EnumMap<>(SpineVertebra.class);
        if (clinicalFlags != null) {
            for (LumbarClinicalFlag flag : clinicalFlags) {
                if (flag.getVertebra() != null) {
                    flagsMap.put(flag.getVertebra(), flag);
                }
            }
        }

        // 1. Check presence of individual vertebrae
        List<SpineVertebra> measured = new ArrayList<>();
        for (SpineVertebra v : SpineVertebra.allLevels()) {
            if (spineData.hasVertebra(v)) {
                measured.add(v);
                BoneScore score = spineData.getVertebraScore(v);
                if (score != null && score.getConfidenceLevel() == ConfidenceLevel.REQUIRES_REVIEW) {
                    String notes = score.getParsingNotes() != null && !score.getParsingNotes().isEmpty()
                            ? String.join("; ", score.getParsingNotes()) : "검수 필요";
                    result.addWarning(String.format("[수동 검수 필요] %s 부위 수치에 신뢰도 검수 플래그가 있습니다: %s",
                            v.getLabel(), notes));
                }
            }
        }

        if (measured.isEmpty()) {
            result.setSpineUsable(false);
            result.addWarning("L1-L4 개별 요추 측정치가 없습니다.");
            return result;
        }

        // 2. Identify T-score discrepancy >= 1.0 between any two measured levels (LUMBAR-ADJ-01)
        Map<SpineVertebra, String> discrepancyNotes = new EnumMap<>(SpineVertebra.class);
        int discrepancyPairs = 0;
        for (int i = 0; i < measured.size(); i++) {
            for (int j = i + 1; j < measured.size(); j++) {
                SpineVertebra a = measured.get(i);
                SpineVertebra b = measured.get(j);
                Double tA = spineData.getVertebraScore(a).getTScore();
                Double tB = spineData.getVertebraScore(b).getTScore();
                if (tA != null && tB != null) {
                    double diff = Math.abs(tA - tB);
                    if (diff >= 1.0) {
                        String note = String.format("분절(%s T:%.1f vs %s T:%.1f) 간 편차 %.1f >= 1.0",
                                a.getLabel(), tA, b.getLabel(), tB, diff);
                        discrepancyPairs++;
                        discrepancyNotes.putIfAbsent(a, note);
                        discrepancyNotes.putIfAbsent(b, note);
                        result.addWarning(String.format("[심평원 심사주의] %s", note));
                    }
                }
            }
        }

        // 3. Determine excluded vertebrae. Exclusion requires a documented detail (LUMBAR-EXCL-02)
        // and, for discrepancy-based exclusion, explicit user confirmation (LUMBAR-EXCL-01).
        Set<SpineVertebra> excluded = new HashSet<>();
        for (SpineVertebra v : measured) {
            LumbarClinicalFlag flag = flagsMap.get(v);
            boolean hasDetail = flag != null && flag.getDetail() != null && !flag.getDetail().isBlank();
            if (flag != null && flag.getReason() != null && flag.getReason().isJustifiesExclusion()) {
                if (hasDetail) {
                    excluded.add(v);
                    result.getExclusionFlags().put(v, flag);
                } else {
                    result.addWarning(String.format("[배제 보류] %s: 배제 상세 사유가 없어 배제하지 않음 (LUMBAR-EXCL-02)", v.getLabel()));
                }
            } else if (discrepancyNotes.containsKey(v) && flag != null && flag.isUserSpecified()) {
                if (hasDetail) {
                    excluded.add(v);
                    result.getExclusionFlags().put(v, new LumbarClinicalFlag(v, LumbarExclusionReason.T_SCORE_DISCREPANCY, flag.getDetail(), true));
                } else {
                    result.addWarning(String.format("[배제 보류] %s: 배제 상세 사유가 없어 배제하지 않음 (LUMBAR-EXCL-02)", v.getLabel()));
                }
            }
        }

        Set<SpineVertebra> remaining = new HashSet<>(measured);
        remaining.removeAll(excluded);

        result.setIncludedVertebrae(remaining);
        result.setExcludedVertebrae(excluded);

        // 4. Check if spine is usable (Rule: minimum 2 valid vertebrae required; if 3 or more excluded, cannot use spine)
        if (remaining.size() < 2 || excluded.size() >= 3) {
            result.setSpineUsable(false);
            result.addWarning(String.format("[심평원 삭감 기준] 적합 분절이 %d개로 최소 기준(2부위) 미달(배제 분절 %d개). 요추 결과는 진단/급여 기준으로 인정되지 않으며 대퇴골 기준으로 판정해야 합니다.",
                    remaining.size(), excluded.size()));
            result.setAuditRationale(String.format("요추 분절 중 3개 이상 배제 또는 2개 미만 유효(%d개 잔여)로 요추 판독 불가 판정.", remaining.size()));
            return result;
        }

        result.setSpineUsable(true);

        // 5. Calculate HIRA Notice 2025-132 mean values across all remaining valid vertebrae
        List<SpineVertebra> sortedRemaining = remaining.stream()
                .sorted(Comparator.comparingInt(SpineVertebra::ordinal))
                .toList();

        double sumT = 0.0;
        double sumBmd = 0.0;
        double sumZ = 0.0;
        int tCount = 0;
        int bmdCount = 0;
        int zCount = 0;

        for (SpineVertebra v : sortedRemaining) {
            BoneScore score = spineData.getVertebraScore(v);
            if (score != null) {
                if (score.getTScore() != null) {
                    sumT += score.getTScore();
                    tCount++;
                }
                if (score.getBmd() != null) {
                    sumBmd += score.getBmd();
                    bmdCount++;
                }
                if (score.getZScore() != null) {
                    sumZ += score.getZScore();
                    zCount++;
                }
            }
        }

        Double meanT = tCount > 0 ? round1(sumT / tCount) : null;
        Double meanBmd = bmdCount > 0 ? round3(sumBmd / bmdCount) : null;
        Double meanZ = zCount > 0 ? round1(sumZ / zCount) : null;

        result.setMeanTScore(meanT);
        result.setMeanBmd(meanBmd);
        result.setMeanZScore(meanZ);

        // Check for continuous standard combination from device report
        SpineCombination recommendedCombo = findBestCombination(remaining, spineData);
        result.setSelectedCombination(recommendedCombo);

        String evaluatedScope;
        BoneScore compositeRowScore = null;
        if (recommendedCombo != null) {
            evaluatedScope = recommendedCombo.getLabel();
            compositeRowScore = spineData.getCombinationScore(recommendedCombo);
            if (compositeRowScore != null) {
                result.setReferenceCompositeScore(compositeRowScore);
            }
        } else {
            evaluatedScope = sortedRemaining.stream().map(SpineVertebra::getLabel).collect(Collectors.joining(", "));
        }
        result.setEvaluatedScope(evaluatedScope);

        // Primary evaluation score per HIRA Notice 2025-132
        // T-score is the official mean. BMD and Z-score use composite row if available, otherwise mean values.
        Double finalBmd = (compositeRowScore != null && compositeRowScore.getBmd() != null)
                ? compositeRowScore.getBmd() : meanBmd;
        Double finalZ = (compositeRowScore != null && compositeRowScore.getZScore() != null)
                ? compositeRowScore.getZScore() : meanZ;

        BoneScore selectedScore = BoneScore.of(evaluatedScope, finalBmd, meanT, finalZ);
        result.setSelectedScore(selectedScore);

        // 6. Formulate Audit Rationale according to HIRA Notice 2025-132
        StringBuilder rationale = new StringBuilder();
        if (excluded.isEmpty()) {
            if (discrepancyPairs > 0) {
                rationale.append(String.format("분절 간 T-score 편차 1.0 이상이 %d건 있어 의사 확인이 필요함. 배제는 확정되지 않았으며 전체 %s T-score 평균값(%.1f)을 적용함.",
                        discrepancyPairs, evaluatedScope, meanT != null ? meanT : 0.0));
            } else {
                rationale.append(String.format("분절 간 T-score 편차 1.0 이상이 없고 배제 사유도 없어 전체 %s T-score 평균값(%.1f)을 적용함.",
                        evaluatedScope, meanT != null ? meanT : 0.0));
            }
        } else {
            rationale.append("배제 분절: ");
            for (SpineVertebra ex : excluded) {
                LumbarClinicalFlag f = result.getExclusionFlags().get(ex);
                String reasonDesc = (f != null && f.getReason() != null) ? f.getReason().getDescription() : "임상적 사유";
                String detail = (f != null && f.getDetail() != null) ? " (" + f.getDetail() + ")" : "";
                rationale.append(ex.getLabel()).append("[").append(reasonDesc).append(detail).append("] ");
            }
            rationale.append(String.format("-> 심평원 공고 제2025-132호 기준 유효 분절(%s) T-score 평균값(%.1f) 적용.",
                    evaluatedScope, meanT != null ? meanT : 0.0));
        }

        if (compositeRowScore != null) {
            rationale.append(String.format(" (장비 복합 행 %s T-score: %.1f 참고 첨부)",
                    recommendedCombo.getLabel(),
                    compositeRowScore.getTScore() != null ? compositeRowScore.getTScore() : 0.0));
        } else if (recommendedCombo == null) {
            result.addWarning(String.format("[심평원 공고 제2025-132호] 비연속 유효 분절(%s)의 T-score 평균값으로 산정됨 (장비 복합 행 없음).", evaluatedScope));
        }
        result.setAuditRationale(rationale.toString());

        return result;
    }

    /**
     * Verifies if a user's manual selection of a lumbar combination is clinically justified or cherry-picking.
     */
    public boolean validateCustomSelection(SpineCombination customCombo, LumbarEvaluationResult evalResult) {
        if (customCombo == null || evalResult == null) return false;

        // If user wants full L1-L4 and spine is usable without mandatory flags
        if (customCombo == SpineCombination.L1_L4 && evalResult.isSpineUsable()) {
            return true;
        }

        // Check if any excluded vertebra in customCombo has documented justification
        Set<SpineVertebra> excludedBySelection = new HashSet<>(SpineVertebra.allLevels());
        excludedBySelection.removeAll(customCombo.getIncludedVertebrae());

        for (SpineVertebra v : excludedBySelection) {
            if (!evalResult.getExclusionFlags().containsKey(v)) {
                // Vertebra excluded without justification!
                evalResult.setCutRiskAlert(true);
                evalResult.addWarning(String.format("[심평원 삭감 경고] %s 분절이 배제 사유(편차 >= 1.0, 골절, 퇴행성 등) 없이 임의 배제되었습니다. T-score 낮은 분절만 임의 선택 시 전액 삭감될 수 있습니다.", v.getLabel()));
                return false;
            }
        }

        return true;
    }

    private SpineCombination findBestCombination(Set<SpineVertebra> remaining, LumbarSpineData spineData) {
        if (remaining.containsAll(Set.of(SpineVertebra.L1, SpineVertebra.L2, SpineVertebra.L3, SpineVertebra.L4))) {
            return SpineCombination.L1_L4;
        }
        if (remaining.equals(Set.of(SpineVertebra.L1, SpineVertebra.L2, SpineVertebra.L3))) {
            return SpineCombination.L1_L3;
        }
        if (remaining.equals(Set.of(SpineVertebra.L2, SpineVertebra.L3, SpineVertebra.L4))) {
            return SpineCombination.L2_L4;
        }
        if (remaining.equals(Set.of(SpineVertebra.L1, SpineVertebra.L2))) {
            return SpineCombination.L1_L2;
        }
        if (remaining.equals(Set.of(SpineVertebra.L2, SpineVertebra.L3))) {
            return SpineCombination.L2_L3;
        }
        if (remaining.equals(Set.of(SpineVertebra.L3, SpineVertebra.L4))) {
            return SpineCombination.L3_L4;
        }

        return null;
    }

    private static Double round1(double value) {
        return BigDecimal.valueOf(value).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    private static Double round3(double value) {
        return BigDecimal.valueOf(value).setScale(3, RoundingMode.HALF_UP).doubleValue();
    }

    private BoneScore calculateCompositeScore(Set<SpineVertebra> vertebrae, LumbarSpineData spineData) {
        double totalBmd = 0.0;
        double totalT = 0.0;
        double totalZ = 0.0;
        int count = 0;

        for (SpineVertebra v : vertebrae) {
            BoneScore score = spineData.getVertebraScore(v);
            if (score != null && score.getTScore() != null) {
                totalT += score.getTScore();
                if (score.getBmd() != null) totalBmd += score.getBmd();
                if (score.getZScore() != null) totalZ += score.getZScore();
                count++;
            }
        }

        if (count == 0) return null;
        double avgBmd = round3(totalBmd / count);
        double avgT = round1(totalT / count);
        double avgZ = round1(totalZ / count);

        return BoneScore.of("Calculated Composite", avgBmd, avgT, avgZ);
    }
}
