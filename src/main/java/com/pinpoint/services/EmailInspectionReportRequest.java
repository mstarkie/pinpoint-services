package com.pinpoint.services;

import java.util.List;
import java.util.UUID;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

/** Omitting uploadId simulates an attachment; supplying it simulates a link to that upload. */
public record EmailInspectionReportRequest(
        @NotEmpty @Size(max = 20) List<@NotBlank @Email @Size(max = 254) String> recipients,
        @NotBlank @Size(max = 200) String subject,
        @NotBlank @Size(max = 10000) String message,
        UUID uploadId) {

    public EmailInspectionReportRequest {
        if (recipients != null) recipients = List.copyOf(recipients);
    }
}
