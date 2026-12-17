package com.pinpoint.services;

import java.net.URI;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "pinpoint.services.provider", havingValue = "stub", matchIfMissing = true)
public class StubSharePointService implements SharePointService {
    private static final Logger log = LoggerFactory.getLogger(StubSharePointService.class);

    @Override
    public UploadedReport uploadInspectionReport(InspectionReport report, UploadInspectionReportRequest request) {
        var uploadId = UUID.randomUUID();
        var upload = new UploadedReport(uploadId, report.reportId(), request.destinationId(), request.fileName(),
                URI.create("https://pinpoint-stub.invalid/reports/" + report.reportId() + "/uploads/" + uploadId),
                Instant.now(), true);
        log.info("SIMULATED uploadInspectionReport reportId={} uploadId={}", report.reportId(), uploadId);
        return upload;
    }
}
