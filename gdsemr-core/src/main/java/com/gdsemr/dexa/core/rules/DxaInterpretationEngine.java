package com.gdsemr.dexa.core.rules;

import com.gdsemr.dexa.core.model.*;

import java.time.LocalDate;
import java.util.List;

/**
 * Master interpretation engine that coordinates lumbar spine, femur, WHO criteria,
 * and HIRA reimbursement rules into a finalized diagnosis and formatted draft report.
 */
public class DxaInterpretationEngine {

    private final LumbarSpineRuleEngine lumbarRuleEngine;
    private final FemurRuleEngine femurRuleEngine;
    private final WhoRuleEngine whoRuleEngine;
    private final DenosumabRuleEngine denosumabRuleEngine;

    public DxaInterpretationEngine() {
        this.lumbarRuleEngine = new LumbarSpineRuleEngine();
        this.femurRuleEngine = new FemurRuleEngine();
        this.whoRuleEngine = new WhoRuleEngine();
        this.denosumabRuleEngine = new DenosumabRuleEngine();
    }

    public DxaInterpretationEngine(LumbarSpineRuleEngine lumbarRuleEngine,
                                 FemurRuleEngine femurRuleEngine,
                                 WhoRuleEngine whoRuleEngine,
                                 DenosumabRuleEngine denosumabRuleEngine) {
        this.lumbarRuleEngine = lumbarRuleEngine;
        this.femurRuleEngine = femurRuleEngine;
        this.whoRuleEngine = whoRuleEngine;
        this.denosumabRuleEngine = denosumabRuleEngine;
    }

    public OverallDxaDiagnosis interpret(DxaScanData scanData,
                                         List<LumbarClinicalFlag> clinicalFlags,
                                         DenosumabAdministrationRecord lastDenosumabRecord,
                                         LocalDate priorDxaDate,
                                         LocalDate evaluationDate) {
        if (scanData == null) {
            throw new IllegalArgumentException("DxaScanData cannot be null");
        }

        OverallDxaDiagnosis diagnosis = new OverallDxaDiagnosis();

        // 1. Evaluate Lumbar Spine
        LumbarEvaluationResult lumbarResult = lumbarRuleEngine.evaluate(scanData.getLumbarSpine(), clinicalFlags);
        diagnosis.setLumbarEvaluation(lumbarResult);

        // 2. Evaluate Femur
        FemurEvaluationResult femurResult = femurRuleEngine.evaluate(scanData.getFemur());
        diagnosis.setFemurEvaluation(femurResult);

        // 3. Determine lowest T-score & region between valid Spine and Femur
        Double spineT = (lumbarResult.isSpineUsable() && lumbarResult.getSelectedScore() != null)
                ? lumbarResult.getSelectedScore().getTScore() : null;
        Double femurT = (femurResult.getSelectedScore() != null)
                ? femurResult.getSelectedScore().getTScore() : null;

        String worstRegion = "";
        Double worstT = null;
        Double worstBmd = null;

        if (spineT != null && femurT != null) {
            if (spineT <= femurT) {
                worstT = spineT;
                worstRegion = "AP Spine " + (lumbarResult.getSelectedCombination() != null ? lumbarResult.getSelectedCombination().getLabel() : "");
                worstBmd = lumbarResult.getSelectedScore().getBmd();
            } else {
                worstT = femurT;
                worstRegion = "Femur " + femurResult.getSelectedRegion();
                worstBmd = femurResult.getSelectedScore().getBmd();
            }
        } else if (spineT != null) {
            worstT = spineT;
            worstRegion = "AP Spine " + (lumbarResult.getSelectedCombination() != null ? lumbarResult.getSelectedCombination().getLabel() : "");
            worstBmd = lumbarResult.getSelectedScore().getBmd();
        } else if (femurT != null) {
            worstT = femurT;
            worstRegion = "Femur " + femurResult.getSelectedRegion();
            worstBmd = femurResult.getSelectedScore().getBmd();
            if (!lumbarResult.isSpineUsable()) {
                diagnosis.addClinicalSummaryPoint("[요추 배제] 요추 분절 심사기준 미달로 대퇴골 단독 기준으로 종합 진단함.");
            }
        }

        diagnosis.setWorstTScore(worstT);
        diagnosis.setWorstBmd(worstBmd);
        diagnosis.setWorstRegion(worstRegion);

        // 4. WHO Classification & HIRA Reimbursement Eligibility
        if (worstT != null) {
            WhoClassification classification = whoRuleEngine.classify(worstT);
            diagnosis.setWhoClassification(classification);
            boolean isEligible = worstT <= -2.5; // 다334가 및 골다공증 치료제 급여 기준 (T-score <= -2.5)
            diagnosis.setHiraReimbursementEligible(isEligible);
        }

        // 5. Denosumab & Follow-up Timeline Evaluation
        DenosumabEvaluationResult denosumabResult = denosumabRuleEngine.evaluate(
                lastDenosumabRecord,
                (priorDxaDate != null ? priorDxaDate : (scanData.getExam() != null ? scanData.getExam().getExamDate() : null)),
                evaluationDate
        );
        diagnosis.setDenosumabEvaluation(denosumabResult);

        // 6. Generate Clinical Draft Report
        String report = buildDraftReport(scanData, diagnosis);
        diagnosis.setDraftReportText(report);

        return diagnosis;
    }

