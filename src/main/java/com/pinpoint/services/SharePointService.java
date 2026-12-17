package com.pinpoint.services;

/** Replace this adapter to upload an existing report through an enterprise API. */
public interface SharePointService {
    UploadedReport uploadInspectionReport(InspectionReport report, UploadInspectionReportRequest request);
}
