# 판정 규칙 대장 (RULES)

모든 규칙은 근거 문서, 코드 위치, 테스트를 함께 가집니다. 의사 검토 전까지 "서명" 칸은 비워 둡니다.
테스트 이름에 규칙 ID를 넣어 추적합니다.

## 규칙 목록

| ID | 내용 | 근거 | 구현 | 테스트 | 의사 서명 |
|---|---|---|---|---|---|
| SCORE-SEL-01 | 판정 점수 선택 (T-score / Z-score / 보류) | ISCD 2023 Adult Official Positions | `ScoreBasisRules` | `ScoreBasisRulesTest` | (미서명) |
| ZSCORE-LOW-01 | Z ≤ -2.0이면 "연령 기대치 이하", 골다공증 아님, 2차성 원인 검토 권고 | ISCD 2023 (문구) / 권고 문구는 의사 확인 필요 | `DxaInterpretationEngine.addZScoreSummary` | `ScoreBasisRulesTest`(기준), 문구 테스트 예정 | (미서명) |
| DIAG-SITE-01 | 진단 부위: 요추 L1-L4, 대퇴경부/전체 고관절 중 낮은 값. Ward's, 대전자는 진단 제외 | ISCD 2023 "Central DXA for Diagnosis" | `FemurRuleEngine` | `FemurRuleEngineTest` | (미서명) |
| WHO-THR-01 | 골다공증 T ≤ -2.5, 골감소 -2.5 < T < -1.0, 정상 T ≥ -1.0 | ISCD 2023 (-2.5 확인). -1.0 경계는 원문 미확인 (CLAUDE.md 요약) | `WhoRuleEngine` | `WhoRuleEngineTest` | (미서명) |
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

## 미결 사항 (의사와 확정 필요)

1. **40세 미만 폐경 전 간주 (구현됨, 의사 서명 대기)**: 사용자 결정(2026-11-26)으로 40세 미만 여성은 폐경 후로 체크되지 않으면 폐경 전으로 봅니다. ISCD 원문에 기준 나이는 없습니다. 수술적 폐경(양측 난소적출 등)은 현재 입력 항목이 아니므로 반영되지 않습니다.
1a. **40세 이상 폐경 여부 미입력**: 보류합니다. 의사가 처리 방식을 정해야 합니다.
2. **18세 미만 Z-score 전용 기준**: 프로젝트 제안값입니다. ISCD는 소아에서 Z-score를 강조하지만, 18세 경계는 원문에서 확인하지 않았습니다.
3. **Z ≤ -2.0 문구와 2차성 원인 검토 권고**: 문구는 ISCD 원문에 근거하지만, 권고 문구 자체는 의사 확인이 필요합니다.
4. **이차성 골다공증 단서 목록**: 갑상선기능항진증, 다발성 골수종, 스테로이드 복용 등은 제안 내용입니다. 원문 확인과 의사 검토가 필요합니다.
5. **골감소 -1.0 경계**: WHO 원문 또는 ISCD 원문에서 확인해야 합니다.
6. **LUMBAR-EXCL-01 확인 절차**: 사용자 확인 후 제외하는 현재 방식이 맞는지 의사가 확인해야 합니다.
7. **DMAB-INT-01 달력 기준 여부**: 현재 180일로 확정되어 있으나, 의사 서명 전에 재확인합니다.

## 검토 기록

| 날짜 | 검토자 | 결정 | 서명 |
|---|---|---|---|
| (미정) | (미정) | (미정) | (미서명) |
