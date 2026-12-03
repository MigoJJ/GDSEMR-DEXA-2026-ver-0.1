package com.gdsemr.dexa.web.dto;

import com.gdsemr.dexa.core.model.DxaScanData;
import com.gdsemr.dexa.core.model.OverallDxaDiagnosis;

public record SaveEmrRequest(
        DxaScanData scanData,
        OverallDxaDiagnosis diagnosis
) {}
