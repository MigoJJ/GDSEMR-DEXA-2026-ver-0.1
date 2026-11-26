package com.gdsemr.dexa.core.model;

/**
 * Standard reasons for excluding a lumbar vertebra according to HIRA (심평원) guidelines.
 */
public enum LumbarExclusionReason {
    NONE("정상 포함", false),
    T_SCORE_DISCREPANCY("인접 분절 간 T-score 편차 >= 1.0", true),
    DEGENERATIVE_CHANGE("퇴행성 골변화 (골극 형성, 골경화증 등)", true),
    COMPRESSION_FRACTURE("압박 골절 (Compression Fracture)", true),
    HARDWARE_ARTIFACT("척추 수술/인공 보형물 (Hardware / Cement 등)", true),
    MEASUREMENT_ERROR("측정 왜곡 / 척추 측만 등 기술적 오류", true),
    OTHER("기타 임상적 정당 사유", true);

    private final String description;
    private final boolean justifiesExclusion;

    LumbarExclusionReason(String description, boolean justifiesExclusion) {
        this.description = description;
        this.justifiesExclusion = justifiesExclusion;
    }

    public String getDescription() {
        return description;
    }

    public boolean isJustifiesExclusion() {
        return justifiesExclusion;
    }
}
