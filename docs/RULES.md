# 판정 규칙 대장 (RULES)

모든 규칙은 근거 문서, 코드 위치, 테스트를 함께 가집니다. 의사 검토 전까지 "서명" 칸은 비워 둡니다.
테스트 이름에 규칙 ID를 넣어 추적합니다.

## 규칙 목록

| ID | 내용 | 근거 | 구현 | 테스트 | 의사 서명 |
|---|---|---|---|---|---|
| SCORE-SEL-01 | 판정 점수 선택 (T-score / Z-score / 보류) | ISCD 2023 Adult Official Positions | `ScoreBasisRules` | `ScoreBasisRulesTest` | (미서명) |
| ZSCORE-LOW-01 | Z-score 문구 | Z ≤ -2.0: "연령 기대치 이하 (below the expected range for age)", 그 외: "연령 기대 범위 이내". "골다공증" 문구는 사용하지 않음 | 구현됨 (`DxaInterpretationEngine`) | (미서명) |
| DIAG-SITE-01 | 진단 부위: 요추 L1-L4, 대퇴경부/전체 고관절 중 낮은 값. Ward's, 대전자는 진단 제외 | ISCD 2023 "Central DXA for Diagnosis" | `FemurRuleEngine` | `FemurRuleEngineTest` | (미서명) |
| WHO-THR-01 | WHO 분류 | 정상 T ≥ -1.0, 골감소 -2.5 < T < -1.0, 골다공증 T ≤ -2.5. 비교는 BigDecimal로 정확히 수행 | 구현됨 (`WhoClassification.fromTScore`) | (미서명) |
| LUMBAR-EXCL-01 | 인접 분절 T 차이 ≥ 1.0이면 제외 후보. 사용자 확인 후에만 제외 | CLAUDE.md "Lumbar Spine" 규칙 3 (확인 절차는 의사 확인 필요) | `LumbarSpineRuleEngine` | `EdgeCaseTest` (확인 전/후) | (미서명) |
| LUMBAR-COMB-01 | 복합 행은 연속 분절만 사용. 연속 조합이 없으면 사용 불가 | CLAUDE.md "No arbitrary selection" | `LumbarSpineRuleEngine.findBestCombination` | `EdgeCaseTest` | (미서명) |
| DMAB-INT-01 | 데노수맙 투여 간격 180일 | 프로젝트 기준 확정 (2026-11-26, 사용자 결정). 달력 6개월 여부는 미결 | `DenosumabRuleEngine` | `EdgeCaseTest` | (미서명) |

## 원문 인용 (ISCD 2023 Adult Official Positions, https://iscd.org/learn/official-positions/adult-positions/)

- 폐경 전 여성, 50세 미만 남성: "Z-scores, not T-scores, are preferred. This is particularly important in children."
- "A Z-score of -2.0 or lower is defined as 'below the expected range for age'" / 그 이상은 "within the expected range for age."
- "Osteoporosis cannot be diagnosed in men under age 50 on the basis of BMD alone."
- "The WHO diagnostic criteria may be applied to women in the menopausal transition."
- 폐경 후 여성, 50세 이상 남성: "T-scores are preferred."
- 진단 부위: "Other hip regions of interest, including Ward's area and the greater trochanter, should not be used for diagnosis."
- 대퇴골: "Use femoral neck or total hip, whichever is lowest."

원문 확인 범위: 페이지 앞부분(약 40,000자)을 원문으로 확인했습니다. 뒷부분은 요약으로만 받아 인용하지 않았습니다. PDF 원문(2023-ISCD-Adult-Positions.pdf)은 아직 확인하지 않았습니다.

## 구현된 판정 흐름 (SCORE-SEL-01)

| 대상 | 판정 기준 |
|---|---|
| 18세 미만 | Z-score 기준, WHO 분류 미적용 |
| 남성 50세 이상 | T-score (WHO) |
| 남성 50세 미만 | Z-score 기준 |
| 여성, 폐경 후 | T-score (WHO) |
| 여성 40세 미만, 폐경 후로 체크되지 않음 | Z-score 기준 (폐경 전으로 간주, 사용자 결정 2026-11-26) |
| 여성 40세 이상, 폐경 전 | Z-score 기준 |
| 여성 40세 이상, 폐경 여부 미입력 | 판정 보류 (REVIEW), 팝업 경고 |
| 여성, 폐경 후로 체크 | T-score (WHO), 나이와 무관 |
| 여성, 양측 난소 적출 체크 | T-score (WHO), 나이와 무관 (수술적 폐경, 사용자 결정 2026-11-26, 의사 서명 대기) |
| 나이 또는 성별 불명 | 판정 보류 (REVIEW), 팝업 경고 |

보류 상태에서는 WHO 분류를 만들지 않고, 화면에도 "미산정"으로 표시합니다. 보류를 "정상"으로 표시하지 않습니다.

## 결정 사항 (방향 선택, 의사 서명 대기)

사용자가 `kr.co` 방식을 선택했습니다(2026-11-26). LUMBAR-ADJ-01, LUMBAR-EXCL-02, DMAB-EARLY-01, SCAN-EARLY-01은 `rules` 패키지에 구현되었습니다(테스트: `DecidedRulesTest`). 의사 서명 전까지 임시 기준입니다.

참고: 조기 시행 사유 입력은 아직 화면에 없으며, 앱은 사유 없음(false)으로 호출합니다.

