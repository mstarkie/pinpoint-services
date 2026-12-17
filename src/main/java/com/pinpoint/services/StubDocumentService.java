package com.pinpoint.services;

import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "pinpoint.services.provider", havingValue = "stub", matchIfMissing = true)
public class StubDocumentService implements DocumentService {
    private static final Logger log = LoggerFactory.getLogger(StubDocumentService.class);

    @Override
    public InspectionReport createInspectionReport(CreateInspectionReportRequest request) {
        var report = new InspectionReport(UUID.randomUUID(), request.marker(), request.reportTitle(),
                request.templateId(), Instant.now(), true);
        log.info("SIMULATED createInspectionReport reportId={} markerId={}", report.reportId(), request.marker().markerId());
        return report;
    }
}
