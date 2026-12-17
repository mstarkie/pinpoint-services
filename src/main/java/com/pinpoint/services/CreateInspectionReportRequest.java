package com.pinpoint.services;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateInspectionReportRequest(
        @Valid @NotNull SelectedMarker marker,
        @NotBlank @Size(max = 200) String reportTitle,
        @NotBlank @Size(max = 100) String templateId) { }
