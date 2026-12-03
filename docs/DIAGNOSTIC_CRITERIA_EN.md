# GDSEMR-DEXA-2026 : Clinical Diagnostic Criteria & Adjudication Algorithms

- **Effective Date**: 2026-12-03
- **Applicable Rules**:
  1. Korean HIRA Public Notice No. 2025-132 (Effective June 1, 2025)
  2. ISCD 2023 Adult Official Positions (International Society for Clinical Densitometry)
  3. WHO 1994 Diagnostic Criteria for Osteoporosis

---

## 1. Diagnostic Score Selection Algorithm (T-Score vs Z-Score) (SCORE-SEL-01)

Selects diagnostic scoring standard based on patient sex, age, menopausal status, and history of bilateral oophorectomy. Default guessing is prohibited.

| Patient Category | Scoring Standard | Apply WHO Classes | Clinical Rationale & Reporting Policy |
|---|---|:---:|---|
| **Age < 18 (Pediatric)** | Z-score (for age) | NO | Pediatric skeleton undergoes growth peak |
| **Male Age >= 50** | T-score (WHO) | YES | Standard WHO diagnostic population |
| **Male Age < 50** | Z-score (for age) | NO | ISCD: Z-score preferred below age 50 |
| **Female Postmenopausal** | T-score (WHO) | YES | Postmenopausal estrogen deficiency bone |
| **Female Bilat. Oophorectomy** | T-score (WHO) | YES | Surgical menopause recognized by rules |
| **Female < 40 (Regardless)** | Z-score (for age) | NO | Age < 40 presumed premenopausal |
| **Female >= 40 Premenopausal** | Z-score (for age) | NO | Premenopausal state reported by Z-score |
| **Female >= 40 Unknown Meno** | REVIEW_REQUIRED | HELD | Cannot assume; triggers physician review |
| **Missing Age or Sex Info** | REVIEW_REQUIRED | HELD | Mandatory demographic missing -> Hold |

### Official Z-Score Reporting Phrase (ZSCORE-LOW-01)
- **Z <= -2.0**: `"Below the expected range for age - Consider evaluation for secondary causes"`
- **Z > -2.0**: `"Within the expected range for age"`
- *Note*: The term "Osteoporosis" is never used for patients evaluated under Z-scores.

---

## 2. WHO Bone Mineral Density Diagnostic Classification (WHO-THR-01)

WHO diagnostic thresholds evaluated on eligible T-score populations.
Evaluated using exact `BigDecimal` comparison to eliminate floating-point representation errors.

| Diagnostic Category | T-Score Threshold | Clinical Interpretation & HIRA Eligibility |
|---|:---:|---|
| **Normal** | `T >= -1.0` | Normal bone density. Medication non-covered |
| **Osteopenia** | `-2.5 < T < -1.0` | Lifestyle modif.; conditional coverage (fx) |
| **Osteoporosis** | `T <= -2.5` | Medical therapy indicated; HIRA covered |

---

## 3. Lumbar Spine (AP Spine L1-L4) Adjudication (HIRA Notice No. 2025-132)

Adheres to Korean HIRA Public Notice No. 2025-132 (Effective June 1, 2025).
Eliminates cherry-picking and attaches device composite rows as reference values.

### Core Principles
1. **Lumbar spine is evaluated by the arithmetic MEAN T-score across 4 levels (L1~L4).**
2. **At least 2 valid vertebrae are required** (if >= 3 excluded, spine is unusable).
3. **Vertebrae without documented clinical justifications MUST NOT be excluded.**
   *(Valid reasons: Fracture, degenerative change, inter-level delta T >= 1.0, implant)*
4. **Final lumbar evaluation equals the mean T-score of all remaining valid vertebrae.**
5. **If remaining vertebrae form a contiguous set, the DXA composite row is attached.**

| Valid Vertebrae | Excluded | Evaluated T-Score | Device Composite Row Reference |
|---|---|---|---|
| **L1, L2, L3, L4** | None (All) | Mean(L1..L4) | Attached: [L1-L4] Composite Row |
| **L1, L2, L3** | L4 Excluded | Mean(L1..L3) | Attached: [L1-L3] Composite Row |
| **L2, L3, L4** | L1 Excluded | Mean(L2..L4) | Attached: [L2-L4] Composite Row |
| **L1, L2** | L3, L4 Excl. | Mean(L1..L2) | Attached: [L1-L2] Composite Row |
| **L2, L3** | L1, L4 Excl. | Mean(L2..L3) | Attached: [L2-L3] Composite Row |
| **L3, L4** | L1, L2 Excl. | Mean(L3..L4) | Attached: [L3-L4] Composite Row |
| **L1, L3 (Non-cont.)** | L2, L4 Excl. | Mean(L1, L3) | No composite row -> HIRA Mean only |
| **L1, L4 (Non-cont.)** | L2, L3 Excl. | Mean(L1, L4) | No composite row -> HIRA Mean only |
| **L2, L4 (Non-cont.)** | L1, L3 Excl. | Mean(L2, L4) | No composite row -> HIRA Mean only |
| **<= 1 Vertebra** | >= 3 Excluded | Spine UNUSABLE | Excluded -> Diagnosis based on hip |

---

## 4. Femur (Hip) Adjudication Algorithm (DIAG-SITE-01)

| Femur Region | Diagnostic Status | Adjudication & Insurance Rule |
|---|:---:|---|
| **Femur Neck** | Standard Eligible | Lowest T-score between Neck and Total is selected |
| **Total Hip** | Standard Eligible | Lowest T-score between Neck and Total is selected |
| **Ward's Triangle** | Not Permitted | NOT recognized for diagnosis; claims will be cut |
| **Greater Trochanter** | Not Permitted | NOT recognized for diagnosis; claims will be cut |

---

## 5. Denosumab (Prolia) Administration & Follow-up Scheduling Rules

| Audit Item | Standard Cycle | Early Tolerance | Reimbursement Denial Rule |
|---|:---:|:---:|---|
| **Next Denosumab Injection** | 180 days (6 mo) | Up to 28 days early | Documented reason mandatory |
| **Next DEXA Follow-up Scan** | 365 days (1 yr) | Up to 28 days early | Documented reason mandatory |
| **Post-Denosumab Scan Timing** | 180 days post-dose | Scan >= 180 d post | Scan < 180 d cannot test efficacy |
