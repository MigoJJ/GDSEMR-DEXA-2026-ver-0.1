package com.gdsemr.dexa.core.rules;

import com.gdsemr.dexa.core.model.*;

import java.util.*;

/**
 * HIRA (건강보험심사평가원 다334가) 요추(AP Spine L1-L4) 평가 및 삭감 방지 규칙 엔진.
 *
 * 핵심 규칙:
 * 1. 최소 2부위 이상의 적합 부위가 평가에 포함되어야 함 (3부위 이상 배제 시 요추 결과 판정 불가).
 * 2. 임의로 T-score가 낮은 2개 분절만을 선택하는 체리피킹은 삭감 대상.
 * 3. 배제 사유:
 *    - 인접 분절 간 T-score 편차 >= 1.0
 *    - 퇴행성 골변화, 압박 골절, 수술/보형물 삽입 등 명확한 임상적 근거
 * 4. 사유가 충족되는 분절을 제외한 유효 조합(L1-L4, L1-L3, L2-L4, L3-L4, L1-L2 등)을 산출.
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

        // 5. Select recommended combination based on remaining vertebrae
        SpineCombination recommendedCombo = findBestCombination(remaining, spineData);
        if (recommendedCombo == null) {
            result.setSpineUsable(false);
            result.addWarning(String.format("[심평원 삭감 기준] 잔여 분절 %s 으로 구성되는 연속 복합 행이 없음. 요추 결과 사용 불가, 검토 필요.",
                    remaining));
            result.addWarning("[REQUIRES_REVIEW] 잔여 분절이 연속되지 않아 리포트의 복합 행을 사용할 수 없음. 의사 확인 필요.");
            result.setAuditRationale("잔여 분절이 연속되지 않아 복합 행을 구성할 수 없어 요추 판독 불가 판정.");
            return result;
        }

        result.setSpineUsable(true);
        result.setSelectedCombination(recommendedCombo);

        if (recommendedCombo != null) {
            // Composite row is taken from the device report only (equipment-computed BMD and T/Z).
            BoneScore comboScore = spineData.getCombinationScore(recommendedCombo);
            if (comboScore == null) {
                result.setSpineUsable(false);
                result.addWarning(String.format("[REQUIRES_REVIEW] %s 복합 행이 리포트에 없음. 분절 평균으로 대체하지 않으며 의사 확인 필요.",
                        recommendedCombo.getLabel()));
                result.setAuditRationale("리포트 복합 행이 없어 요추 판정 보류.");
                return result;
            }
            result.setSelectedScore(comboScore);
        }

        // 6. Formulate Audit Rationale
        if (excluded.isEmpty() && discrepancyPairs > 0) {
            result.setAuditRationale(String.format("분절 간 T-score 편차 1.0 이상이 %d건 있어 의사 확인이 필요함. 배제는 확정되지 않았으며 현재 선택 조합을 그대로 표시함.", discrepancyPairs));
        } else if (excluded.isEmpty()) {
            result.setAuditRationale("분절 간 T-score 편차 1.0 이상이 없고 배제 사유도 없어 선택 조합을 그대로 적용함.");
        } else {
            StringBuilder sb = new StringBuilder();
            sb.append("배제 분절: ");
            for (SpineVertebra ex : excluded) {
                LumbarClinicalFlag f = result.getExclusionFlags().get(ex);
                String reasonDesc = (f != null && f.getReason() != null) ? f.getReason().getDescription() : "임상적 사유";
                String detail = (f != null && f.getDetail() != null) ? " (" + f.getDetail() + ")" : "";
                sb.append(ex.getLabel()).append("[").append(reasonDesc).append(detail).append("] ");
            }
            sb.append("-> 유효 분절 조합(").append(recommendedCombo != null ? recommendedCombo.getLabel() : "선택").append(") 적용.");
            result.setAuditRationale(sb.toString());
        }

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

        // If remaining is 3 non-contiguous e.g. L1, L2, L4 (L3 excluded)
        if (remaining.contains(SpineVertebra.L1) && remaining.contains(SpineVertebra.L2)) {
            return SpineCombination.L1_L2;
        }
        if (remaining.contains(SpineVertebra.L3) && remaining.contains(SpineVertebra.L4)) {
            return SpineCombination.L3_L4;
        }

        return null;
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
        double avgBmd = Math.round((totalBmd / count) * 1000.0) / 1000.0;
        double avgT = Math.round((totalT / count) * 10.0) / 10.0;
        double avgZ = Math.round((totalZ / count) * 10.0) / 10.0;

        return BoneScore.of("Calculated Composite", avgBmd, avgT, avgZ);
    }
}
