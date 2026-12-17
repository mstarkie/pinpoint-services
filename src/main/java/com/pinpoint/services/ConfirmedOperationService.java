package com.pinpoint.services;

import java.time.Instant;
import java.util.UUID;
import jakarta.validation.Validator;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class ConfirmedOperationService {
    private final OperationProposalClient proposals;
    private final InspectionReportOperations operations;
    private final IdempotencyRegistry idempotency;
    private final Validator validator;

    public ConfirmedOperationService(OperationProposalClient proposals, InspectionReportOperations operations,
            IdempotencyRegistry idempotency, Validator validator) {
        this.proposals = proposals;
        this.operations = operations;
        this.idempotency = idempotency;
        this.validator = validator;
    }

    public ConfirmedOperationResult confirm(UUID id, boolean confirmed) {
        if (!confirmed) throw new OperationException(HttpStatus.BAD_REQUEST, "Explicit confirmation is required. Nothing was executed.");
        return idempotency.execute("confirmOperationProposal", id.toString(), Boolean.TRUE, () -> execute(id));
    }

    private ConfirmedOperationResult execute(UUID id) {
        var proposal = proposals.get(id);
        validate(proposal);
        if (!proposal.expiresAt().isAfter(Instant.now()))
            throw new OperationException(HttpStatus.GONE, "The proposal expired. Request a new proposal.");
        if (proposal.operation() != StoredOperationProposal.Operation.createInspectionReport) {
            if (proposal.reportId() == null)
                throw new OperationException(HttpStatus.BAD_REQUEST, "This proposal has no report to operate on.");
            var report = operations.getReport(proposal.reportId());
            if (!report.marker().equals(proposal.marker()))
                throw new OperationException(HttpStatus.CONFLICT, "The report does not match the proposed marker snapshot. Create a new report.");
        }
        var args = proposal.arguments();
        Object result;
        boolean simulated;
        switch (proposal.operation()) {
            case createInspectionReport -> {
                if (proposal.reportId() != null || proposal.uploadId() != null) invalid();
                var request = new CreateInspectionReportRequest(proposal.marker(), args.reportTitle(), args.templateId());
                validate(request);
                var report = operations.createInspectionReport(id.toString(), request);
                result = report;
                simulated = report.simulated();
            }
            case uploadInspectionReport -> {
                if (proposal.uploadId() != null) invalid();
                var request = new UploadInspectionReportRequest(args.destinationId(), args.fileName());
                validate(request);
                var upload = operations.uploadInspectionReport(proposal.reportId(), id.toString(), request);
                result = upload;
                simulated = upload.simulated();
            }
            case emailInspectionReport -> {
                if (args.recipients() == null || args.recipients().stream().anyMatch(java.util.Objects::isNull)) invalid();
                var request = new EmailInspectionReportRequest(args.recipients(), args.subject(), args.message(), proposal.uploadId());
                validate(request);
                var email = operations.emailInspectionReport(proposal.reportId(), id.toString(), request);
                result = email;
                simulated = email.simulated();
            }
            default -> throw new OperationException(HttpStatus.BAD_REQUEST, "Unsupported operation.");
        }
        return new ConfirmedOperationResult(id, proposal.operation(), proposal.marker().markerId(), simulated, result);
    }

    private void validate(Object value) { if (!validator.validate(value).isEmpty()) invalid(); }
    private void invalid() { throw new OperationException(HttpStatus.BAD_GATEWAY, "The stored proposal contains invalid operation arguments. Nothing was executed."); }
}
