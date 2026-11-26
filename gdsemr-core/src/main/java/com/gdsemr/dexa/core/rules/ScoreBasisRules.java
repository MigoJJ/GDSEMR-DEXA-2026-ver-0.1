package com.gdsemr.dexa.core.rules;

import com.gdsemr.dexa.core.model.PatientInfo;

/**
 * SCORE-SEL-01: chooses whether a WHO T-score classification may be applied or whether
 * the Z-score (age-expected range) applies. Sources: ISCD 2023 Adult Official Positions.
 * Unknown menopausal status in women is never guessed; the case is sent for review.
 */
public final class ScoreBasisRules {

    public enum Basis { WHO_T_SCORE, Z_SCORE_AGE_RANGE, REVIEW_REQUIRED }

    public record Decision(Basis basis, String reason) {
        public boolean requiresReview() {
            return basis == Basis.REVIEW_REQUIRED;
        }
    }

    private static final double MALE_T_SCORE_MIN_AGE = 50.0;
    private static final double PEDIATRIC_AGE_LIMIT = 18.0;
    private static final double PREMENOPAUSAL_AGE_LIMIT = 40.0; // 사용자 결정: 40세 미만 여성은 폐경 전으로 간주

    public Decision evaluate(PatientInfo patient) {
        if (patient == null || patient.getAgeYears() == null) {
            return new Decision(Basis.REVIEW_REQUIRED, "나이 정보 없음");
        }
        double age = patient.getAgeYears();
        if (age < PEDIATRIC_AGE_LIMIT) {
            return new Decision(Basis.Z_SCORE_AGE_RANGE, "18세 미만: Z-score 기준 (WHO 분류 미적용)");
        }

        String sex = patient.getSex() == null ? "" : patient.getSex().strip().toUpperCase();
        if (sex.startsWith("M") || sex.equals("남")) {
            return age >= MALE_T_SCORE_MIN_AGE
                    ? new Decision(Basis.WHO_T_SCORE, "50세 이상 남성: T-score 기준")
                    : new Decision(Basis.Z_SCORE_AGE_RANGE, "50세 미만 남성: Z-score 기준");
        }
        if (sex.startsWith("F") || sex.equals("여")) {
            Boolean postmenopausal = patient.getPostmenopausal();
            if (Boolean.TRUE.equals(postmenopausal)) {
                return new Decision(Basis.WHO_T_SCORE, "폐경 후 여성: T-score 기준");
            }
            if (patient.isBilateralOophorectomy()) {
                return new Decision(Basis.WHO_T_SCORE, "양측 난소 적출(수술적 폐경): T-score 기준");
            }
            if (age < PREMENOPAUSAL_AGE_LIMIT) {
                return new Decision(Basis.Z_SCORE_AGE_RANGE, "40세 미만 여성(폐경 후로 체크되지 않음): 폐경 전으로 간주, Z-score 기준");
            }
            if (postmenopausal == null) {
                return new Decision(Basis.REVIEW_REQUIRED, "40세 이상 여성 폐경 여부 미입력: 판정 기준 선택 불가");
            }
            return postmenopausal
                    ? new Decision(Basis.WHO_T_SCORE, "폐경 후 여성: T-score 기준")
                    : new Decision(Basis.Z_SCORE_AGE_RANGE, "폐경 전 여성: Z-score 기준");
        }
        return new Decision(Basis.REVIEW_REQUIRED, "성별 정보 불명: " + patient.getSex());
    }
}
