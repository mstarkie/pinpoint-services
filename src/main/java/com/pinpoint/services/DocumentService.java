package com.pinpoint.services;

/** Replace this adapter to connect report creation to an enterprise document API. */
public interface DocumentService {
    InspectionReport createInspectionReport(CreateInspectionReportRequest request);
}
