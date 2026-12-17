package com.pinpoint.services;

import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "pinpoint.services.provider", havingValue = "stub", matchIfMissing = true)
public class StubEmailService implements EmailService {
    private static final Logger log = LoggerFactory.getLogger(StubEmailService.class);

    @Override
    public EmailReceipt emailInspectionReport(InspectionReport report, EmailInspectionReportRequest request,
            UploadedReport upload) {
        var receipt = new EmailReceipt(UUID.randomUUID(), report.reportId(), request.recipients(), request.subject(),
                upload == null ? EmailReceipt.DeliveryMode.Attachment : EmailReceipt.DeliveryMode.Link,
                upload == null ? null : upload.uploadId(), upload == null ? null : upload.url(), Instant.now(), true);
        log.info("SIMULATED emailInspectionReport reportId={} messageId={} recipientCount={} deliveryMode={}",
                report.reportId(), receipt.messageId(), receipt.recipients().size(), receipt.deliveryMode());
        return receipt;
    }
}
