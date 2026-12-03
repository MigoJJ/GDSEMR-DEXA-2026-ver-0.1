package com.gdsemr.dexa.web.dto;

import com.gdsemr.dexa.core.model.DxaScanData;
import com.gdsemr.dexa.core.model.LumbarClinicalFlag;

import java.time.LocalDate;
import java.util.List;

public record InterpretRequest(
        DxaScanData scanData,
        List<LumbarClinicalFlag> clinicalFlags,
        LocalDate lastDenosumabDate,
        LocalDate priorDxaDate,
        LocalDate evaluationDate
) {}
