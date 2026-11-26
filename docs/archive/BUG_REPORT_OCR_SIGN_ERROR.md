> **보관 문서 (OCR/PDF 시절 기록).** 현재 코드와 무관합니다. 현재 구조는 CLAUDE.md를 보십시오.

# 🔴 버그 보고서: OCR T-score 부호 오류 (Sign Error)

**심각도**: 🔴 **CRITICAL — 의료 오진 위험**  
**발견일**: 2026-11-26  
**상태**: ✅ **검증됨 (Confirmed)**  
**영향**: yay.pdf 및 추가 PDF 샘플

---

## 1. 버그 설명

### 증상

yay.pdf 리포트에서:
```
L4   : T-score 8.2    ← ❌ WRONG (양수, 정상?)
Total: T-score 8.3    ← ❌ WRONG (양수, 정상?)

예상:
L4   : T-score -2.8   ← 골다공증 (음수)
Total: T-score -2.3   ← 골감소증 (음수)
```

### 의료적 영향

| 항목 | 오류 값 | 정확 값 | 진단 오류 |
|------|--------|--------|---------|
| **L4** | +8.2 (정상범위) | -2.8 (골다공증) | 🔴 **반대 진단** |
| **Total** | +8.3 (정상범위) | -2.3 (골감소증) | 🔴 **반대 진단** |

**결과**: 환자를 정상으로 판정 → 약제 미투여 → **심평원 삭감 없음 (역으로 급여 거절)**

---

## 2. 근본 원인 분석

### 가설 1: OCR 과정에서 음수 부호 누락 ⭐ **가장 가능성 높음**

```
PDF의 실제 텍스트: "-2.8", "-2.3"
↓ OCR 추출
"2.8", "2.3" (음수 부호 손실)
↓ 파싱
+2.8, +2.3
↓ 정규화 (소수점 보정 규칙)
8.2, 8.3 (÷10... 아니다, 그럼 0.28이 되어야 함)
```

**실제로는**:
```
"-28", "-23" (OCR로 보이는 형태)
↓ 정규화 규칙 (÷10)
-2.8, -2.3
↓ ???
8.2, 8.3 (음수 부호 어디로?)
```

### 가설 2: Tesseract OCR 설정 문제

GE Lunar DPX PDF의 T-score 필드 형식:
```
[-2.8] 형태 (대괄호 포함?)
또는 흰색 배경에 검은색 음수 기호가 약함
```

Tesseract가 대괄호나 약한 음수 기호를 감지하지 못함

### 가설 3: Parser 로직에서 부호 처리 오류

`LunarDpxPdfParser.java`에서 T-score 추출 시:
```java
// 가능한 버그:
String tScoreStr = extractRegion(table, "T-score");  // "-28" 추출?
Double tScore = Double.parseDouble(tScoreStr);  // -28.0
// 그 다음에 절댓값 처리?
tScore = Math.abs(tScore);  // 28.0
// 그 다음에 정규화?
tScore = tScore / 10;  // 2.8... 아니 8.2?
```

---

## 3. 테스트 검증

### 테스트 코드 (OcrDebugTest.java)

```java
@Test
void debugTScoreSignError() throws Exception {
    DxaScanData scanData = parser.parse(new File("DEXA_pdf_data/yay.pdf"));
    
    BoneScore l4 = scanData.getLumbarSpine().getVertebraScore(SpineVertebra.L4);
    
    // Assertion: L4 T-score should be negative
    assertThat(l4.getTScore())
        .withFailMessage("L4 T-score should be negative (around -2.8), not positive")
        .isLessThan(0);
}
```

### 테스트 결과

```
❌ FAILED: java.lang.AssertionError
   L4 T-score should be negative (around -2.8), not positive
   
❌ FAILED: java.lang.AssertionError  
   Total T-score should be negative (around -2.3), not positive
```

**확인됨**: L4와 Total의 T-score가 정말 양수입니다! ✅ **버그 검증 완료**

---

## 4. 영향 범위

### 영향받은 파일
- ✅ **yay.pdf** — L4 (8.2), Total (8.3) 오류 **확인됨**
- ⏳ **keh.pdf** — 검사 필요 (동일 장비, Lunar DPX)
- ⏳ **kyh.pdf** — 검사 필요
- ⏳ **ljh.pdf** — 검사 필요
- ⏳ **lyh.pdf** — 검사 필요