    private String buildDraftReport(DxaScanData scanData, OverallDxaDiagnosis diag) {
        StringBuilder sb = new StringBuilder();
        PatientInfo p = scanData.getPatient();
        DxaExamInfo e = scanData.getExam();
        LumbarEvaluationResult l = diag.getLumbarEvaluation();
        FemurEvaluationResult f = diag.getFemurEvaluation();
        DenosumabEvaluationResult d = diag.getDenosumabEvaluation();

        sb.append("====================================================================\n");
        sb.append("                 [GDSEMR-DEXA-2026] 골밀도 판독 소견서              \n");
        sb.append("====================================================================\n");
        sb.append(String.format("환자번호: %-12s 성명: %-8s 성별/연령: %s/%.1f세\n",
                safeStr(p.getPatientId()), safeStr(p.getName()), safeStr(p.getSex()), p.getAgeYears() != null ? p.getAgeYears() : 0.0));
        sb.append(String.format("신장/체중: %.1f cm / %.1f kg  생년월일: %s\n",
                p.getHeightCm() != null ? p.getHeightCm() : 0.0,
                p.getWeightKg() != null ? p.getWeightKg() : 0.0,
                p.getBirthDate() != null ? p.getBirthDate().toString() : "-"));
        sb.append(String.format("검사일자: %-12s 장비/기관: %s (%s) / %s\n",
                e.getExamDate() != null ? e.getExamDate().toString() : "-",
                safeStr(e.getEquipmentModel()), safeStr(e.getManufacturer()), safeStr(e.getHospitalName())));
        sb.append("--------------------------------------------------------------------\n");
        sb.append("[1. 측정 부위별 세부 수치]\n");

        // Spine
        sb.append("▶ 요추 (AP Spine):\n");
        LumbarSpineData spine = scanData.getLumbarSpine();
        for (SpineVertebra v : SpineVertebra.allLevels()) {
            BoneScore s = spine.getVertebraScore(v);
            if (s != null) {
                sb.append(String.format("   - %-4s : BMD %-6.3f g/cm²  |  T-score %-5.1f  |  Z-score %-5.1f\n",
                        v.getLabel(), s.getBmd() != null ? s.getBmd() : 0.0,
                        s.getTScore() != null ? s.getTScore() : 0.0,
                        s.getZScore() != null ? s.getZScore() : 0.0));
            }
        }
        if (l.getSelectedScore() != null && l.getSelectedCombination() != null) {
            sb.append(String.format("   => 선택 조합 (%s): BMD %.3f g/cm², T-score %.1f\n",
                    l.getSelectedCombination().getLabel(),
                    l.getSelectedScore().getBmd() != null ? l.getSelectedScore().getBmd() : 0.0,
                    l.getSelectedScore().getTScore() != null ? l.getSelectedScore().getTScore() : 0.0));
        }

        // Femur
        sb.append("▶ 대퇴골 (Femur - Left):\n");
        FemurData femur = scanData.getFemur();
        if (femur.getNeck() != null) {
            sb.append(String.format("   - Neck  : BMD %-6.3f g/cm²  |  T-score %-5.1f  |  Z-score %-5.1f\n",
                    femur.getNeck().getBmd() != null ? femur.getNeck().getBmd() : 0.0,
                    femur.getNeck().getTScore() != null ? femur.getNeck().getTScore() : 0.0,
                    femur.getNeck().getZScore() != null ? femur.getNeck().getZScore() : 0.0));
        }
        if (femur.getTotal() != null) {
            sb.append(String.format("   - Total : BMD %-6.3f g/cm²  |  T-score %-5.1f  |  Z-score %-5.1f\n",
                    femur.getTotal().getBmd() != null ? femur.getTotal().getBmd() : 0.0,
                    femur.getTotal().getTScore() != null ? femur.getTotal().getTScore() : 0.0,
                    femur.getTotal().getZScore() != null ? femur.getTotal().getZScore() : 0.0));
        }
        if (femur.getWards() != null) {
            sb.append(String.format("   - Wards : BMD %-6.3f g/cm²  |  T-score %-5.1f (참고용, 단독인정불가)\n",
                    femur.getWards().getBmd() != null ? femur.getWards().getBmd() : 0.0,
                    femur.getWards().getTScore() != null ? femur.getWards().getTScore() : 0.0));
        }

        sb.append("--------------------------------------------------------------------\n");
        sb.append("[2. 심평원(HIRA) 심사기준 적합성 검토]\n");
        sb.append("▶ 요추 평가: ").append(l.getAuditRationale()).append("\n");
        if (!l.isSpineUsable()) {
            sb.append("   ※ 경고: 요추 적합 분절 미달로 요추 T-score 청구 불가.\n");
        }
        if (f.getRationale() != null) {
            sb.append("▶ 대퇴 평가: ").append(f.getRationale()).append("\n");
        }
        for (String w : l.getWarnings()) {
            sb.append("   ! ").append(w).append("\n");
        }
        for (String w : f.getWarnings()) {
            sb.append("   ! ").append(w).append("\n");
        }

        sb.append("--------------------------------------------------------------------\n");
        sb.append("[3. 종합 진단 및 급여 적정성 판정]\n");
        sb.append(String.format("▶ 최저 골밀도 부위: %s (T-score: %.1f, BMD: %.3f g/cm²)\n",
                diag.getWorstRegion(),
                diag.getWorstTScore() != null ? diag.getWorstTScore() : 0.0,
                diag.getWorstBmd() != null ? diag.getWorstBmd() : 0.0));
        sb.append(String.format("▶ WHO 진단 분류  : %s\n",
                diag.getWhoClassification() != null ? diag.getWhoClassification().getKoreanLabel() : "-"));
        sb.append(String.format("▶ 급여 인정 여부 : %s\n",
                diag.isHiraReimbursementEligible() ? "보험 급여 인정 (T-score ≤ -2.5)" : "선별/비급여 대상 (T-score > -2.5)"));

        if (d != null && d.getTimelineSummary() != null && !d.getTimelineSummary().isEmpty()) {
            sb.append("--------------------------------------------------------------------\n");
            sb.append("[4. 데노수맙(프롤리아) 및 추적검사 주기 점검]\n");
            sb.append("▶ ").append(d.getTimelineSummary()).append("\n");
            for (String alert : d.getAlerts()) {
                sb.append("   ! ").append(alert).append("\n");
            }
        }
        sb.append("====================================================================\n");

        return sb.toString();
    }

    private String safeStr(String s) {
        return s != null ? s : "-";
    }
}
