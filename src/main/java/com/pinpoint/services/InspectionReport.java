package com.pinpoint.services;

import java.time.Instant;
import java.util.UUID;

public record InspectionReport(UUID reportId, SelectedMarker marker, String reportTitle,
        String templateId, Instant createdAt, boolean simulated) { }
