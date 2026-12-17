package com.pinpoint.services;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import static org.assertj.core.api.Assertions.assertThat;

/** Real HTTP tests against the application and local adapters; no enterprise services are needed. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class InspectionReportApiTest {
    @LocalServerPort private int port;
    private final HttpClient client = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void createsSelectedMarkerSnapshotThenUploadsAndEmailsItsLink() throws Exception {
        String body = createBody("Original observation");
        var created = post("/api/v1/inspection-reports", key(), body);
        assertThat(created.statusCode()).isEqualTo(200);
        var report = json.readTree(created.body());
        assertThat(report.path("simulated").asBoolean()).isTrue();
        assertThat(report.path("marker").path("notes").asString()).isEqualTo("Original observation");
        String reportId = report.path("reportId").asString();
        assertThat(get("/api/v1/inspection-reports/" + reportId).body()).isEqualTo(created.body());

        var uploaded = upload(reportId, key());
        assertThat(uploaded.statusCode()).isEqualTo(200);
        var upload = json.readTree(uploaded.body());
        assertThat(upload.path("reportId").asString()).isEqualTo(reportId);
        assertThat(upload.path("url").asString()).startsWith("https://pinpoint-stub.invalid/");
        assertThat(upload.path("simulated").asBoolean()).isTrue();

        var emailed = post(reportPath(reportId) + "/emails", key(), emailBody(upload.path("uploadId").asString()));
        assertThat(emailed.statusCode()).isEqualTo(200);
        var email = json.readTree(emailed.body());
        assertThat(email.path("deliveryMode").asString()).isEqualTo("Link");
        assertThat(email.path("reportUrl").asString()).isEqualTo(upload.path("url").asString());
        assertThat(email.path("simulated").asBoolean()).isTrue();
    }

    @Test
    void emailsAnAttachmentWithoutRequiringAnUpload() throws Exception {
        String reportId = createReport();
        var result = post(reportPath(reportId) + "/emails", key(), emailBody(null));
        assertThat(result.statusCode()).isEqualTo(200);
        var receipt = json.readTree(result.body());
        assertThat(receipt.path("deliveryMode").asString()).isEqualTo("Attachment");
        assertThat(receipt.path("reportUrl").isNull()).isTrue();
        assertThat(receipt.path("recipients").get(0).asString()).isEqualTo("reviewer@example.com");
    }

    @Test
    void replaysCreateUploadAndEmailWithoutCreatingNewResults() throws Exception {
        String requestKey = key();
        String body = createBody("Retry me");
        var first = post("/api/v1/inspection-reports", requestKey, body);
        assertThat(post("/api/v1/inspection-reports", requestKey, body).body()).isEqualTo(first.body());
        String reportId = json.readTree(first.body()).path("reportId").asString();
        var upload = upload(reportId, requestKey);
        assertThat(upload(reportId, requestKey).body()).isEqualTo(upload.body());
        var email = post(reportPath(reportId) + "/emails", requestKey, emailBody(null));
        assertThat(post(reportPath(reportId) + "/emails", requestKey, emailBody(null)).body()).isEqualTo(email.body());
    }

    @Test
    void rejectsReusingAKeyForChangedArgumentsOrAnotherReport() throws Exception {
        String requestKey = key();
        String body = createBody("Original");
        assertThat(post("/api/v1/inspection-reports", requestKey, body).statusCode()).isEqualTo(200);
        assertThat(post("/api/v1/inspection-reports", requestKey, body.replace("Original", "Changed")).statusCode())
                .isEqualTo(409);
        String first = createReport();
        String second = createReport();
        String uploadKey = key();
        assertThat(upload(first, uploadKey).statusCode()).isEqualTo(200);
        assertThat(upload(second, uploadKey).statusCode()).isEqualTo(409);
    }

    @Test
    void protectsAgainstConcurrentDuplicateRequests() throws Exception {
        String requestKey = key();
        String body = createBody("Concurrent request");
        var first = client.sendAsync(request("/api/v1/inspection-reports", requestKey, body), HttpResponse.BodyHandlers.ofString());
        var second = client.sendAsync(request("/api/v1/inspection-reports", requestKey, body), HttpResponse.BodyHandlers.ofString());
        CompletableFuture.allOf(first, second).join();
        assertThat(first.join().statusCode()).isEqualTo(200);
        assertThat(second.join().body()).isEqualTo(first.join().body());
    }

    @Test
    void rejectsMissingKeysMalformedJsonAndInvalidMarkerFields() throws Exception {
        String body = createBody("Valid notes");
        assertThat(post("/api/v1/inspection-reports", null, body).statusCode()).isEqualTo(400);
        assertThat(post("/api/v1/inspection-reports", "x".repeat(129), body).statusCode()).isEqualTo(400);
        assertThat(post("/api/v1/inspection-reports", key(), "{").statusCode()).isEqualTo(400);
        var invalid = post("/api/v1/inspection-reports", key(), body.replace("Valid notes", "   "));
        assertThat(invalid.statusCode()).isEqualTo(400);
        assertThat(invalid.body()).contains("marker.notes");
        assertThat(post("/api/v1/inspection-reports", key(), body.replace("Medium", "Urgent")).statusCode()).isEqualTo(400);
    }

    @Test
    void validatesEmailAddressesAndUploadArguments() throws Exception {
        String reportId = createReport();
        assertThat(post(reportPath(reportId) + "/emails", key(), emailBody(null).replace("reviewer@example.com", "not-an-email"))
                .statusCode()).isEqualTo(400);
        assertThat(post(reportPath(reportId) + "/uploads", key(), "{\"destinationId\":\"\",\"fileName\":\"report.docx\"}")
                .statusCode()).isEqualTo(400);
    }

    @Test
    void returnsProblemDetailsForUnknownReportsAndInvalidIds() throws Exception {
        var missing = upload(UUID.randomUUID().toString(), key());
        assertThat(missing.statusCode()).isEqualTo(404);
        assertThat(missing.headers().firstValue("Content-Type").orElse("")).contains("application/problem+json");
        assertThat(get(reportPath("not-a-uuid")).statusCode()).isEqualTo(400);
    }

    @Test
    void rejectsMissingUploadsAndUploadsBelongingToAnotherReport() throws Exception {
        String first = createReport();
        String second = createReport();
        String uploadId = json.readTree(upload(first, key()).body()).path("uploadId").asString();
        assertThat(post(reportPath(second) + "/emails", key(), emailBody(uploadId)).statusCode()).isEqualTo(409);
        assertThat(post(reportPath(first) + "/emails", key(), emailBody(UUID.randomUUID().toString())).statusCode()).isEqualTo(404);
    }

    @Test
    void listsTheThreeOperationsAndTheirVoicePhrases() throws Exception {
        var response = get("/api/v1/operations");
        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode catalog = json.readTree(response.body());
        assertThat(catalog.size()).isEqualTo(3);
        assertThat(response.body()).contains("createInspectionReport", "uploadInspectionReport", "emailInspectionReport",
                "create inspection report", "upload inspection report", "mail inspection report");
    }

    private String createBody(String notes) {
        return json.writeValueAsString(Map.of(
                "marker", Map.of("markerId", UUID.randomUUID(), "title", "Loose bracket", "severity", "Medium",
                        "status", "Open", "notes", notes),
                "reportTitle", "Bracket inspection", "templateId", "inspection-standard"));
    }

    private String emailBody(String uploadId) {
        var body = new java.util.HashMap<String, Object>();
        body.put("recipients", java.util.List.of("reviewer@example.com"));
        body.put("subject", "Inspection report for review");
        body.put("message", "Please review the selected-marker inspection report.");
        if (uploadId != null) body.put("uploadId", uploadId);
        return json.writeValueAsString(body);
    }

    private String createReport() throws Exception {
        var response = post("/api/v1/inspection-reports", key(), createBody("One fastener appears loose."));
        assertThat(response.statusCode()).isEqualTo(200);
        return json.readTree(response.body()).path("reportId").asString();
    }

    private HttpResponse<String> upload(String reportId, String requestKey) throws Exception {
        return post(reportPath(reportId) + "/uploads", requestKey,
                "{\"destinationId\":\"inspection-reports\",\"fileName\":\"bracket-inspection.docx\"}");
    }

    private String key() { return UUID.randomUUID().toString(); }
    private String reportPath(String reportId) { return "/api/v1/inspection-reports/" + reportId; }

    private HttpRequest request(String path, String requestKey, String body) {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
                .header("Content-Type", "application/json");
        if (requestKey != null) builder.header("Idempotency-Key", requestKey);
        return builder.POST(HttpRequest.BodyPublishers.ofString(body)).build();
    }

    private HttpResponse<String> post(String path, String requestKey, String body) throws Exception {
        return client.send(request(path, requestKey, body), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> get(String path) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).GET().build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
