package com.pinpoint.services;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class InspectionReportOperations {
    private final DocumentService documents;
    private final SharePointService sharePoint;
    private final EmailService email;
    private final IdempotencyRegistry idempotency;
    private final Map<UUID, InspectionReport> reports = new ConcurrentHashMap<>();
    private final Map<UUID, UploadedReport> uploads = new ConcurrentHashMap<>();

    public InspectionReportOperations(DocumentService documents, SharePointService sharePoint,
            EmailService email, IdempotencyRegistry idempotency) {
        this.documents = documents;
        this.sharePoint = sharePoint;
        this.email = email;
        this.idempotency = idempotency;
    }

    public InspectionReport createInspectionReport(String key, CreateInspectionReportRequest request) {
        return idempotency.execute("createInspectionReport", key, request, () -> {
            var report = documents.createInspectionReport(request);
            reports.put(report.reportId(), report);
            return report;
        });
    }

    public InspectionReport getReport(UUID reportId) {
        var report = reports.get(reportId);
        if (report == null) throw new OperationException(HttpStatus.NOT_FOUND, "Inspection report was not found.");
        return report;
    }

    public UploadedReport uploadInspectionReport(UUID reportId, String key, UploadInspectionReportRequest request) {
        var report = getReport(reportId);
        return idempotency.execute("uploadInspectionReport", key, new TargetedArguments(reportId, request), () -> {
            var upload = sharePoint.uploadInspectionReport(report, request);
            uploads.put(upload.uploadId(), upload);
            return upload;
        });
    }

    public EmailReceipt emailInspectionReport(UUID reportId, String key, EmailInspectionReportRequest request) {
        var report = getReport(reportId);
        UploadedReport upload = null;
        if (request.uploadId() != null) {
            upload = uploads.get(request.uploadId());
            if (upload == null) throw new OperationException(HttpStatus.NOT_FOUND, "Report upload was not found.");
            if (!upload.reportId().equals(reportId)) {
                throw new OperationException(HttpStatus.CONFLICT, "The upload belongs to a different inspection report.");
            }
        }
        var selectedUpload = upload;
        return idempotency.execute("emailInspectionReport", key, new TargetedArguments(reportId, request),
                () -> email.emailInspectionReport(report, request, selectedUpload));
    }

    private record TargetedArguments(UUID reportId, Object arguments) { }
}