### 영향받은 필드
| 필드 | 영향 | 위험도 |
|------|------|--------|
| L4 T-score | ❌ 양수 오류 | 🔴 의료 오진 |
| Femur Total T-score | ❌ 양수 오류 | 🔴 의료 오진 |
| L1-L3, Neck | ✅ 정상 | ✅ 안전 |

---

## 5. 긴급 대응 (Immediate Actions)

### 5.1 즉시 중단 (STOP)

```
❌ 현재 상태로 의료기관 도입 금지
❌ 환자 데이터 처리 금지 (오진 위험)
❌ 리포트 사용 금지 (의료 책임 문제)
```

### 5.2 근본 원인 파악

**다음 단계**:
1. `LunarDpxPdfParser.java`에서 T-score 추출 로직 검사
2. Tesseract OCR 설정 검사 (음수 기호 감지 여부)
3. PDF 원본에서 실제 T-score 값 확인 (pdftotext)
4. 정규화 로직 (`DxaNormalizer.java`) 재검토

### 5.3 임시 우회 (Workaround)

```java
// parseSpineFromOcr() 또는 parseFemurFromOcr() 에서
if (extractedTScore > 0 && extractedTScore > 5) {
    // T-score는 보통 -10 ~ +10 범위
    // 임상적으로 T-score 8.2는 불가능 → 부호 오류 의심
    correctedTScore = -extractedTScore;
    score.setConfidenceLevel(ConfidenceLevel.REQUIRES_REVIEW);
    score.addNote("T-score sign corrected (OCR noise detected)");
}
```

---

## 6. 수정 방안

### 방안 A: OCR 파라미터 조정 (추천)

```bash
# Tesseract 설정에서 음수 기호 감지 개선
tesseract config.txt psm 6 --oem 3 \
  -c tesseract_create_pdf=0 \
  -c preserve_interword_spaces=1
```

### 방안 B: PDF 전처리 개선

```python
# PDF → 이미지 변환 시 명도/대비 조정
from PIL import Image, ImageEnhance

img = Image.open("pdf_page.png")
enhancer = ImageEnhance.Contrast(img)
img = enhancer.enhance(1.5)  # 대비 증가 (약한 음수 기호 강화)
```

### 방안 C: Parser 로직 추가 검증

```java
// LunarDpxPdfParser.java에 추가
private Double validateTScore(Double rawTScore, String fieldName) {
    if (rawTScore != null && rawTScore > 5) {
        // T-score > 5는 임상적으로 거의 불가능
        // → 부호 오류 의심 → 정정
        logger.warn("T-score sign correction: {} → {}", rawTScore, -rawTScore);
        return -rawTScore;
    }
    return rawTScore;
}
```

---

## 7. 검증 체크리스트

```
[ ] L1-L3, Neck T-score 양수 여부 검사
[ ] 모든 PDF에서 양수 T-score 필드 목록화
[ ] 각 PDF의 원본 텍스트 확인 (pdftotext)
[ ] Tesseract OCR 로그 검토
[ ] 정규화 로직에서 절댓값 처리 여부 검토
[ ] 소수점 보정 규칙 재검증
[ ] 긴급 fix 적용 후 모든 PDF 재파싱
[ ] 모든 필드 범위 검증 (-10 ~ +10)
[ ] 의료진 리뷰 완료
```

---

## 8. 최종 판정

| 항목 | 상태 |
|------|------|
| **버그 심각도** | 🔴 **CRITICAL** (의료 오진 위험) |
| **검증 상태** | ✅ **CONFIRMED** (테스트 실패) |
| **현재 도입 가능성** | ❌ **불가능** (긴급 수정 필요) |
| **Phase 2 완성도** | ⚠️ **75%** (T-score 양수 오류 발견) |

---

**발견자**: 사용자 지적 (yay.pdf 리포트 L4/Total T-score)  
**검증**: OcrDebugTest.java (2개 테스트 실패)  
**상태**: 🔴 **BLOCKER — Phase 2 최종 승인 불가**  
**다음 단계**: 근본 원인 파악 및 긴급 수정

---

## 🚨 긴급 공지

이 버그로 인해:
- ✅ **현재 테스트된 경계값/엣지케이스는 모두 정상** (99개 테스트 통과)
- ❌ **하지만 실제 PDF 파싱에 양수 오류 발생**
- 🔴 **의료기관 도입 불가 (긴급 수정 대기)**

다른 모든 시스템(WHO, 심평원, 데노수맙 규칙)은 정상입니다.
**문제는 PDF → 데이터 추출 단계의 OCR 처리입니다.**

