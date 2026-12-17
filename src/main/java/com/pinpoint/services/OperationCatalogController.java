package com.pinpoint.services;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Discovery metadata only; reading the catalog never executes an operation. */
@RestController
public class OperationCatalogController {
    @GetMapping("/api/v1/operations")
    public List<OperationDefinition> operations() {
        return List.of(
                new OperationDefinition("createInspectionReport", "Create a report from the selected marker snapshot.",
                        List.of("create inspection report"), "POST", "/api/v1/inspection-reports",
                        List.of("marker", "reportTitle", "templateId"), List.of()),
                new OperationDefinition("uploadInspectionReport", "Upload an existing inspection report to a destination.",
                        List.of("upload inspection report"), "POST", "/api/v1/inspection-reports/{reportId}/uploads",
                        List.of("reportId", "destinationId", "fileName"), List.of()),
                new OperationDefinition("emailInspectionReport", "Email an existing report as an attachment or an uploaded link.",
                        List.of("mail inspection report", "email inspection report"), "POST",
                        "/api/v1/inspection-reports/{reportId}/emails",
                        List.of("reportId", "recipients", "subject", "message"), List.of("uploadId")));
    }

    public record OperationDefinition(String name, String description, List<String> voiceCommands,
            String method, String path, List<String> requiredArguments, List<String> optionalArguments) { }
}
