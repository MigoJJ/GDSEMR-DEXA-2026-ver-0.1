package com.gdsemr.dexa.web.dto;

public record SaveEmrResponse(
        boolean success,
        Long examId,
        String message
) {}
