package com.pinpoint.services;

import java.net.URI;
import java.time.Instant;
import java.util.UUID;

public record UploadedReport(UUID uploadId, UUID reportId, String destinationId, String fileName,
        URI url, Instant uploadedAt, boolean simulated) { }
