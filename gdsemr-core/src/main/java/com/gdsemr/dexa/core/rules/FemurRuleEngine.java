package com.gdsemr.dexa.core.rules;

import com.gdsemr.dexa.core.model.BoneScore;
import com.gdsemr.dexa.core.model.FemurData;
import com.gdsemr.dexa.core.model.FemurEvaluationResult;

/**
 * Evaluates Femur DEXA results according to HIRA guidelines:
 * - Standard diagnostic region: Lowest between Femur Neck and Femur Total.
 * - Ward's triangle and Trochanter alone are NOT recognized by HIRA for diagnosis/reimbursement.
 */
public class FemurRuleEngine {

    public FemurEvaluationResult evaluate(FemurData femurData) {
        FemurEvaluationResult result = new FemurEvaluationResult();
        if (femurData == null) {
            result.addWarning("대퇴골(Femur) 측정 데이터가 존재하지 않습니다.");
            return result;
        }

        BoneScore neck = femurData.getNeck();
        BoneScore total = femurData.getTotal();

        result.setNeckScore(neck);
        result.setTotalScore(total);

        Double neckT = (neck != null) ? neck.getTScore() : null;
        Double totalT = (total != null) ? total.getTScore() : null;

        if (neckT == null && totalT == null) {
            result.addWarning("대퇴골 Neck 및 Total의 유효한 T-score가 모두 누락되었습니다.");
            return result;
        }

        if (neckT != null && totalT != null) {
            if (neckT <= totalT) {
                result.setSelectedRegion("Neck");
                result.setSelectedScore(neck);
                result.setRationale(String.format("대퇴골 Neck(T %.1f)이 Total(T %.1f)보다 낮거나 같아 Neck 기준으로 판정합니다.", neckT, totalT));
            } else {
                result.setSelectedRegion("Total");
                result.setSelectedScore(total);
                result.setRationale(String.format("대퇴골 Total(T %.1f)이 Neck(T %.1f)보다 낮아 Total 기준으로 판정합니다.", totalT, neckT));
            }
        } else if (neckT != null) {
            result.setSelectedRegion("Neck");
            result.setSelectedScore(neck);
            result.setRationale(String.format("대퇴골 Total 측정치가 없어 Neck(T %.1f) 단독 기준으로 판정합니다.", neckT));
        } else {
            result.setSelectedRegion("Total");
            result.setSelectedScore(total);
            result.setRationale(String.format("대퇴골 Neck 측정치가 없어 Total(T %.1f) 단독 기준으로 판정합니다.", totalT));
        }

        // Warn if non-standard regions like Wards or Troch have lower scores
        if (femurData.getWards() != null && femurData.getWards().getTScore() != null) {
            Double wardsT = femurData.getWards().getTScore();
            if (result.getSelectedScore() != null && wardsT < result.getSelectedScore().getTScore()) {
                result.addWarning(String.format("[심평원 삭감 주의] Ward's triangle T-score(%.1f)는 Neck/Total보다 낮더라도 단독 진단 기준 부위로 인정되지 않습니다.", wardsT));
            }
        }
        if (femurData.getTroch() != null && femurData.getTroch().getTScore() != null) {
            Double trochT = femurData.getTroch().getTScore();
            if (result.getSelectedScore() != null && trochT < result.getSelectedScore().getTScore()) {
                result.addWarning(String.format("[심평원 삭감 주의] Trochanter T-score(%.1f)는 단독 진단 기준 부위로 인정되지 않습니다.", trochT));
            }
        }

        return result;
    }
}
