package com.pinpoint.services;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record EmailReceipt(UUID messageId, UUID reportId, List<String> recipients, String subject,
        DeliveryMode deliveryMode, UUID uploadId, URI reportUrl, Instant submittedAt, boolean simulated) {
    public enum DeliveryMode { Attachment, Link }

    public EmailReceipt { recipients = List.copyOf(recipients); }
}
