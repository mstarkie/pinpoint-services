package com.pinpoint.services;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

/** Provider-independent contract obtained from the trusted proposal service, never from the confirming client. */
public record StoredOperationProposal(@NotNull UUID proposalId, @NotNull Operation operation,
        @Valid @NotNull SelectedMarker marker, UUID reportId, UUID uploadId,
        @NotNull Arguments arguments, @NotNull Instant createdAt, @NotNull Instant expiresAt) {
    public enum Operation { createInspectionReport, uploadInspectionReport, emailInspectionReport }
    public record Arguments(String reportTitle, String templateId, String destinationId, String fileName,
            List<String> recipients, String subject, String message) { }
}
