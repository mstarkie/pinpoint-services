package com.pinpoint.services;

import java.util.UUID;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/operation-proposals")
public class OperationConfirmationController {
    private final ConfirmedOperationService operations;
    public OperationConfirmationController(ConfirmedOperationService operations) { this.operations = operations; }
    @PostMapping("/{id}/confirm")
    public ConfirmedOperationResult confirm(@PathVariable("id") UUID id, @Valid @RequestBody Confirmation request) {
        return operations.confirm(id, Boolean.TRUE.equals(request.confirmed()));
    }
    public record Confirmation(@NotNull @AssertTrue Boolean confirmed) { }
}
