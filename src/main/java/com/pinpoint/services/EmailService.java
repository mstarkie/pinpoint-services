package com.pinpoint.services;

/** Replace this adapter to submit report email through an enterprise API. */
public interface EmailService {
    EmailReceipt emailInspectionReport(InspectionReport report,
            EmailInspectionReportRequest request, UploadedReport upload);
}
