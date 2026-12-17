package com.pinpoint.services;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UploadInspectionReportRequest(
        @NotBlank @Size(max = 200) String destinationId,
        @NotBlank @Size(max = 200) String fileName) { }
