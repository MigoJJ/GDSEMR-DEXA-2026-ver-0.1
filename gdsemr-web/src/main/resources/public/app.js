/**
 * GDSEMR-DEXA-2026 : Single-Page Web Client Application (Vanilla JS)
 */
(function() {
  'use strict';

  // Global State
  let currentScanData = null;
  let currentDiagnosis = null;
  let currentCriteriaLang = 'ko';

  // DOM Elements
  const fileInput = document.getElementById('fileInput');
  const dropZone = document.getElementById('dropZone');
  const btnCriteria = document.getElementById('btnCriteria');
  const btnCopyReport = document.getElementById('btnCopyReport');
  const btnCopyReportInner = document.getElementById('btnCopyReportInner');
  const btnSaveEmr = document.getElementById('btnSaveEmr');

  // Metadata Banner
  const metaPatientName = document.getElementById('metaPatientName');
  const metaPatientId = document.getElementById('metaPatientId');
  const metaSexAge = document.getElementById('metaSexAge');
  const metaBody = document.getElementById('metaBody');
  const metaExamDate = document.getElementById('metaExamDate');
  const metaEquipment = document.getElementById('metaEquipment');
  const sysStatusText = document.getElementById('sysStatusText');

  // Sections
  const spineContainer = document.getElementById('spineVertebraeContainer');
  const femurTableBody = document.getElementById('femurTableBody');

  // Clinical Inputs
  const selPostmenopausal = document.getElementById('selPostmenopausal');
  const chkOophorectomy = document.getElementById('chkOophorectomy');
  const chkFracture = document.getElementById('chkFracture');
  const chkHrt = document.getElementById('chkHrt');
  const inputLastDenosumab = document.getElementById('inputLastDenosumab');

  // Badges & Report
  const cardWho = document.getElementById('cardWho');
  const valWhoClassification = document.getElementById('valWhoClassification');
  const valWorstScoreDetail = document.getElementById('valWorstScoreDetail');
  const cardReimbursement = document.getElementById('cardReimbursement');
  const valReimbursement = document.getElementById('valReimbursement');
  const valReimbursementSub = document.getElementById('valReimbursementSub');
  const cardSpineSummary = document.getElementById('cardSpineSummary');
  const valSpineSummary = document.getElementById('valSpineSummary');
  const valSpineCompositeRef = document.getElementById('valSpineCompositeRef');

  const auditAlertBox = document.getElementById('auditAlertBox');
  const auditAlertList = document.getElementById('auditAlertList');
  const clinicalSummaryList = document.getElementById('clinicalSummaryList');
  const draftReportText = document.getElementById('draftReportText');

  // Modal
  const criteriaModal = document.getElementById('criteriaModal');
  const btnCloseModal = document.getElementById('btnCloseModal');
  const tabKo = document.getElementById('tabKo');
  const tabEn = document.getElementById('tabEn');
  const criteriaContent = document.getElementById('criteriaContent');
  const btnCopyCriteria = document.getElementById('btnCopyCriteria');
  const btnDownloadCriteria = document.getElementById('btnDownloadCriteria');
  const toastNotification = document.getElementById('toastNotification');

  // Exclusion Reason Options
  const EXCLUSION_REASONS = [
    { code: 'DEGENERATIVE_CHANGE', label: '퇴행성 골변화 (Degenerative)' },
    { code: 'COMPRESSION_FRACTURE', label: '압박 골절 (Compression Fx)' },
    { code: 'HARDWARE_ARTIFACT', label: '보형물 / 수술 기구 (Hardware)' },
    { code: 'T_SCORE_DISCREPANCY', label: 'T-score 편차 ≥ 1.0 (Discrepancy)' },
    { code: 'OTHER', label: '기타 임상적 사유 (Other)' }
  ];

  // Initialize Event Listeners
  function init() {
    fileInput.addEventListener('change', handleFileSelect);

    // Drag and Drop
    ['dragenter', 'dragover'].forEach(name => {
      dropZone.addEventListener(name, (e) => { e.preventDefault(); dropZone.classList.add('dragover'); });
    });
    ['dragleave', 'drop'].forEach(name => {
      dropZone.addEventListener(name, (e) => { e.preventDefault(); dropZone.classList.remove('dragover'); });
    });
    dropZone.addEventListener('drop', (e) => {
      const files = e.dataTransfer.files;
      if (files && files.length > 0) uploadDicomFile(files[0]);
    });
    dropZone.addEventListener('click', () => fileInput.click());

    // Copy & Save
    btnCopyReport.addEventListener('click', copyDraftReport);
    btnCopyReportInner.addEventListener('click', copyDraftReport);
    btnSaveEmr.addEventListener('click', saveToEmr);

    // Clinical Inputs change
    [selPostmenopausal, chkOophorectomy, chkFracture, chkHrt, inputLastDenosumab].forEach(el => {
      el.addEventListener('change', triggerLiveReinterpretation);
    });

    // Criteria Modal
    btnCriteria.addEventListener('click', openCriteriaModal);
    btnCloseModal.addEventListener('click', () => criteriaModal.style.display = 'none');
    window.addEventListener('click', (e) => { if (e.target === criteriaModal) criteriaModal.style.display = 'none'; });
    tabKo.addEventListener('click', () => switchCriteriaTab('ko'));
    tabEn.addEventListener('click', () => switchCriteriaTab('en'));
    btnCopyCriteria.addEventListener('click', copyCriteria);
    btnDownloadCriteria.addEventListener('click', downloadCriteria);
  }

  function handleFileSelect(e) {
    if (e.target.files && e.target.files.length > 0) {
      uploadDicomFile(e.target.files[0]);
    }
  }

  // Upload and Parse DICOM
  async function uploadDicomFile(file) {
    showToast(`DICOM 파일 파싱 중: ${file.name}...`);
    sysStatusText.textContent = `파싱 중: ${file.name}...`;

    const formData = new FormData();
    formData.append('file', file);

    try {
      const res = await fetch('/api/dexa/parse', {
        method: 'POST',
        body: formData
      });
      if (!res.ok) {
        const err = await res.json();
        throw new Error(err.error || '파싱에 실패했습니다.');
      }
      const data = await res.json();
      currentScanData = data.scanData;
      currentDiagnosis = data.initialDiagnosis;

      // Populate Patient Info & Inputs
      populatePatientBanner(currentScanData);
      populateClinicalInputs(currentScanData.patient);
      renderSpineCards(currentScanData.lumbarSpine);
      renderFemurTable(currentScanData.femur);
      updateDiagnosisView(currentDiagnosis);

      dropZone.style.display = 'none';
      btnCopyReport.disabled = false;
      btnSaveEmr.disabled = false;
      sysStatusText.textContent = `파싱 완료: ${file.name}`;
      showToast(`검사지 로드 완료: ${currentScanData.patient.name || '환자'}`);
    } catch (err) {
      console.error(err);
      alert(`오류: ${err.message}`);
      sysStatusText.textContent = `파싱 실패: ${err.message}`;
    }
  }

  function populatePatientBanner(scanData) {
    const p = scanData.patient || {};
    const e = scanData.exam || {};

    metaPatientName.textContent = p.name || '-';
    metaPatientId.textContent = p.patientId ? maskPatientId(p.patientId) : '-';
    metaSexAge.textContent = `${p.sex || '-'} / ${p.ageYears ? p.ageYears.toFixed(1) + '세' : '-'}`;
    metaBody.textContent = `${p.heightCm ? p.heightCm.toFixed(1) + 'cm' : '-'} / ${p.weightKg ? p.weightKg.toFixed(1) + 'kg' : '-'}`;
    metaExamDate.textContent = e.examDate || '-';
    metaEquipment.textContent = `${e.equipmentModel || '-'} (${e.hospitalName || '-'})`;
  }

  function maskPatientId(id) {
    if (!id) return '-';
    if (id.length >= 8 && id.includes('-')) {
      const parts = id.split('-');
      return `${parts[0]}-*******`;
    }
    return id;
  }

  function populateClinicalInputs(patient) {
    if (!patient) return;
    if (patient.postmenopausal === true) selPostmenopausal.value = 'true';
    else if (patient.postmenopausal === false) selPostmenopausal.value = 'false';
    else selPostmenopausal.value = '';

    chkOophorectomy.checked = !!patient.bilateralOophorectomy;
    chkFracture.checked = !!patient.fractureHistory;
    chkHrt.checked = !!patient.onHrt;
  }

  // Render AP Spine L1-L4 Cards
  function renderSpineCards(spineData) {
    spineContainer.innerHTML = '';
    if (!spineData || !spineData.vertebraScores) {
      spineContainer.innerHTML = '<div class="empty-hint">요추 데이터가 없습니다.</div>';
      return;
    }

    const levels = ['L1', 'L2', 'L3', 'L4'];
    levels.forEach(lvl => {
      const score = spineData.vertebraScores[lvl];
      const card = document.createElement('div');
      card.className = 'vertebra-card';
      card.id = `card_${lvl}`;

      const bmdStr = (score && score.bmd != null) ? score.bmd.toFixed(3) : '-';
      const tStr = (score && score.tScore != null) ? score.tScore.toFixed(1) : '-';
      const zStr = (score && score.zScore != null) ? score.zScore.toFixed(1) : '-';

      card.innerHTML = `
        <div class="v-label">${lvl}</div>
        <div class="v-scores">BMD <b>${bmdStr}</b> | T <b>${tStr}</b> | Z <b>${zStr}</b></div>
        <label class="v-checkbox">
          <input type="checkbox" id="chkExcl_${lvl}"> 배제
        </label>
        <select id="selReason_${lvl}" class="form-select" disabled>
          ${EXCLUSION_REASONS.map(r => `<option value="${r.code}">${r.label}</option>`).join('')}
        </select>
        <input type="text" id="txtDetail_${lvl}" class="form-input" placeholder="배제 상세 사유 (필수)" disabled>
      `;

      spineContainer.appendChild(card);

      // Event handlers for exclusions
      const chk = card.querySelector(`#chkExcl_${lvl}`);
      const sel = card.querySelector(`#selReason_${lvl}`);
      const txt = card.querySelector(`#txtDetail_${lvl}`);

      chk.addEventListener('change', () => {
        sel.disabled = !chk.checked;
        txt.disabled = !chk.checked;
        card.classList.toggle('excluded', chk.checked);
        triggerLiveReinterpretation();
      });

      sel.addEventListener('change', triggerLiveReinterpretation);
      txt.addEventListener('input', debounce(triggerLiveReinterpretation, 300));
    });
  }

  // Render Femur Table
  function renderFemurTable(femurData) {
    femurTableBody.innerHTML = '';
    if (!femurData) {
      femurTableBody.innerHTML = '<tr><td colspan="5" class="empty-hint">대퇴골 데이터가 없습니다.</td></tr>';
      return;
    }

    const regions = [
      { key: 'neck', label: 'Femur Neck', std: true },
      { key: 'total', label: 'Femur Total', std: true },
      { key: 'wards', label: "Ward's Triangle", std: false },
      { key: 'troch', label: 'Trochanter', std: false },
      { key: 'shaft', label: 'Shaft', std: false }
    ];

    regions.forEach(r => {
      const score = femurData[r.key];
      const tr = document.createElement('tr');
      if (r.std) tr.classList.add('standard-diagnostic');

      const bmd = (score && score.bmd != null) ? score.bmd.toFixed(3) : '-';
      const t = (score && score.tScore != null) ? score.tScore.toFixed(1) : '-';
      const z = (score && score.zScore != null) ? score.zScore.toFixed(1) : '-';
      const statusText = r.std ? '✅ 공식 진단 부위 (심평원 급여)' : '⚠️ 참고 부위 (단독 진단 불인정)';

      tr.innerHTML = `
        <td><b>${r.label}</b></td>
        <td>${bmd}</td>
        <td><b>${t}</b></td>
        <td>${z}</td>
        <td style="font-size:11.5px; color:${r.std ? '#276749' : '#c05621'};">${statusText}</td>
      `;
      femurTableBody.appendChild(tr);
    });
  }

  // Trigger Live Re-interpretation
  async function triggerLiveReinterpretation() {
    if (!currentScanData) return;

    // Synchronize clinical inputs to currentScanData.patient
    const patient = currentScanData.patient || {};
    if (selPostmenopausal.value === 'true') patient.postmenopausal = true;
    else if (selPostmenopausal.value === 'false') patient.postmenopausal = false;
    else patient.postmenopausal = null;

    patient.bilateralOophorectomy = chkOophorectomy.checked;
    patient.fractureHistory = chkFracture.checked;
    patient.onHrt = chkHrt.checked;

    // Collect clinical flags
    const clinicalFlags = [];
    ['L1', 'L2', 'L3', 'L4'].forEach(lvl => {
      const chk = document.getElementById(`chkExcl_${lvl}`);
      if (chk && chk.checked) {
        const reason = document.getElementById(`selReason_${lvl}`).value;
        const detail = document.getElementById(`txtDetail_${lvl}`).value.trim();
        clinicalFlags.push({
          vertebra: lvl,
          reason: reason,
          detail: detail,
          excluded: true
        });
      }
    });

    const payload = {
      scanData: currentScanData,
      clinicalFlags: clinicalFlags,
      lastDenosumabDate: inputLastDenosumab.value || null,
      priorDxaDate: null,
      evaluationDate: new Date().toISOString().split('T')[0]
    };

    try {
      const res = await fetch('/api/dexa/interpret', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload)
      });
      if (!res.ok) throw new Error('판독 갱신 실패');
      currentDiagnosis = await res.json();
      updateDiagnosisView(currentDiagnosis);
    } catch (err) {
      console.error(err);
    }
  }

  // Update Diagnosis View
  function updateDiagnosisView(diag) {
    if (!diag) return;

    // 1. WHO Badge
    const who = diag.whoClassification || 'NORMAL';
    cardWho.className = 'badge-card';
    if (who.includes('OSTEOPOROSIS')) {
      cardWho.classList.add('badge-who-osteoporosis');
      valWhoClassification.textContent = '골다공증 (Osteoporosis)';
    } else if (who.includes('OSTEOPENIA')) {
      cardWho.classList.add('badge-who-osteopenia');
      valWhoClassification.textContent = '골감소증 (Osteopenia)';
    } else {
      cardWho.classList.add('badge-who-normal');
      valWhoClassification.textContent = '정상 (Normal)';
    }
    valWorstScoreDetail.textContent = `Worst T: ${diag.worstTScore != null ? diag.worstTScore.toFixed(1) : '-'} (${diag.worstRegion || '-'})`;

    // 2. Reimbursement Badge
    cardReimbursement.className = 'badge-card';
    if (diag.hiraReimbursementEligible) {
      cardReimbursement.classList.add('badge-hira-eligible');
      valReimbursement.textContent = '✅ 급여 인정 (Eligible)';
      valReimbursementSub.textContent = `기준 충족: T ${diag.worstTScore} ≤ -2.5`;
    } else {
      cardReimbursement.classList.add('badge-hira-ineligible');
      valReimbursement.textContent = '❌ 비급여 / 전액본인부담';
      valReimbursementSub.textContent = '기준 미충족: T > -2.5';
    }

    // 3. Spine Summary (Notice 2025-132)
    const lumbar = diag.lumbarEvaluation || {};
    if (lumbar.spineUsable && lumbar.selectedScore) {
      const scope = lumbar.evaluatedScope || 'L1-L4';
      const meanT = (lumbar.meanTScore != null) ? lumbar.meanTScore.toFixed(1) : (lumbar.selectedScore.tScore ? lumbar.selectedScore.tScore.toFixed(1) : '-');
      valSpineSummary.textContent = `${scope} 평균 T: ${meanT}`;
      if (lumbar.referenceCompositeScore && lumbar.referenceCompositeScore.tScore != null) {
        valSpineCompositeRef.textContent = `[장비 ${lumbar.selectedCombination || scope}: T ${lumbar.referenceCompositeScore.tScore.toFixed(1)}]`;
      } else {
        valSpineCompositeRef.textContent = `[장비 복합행 없음: 고시 평균 적용]`;
      }
    } else {
      valSpineSummary.textContent = '[청구/판정 불가]';
      valSpineCompositeRef.textContent = '최소 2부위 적합 분절 미달';
    }

    // 4. Audit Alerts & Warnings
    auditAlertList.innerHTML = '';
    const warnings = [];
    if (lumbar.warnings) warnings.push(...lumbar.warnings);
    if (diag.auditCheckpoints) warnings.push(...diag.auditCheckpoints);
    if (diag.femurEvaluation && diag.femurEvaluation.warnings) warnings.push(...diag.femurEvaluation.warnings);

    if (warnings.length > 0) {
      auditAlertBox.style.display = 'block';
      warnings.forEach(w => {
        const li = document.createElement('li');
        li.textContent = w;
        auditAlertList.appendChild(li);
      });
    } else {
      auditAlertBox.style.display = 'none';
    }

    // 5. Clinical Summary
    clinicalSummaryList.innerHTML = '';
    const points = diag.clinicalSummaryPoints || [];
    if (points.length === 0) {
      clinicalSummaryList.innerHTML = '<li class="empty-hint">임상 소견이 없습니다.</li>';
    } else {
      points.forEach(p => {
        const li = document.createElement('li');
        li.textContent = p;
        clinicalSummaryList.appendChild(li);
      });
    }

    // 6. Draft Report Textarea
    draftReportText.value = diag.draftReportText || '';
  }

  // Copy Draft Report to Clipboard
  function copyDraftReport() {
    if (!draftReportText.value) return;
    navigator.clipboard.writeText(draftReportText.value).then(() => {
      showToast('골밀도 판독 소견서가 클립보드에 복사되었습니다.');
    }).catch(err => {
      console.error(err);
      draftReportText.select();
      document.execCommand('copy');
      showToast('소견서를 복사했습니다.');
    });
  }

  // Save to EMR
  async function saveToEmr() {
    if (!currentScanData || !currentDiagnosis) return;
    showToast('EMR 저장 중...');

    try {
      const res = await fetch('/api/dexa/save', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({
          scanData: currentScanData,
          diagnosis: currentDiagnosis
        })
      });
      const data = await res.json();
      if (data.success) {
        showToast(data.message || 'EMR 저장이 완료되었습니다.');
        sysStatusText.textContent = `EMR 저장 완료 (검사 ID: ${data.examId})`;
      } else {
        alert(`저장 실패: ${data.message}`);
      }
    } catch (err) {
      console.error(err);
      alert(`저장 오류: ${err.message}`);
    }
  }

  // Criteria Modal Functions
  async function openCriteriaModal() {
    criteriaModal.style.display = 'flex';
    await loadCriteriaText(currentCriteriaLang);
  }

  async function switchCriteriaTab(lang) {
    currentCriteriaLang = lang;
    tabKo.classList.toggle('active', lang === 'ko');
    tabEn.classList.toggle('active', lang === 'en');
    await loadCriteriaText(lang);
  }

  async function loadCriteriaText(lang) {
    criteriaContent.value = '문서 로딩 중...';
    try {
      const res = await fetch(`/api/dexa/criteria?lang=${lang}`);
      if (!res.ok) throw new Error('문서를 불러올 수 없습니다.');
      const text = await res.text();
      criteriaContent.value = text;
    } catch (err) {
      criteriaContent.value = `오류: ${err.message}`;
    }
  }

  function copyCriteria() {
    navigator.clipboard.writeText(criteriaContent.value).then(() => {
      showToast('판독 기준 전문이 클립보드에 복사되었습니다.');
    });
  }

  function downloadCriteria() {
    const blob = new Blob([criteriaContent.value], { type: 'text/plain;charset=utf-8' });
    const a = document.createElement('a');
    a.href = URL.createObjectURL(blob);
    a.download = `GDSEMR-DEXA-판독기준_${currentCriteriaLang.toUpperCase()}.txt`;
    a.click();
    URL.revokeObjectURL(a.href);
    showToast('판독 기준 텍스트 파일이 다운로드되었습니다.');
  }

  // Toast Helper
  function showToast(message) {
    toastNotification.textContent = message;
    toastNotification.style.display = 'block';
    setTimeout(() => {
      toastNotification.style.display = 'none';
    }, 2500);
  }

  // Debounce helper
  function debounce(func, wait) {
    let timeout;
    return function(...args) {
      clearTimeout(timeout);
      timeout = setTimeout(() => func.apply(this, args), wait);
    };
  }

  // Run Init on DOM Ready
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }
})();