| ID | 항목 | 선택한 방식 (kr.co 기준) | 현재 `rules` 구현 | 의사 서명 |
|---|---|---|---|---|
| LUMBAR-ADJ-01 | 인접 분절 정의 | T 차이는 **모든 다른 분절**과 비교하고, 차이 ≥ 1.0이면 경고 (`SpineAdjudicator.computeMaxDiffWithOthers`) | 연속(인접) 분절끼리만 비교 | (미서명) |
| LUMBAR-EXCL-02 | 배제 근거 기재 | 배제 시 **사유 코드 + 상세 사유 텍스트 필수**, 공란이면 오류 (`SpineAdjudicator.validateExclusionReason`) | 사유 항목(enum)과 사용자 확인만 사용 | (미서명) |
| DMAB-EARLY-01 | 데노수맙 조기 투여 | 180일 미만이라도 **28일 이내**이고 사유가 기재되면 허용, 28일 초과는 불가 (`TherapyScheduleChecker.validateDenosumabInjectionInterval`) | 180일 미만은 모두 불가 | (미서명) |
| LUMBAR-COMB-02 | 복합 행 선택 | 남은 분절이 연속이면 **리포트의 복합 행**을 사용(장비 계산 BMD·T·Z). 연속이 끊기면 평균을 내지 않고 REQUIRES_REVIEW. 분절 평균은 사용하지 않음 | 구현됨 (`LumbarSpineRuleEngine`) | (미서명) |
| SCAN-EARLY-01 | 골밀도 추적검사 조기 시행 | 1년 미만이라도 **28일 이내**이고 사유가 기재되면 허용 (`TherapyScheduleChecker.evaluateScanSchedule`) | 365일 미만은 모두 불가 | (미서명) |

### 구현 이행 계획
1. (완료) `LumbarSpineRuleEngine`: 모든 분절 쌍 비교, 배제 시 상세 사유 필수
2. (완료) `DenosumabRuleEngine`: 28일 이내 조기 시행은 사유가 있을 때만 허용. `TherapyScheduleRules`는 이미 kr.co 방식
3. `kr.co` 패키지(`SpineAdjudicator`, `AdjudicationEngine`) 삭제, 관련 테스트는 `rules` 기준으로 재작성. 이때 `SpineAdjudicator`의 평균 방식은 버리고, 복합 행 선택은 `rules` 방식을 따름

## 2026-11-26 제안 반영 현황

| # | 항목 | 상태 |
|---|---|---|
| 1 | 복합 행: 리포트 값 사용, 분절 평균 금지 | 구현됨. kr.co 평균 로직 삭제는 다음 단계 |
| 2 | 골감소 -1.0 경계 (정수 비교 대신 BigDecimal) | 구현됨 |
| 3 | 데노수맙 간격 | 180일 (사용자 결정 2026-11-26). 달력 6개월 방식은 채택하지 않음 |
| 4 | Z 문구 | 구현됨 |
| 5 | 18세 → 20세 기준 | 의사 확인 대기 (현재 코드는 18세) |
| 6 | 폐경 나이 기준 | 40세 기준 (사용자 결정 2026-11-26): 40세 미만 폐경 전 간주, 40세 이상은 폐경 여부 입력 필수(미입력 시 보류). 의사 서명 대기 |
| 7 | 난소 적출 → 폐경 후(T-score) | 구현됨 (사용자 결정) |
| 8 | Z 대상 부위 선택 | 사용자 결정 (2026-11-26): 진단 부위(요추 복합 행, 대퇴경부, 전체 고관절) 중 **가장 낮은 Z**. Wards·Troch 제외 (구현됨) |
| 9 | 2차성 원인 목록 | 코드에 넣지 않음. 문구만 출력. 참고 목록은 의사 승인 문서로 별도 관리 (미작성) |

폐경 상태 모델(`MenopausalStatus` enum)과 Z 경로 재정리는 다음 단계입니다. 폐경 이행기(PERIMENOPAUSAL)의 T 사용 여부는 의사가 정합니다.

## 아직 미결인 사항

1. **(해결됨)** 복합 행 선택 방식은 LUMBAR-COMB-02로 `rules` 방식(연속 조합 중 선택)을 정했습니다.
2. **폐경 후 기준 나이**: ISCD 원문에 기준 나이가 없습니다. 40세 미만 폐경 전 간주는 사용자 결정(임시)이며, 40세 이상 미입력 처리는 보류입니다.
3. **18세 미만 Z-score 전용 기준**: 프로젝트 제안값입니다. 경계는 원문에서 확인하지 않았습니다.
4. **Z ≤ -2.0 문구와 2차성 원인 검토 권고**: 문구는 ISCD 원문에 근거하지만 권고 문구는 의사 확인이 필요합니다.
5. **2차성 골다공증 단서 목록**: 갑상선기능항진증, 다발성 골수종, 스테로이드 복용 등은 제안 내용입니다.
6. **골감소 -1.0 경계**: 원문 확인이 필요합니다.
7. **데노수맙 달력 6개월 여부**: 현재 180일로 확정되어 있으나 의사 서명 전에 재확인합니다.
8. **Z-score 대상의 부위 선택 기준**: 종합 판정의 부위 선택이 여전히 T-score 기준입니다.
9. **양측 난소 적출 규칙**: 사용자 결정(수술적 폐경으로 T-score 적용)이며 의사 서명 대기입니다.

## 검토 기록

| 날짜 | 검토자 | 결정 | 서명 |
|---|---|---|---|
| (미정) | (미정) | (미정) | (미서명) |
