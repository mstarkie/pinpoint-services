package com.pinpoint.services;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/inspection-reports")
public class InspectionReportController {
	private static final Logger log = LoggerFactory.getLogger(InspectionReportController.class);
	private final InspectionReportOperations operations;

	public InspectionReportController(InspectionReportOperations operations) {
		this.operations = operations;
	}

	@PostMapping
	public InspectionReport createInspectionReport(
			@RequestHeader(name = "Idempotency-Key", required = false) String key,
			@Valid @RequestBody CreateInspectionReportRequest request) {
		log.info("Ops create inspection report request received. key=" + key + ", request=" + request);
		InspectionReport ir = operations.createInspectionReport(key, request);
		log.info("Ops inspection report: " + ir);
		return ir;
	}

	@GetMapping("/{reportId}")
	public InspectionReport getReport(@PathVariable("reportId") UUID reportId) {
		return operations.getReport(reportId);
	}

	@PostMapping("/{reportId}/uploads")
	public UploadedReport uploadInspectionReport(@PathVariable("reportId") UUID reportId,
			@RequestHeader(name = "Idempotency-Key", required = false) String key,
			@Valid @RequestBody UploadInspectionReportRequest request) {
		return operations.uploadInspectionReport(reportId, key, request);
	}

	@PostMapping("/{reportId}/emails")
	public EmailReceipt emailInspectionReport(@PathVariable("reportId") UUID reportId,
			@RequestHeader(name = "Idempotency-Key", required = false) String key,
			@Valid @RequestBody EmailInspectionReportRequest request) {
		return operations.emailInspectionReport(reportId, key, request);
	}
}
