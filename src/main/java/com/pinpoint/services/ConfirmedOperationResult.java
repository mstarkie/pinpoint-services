package com.pinpoint.services;

import java.util.UUID;

public record ConfirmedOperationResult(UUID proposalId, StoredOperationProposal.Operation operation,
        UUID markerId, boolean simulated, Object result) { }
