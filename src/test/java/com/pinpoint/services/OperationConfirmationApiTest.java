package com.pinpoint.services;

import com.sun.net.httpserver.HttpServer;
import java.net.*;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.*;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import static org.assertj.core.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OperationConfirmationApiTest {
    private static final JsonMapper json = JsonMapper.builder().build();
    private static final AtomicReference<String> source = new AtomicReference<>();
    private static final AtomicInteger lookups = new AtomicInteger();
    private static final AtomicInteger sourceStatus = new AtomicInteger(200);
    private static final HttpServer server = server();
    @LocalServerPort int port;
    private final HttpClient client = HttpClient.newHttpClient();
    private final Map<String, Object> marker = Map.of("markerId", UUID.randomUUID().toString(), "title", "Bracket",
            "severity", "Medium", "status", "Open", "notes", "One fastener appears loose.");

    private static HttpServer server() {
        try {
            var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/api/v1/operation-proposals", exchange -> {
                lookups.incrementAndGet();
                byte[] body = source.get().getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(sourceStatus.get(), body.length);
                exchange.getResponseBody().write(body); exchange.close();
            });
            server.start(); return server;
        } catch (Exception exception) { throw new IllegalStateException(exception); }
    }
    @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) {
        registry.add("pinpoint.services.proposals.base-url", () -> "http://127.0.0.1:" + server.getAddress().getPort());
    }
    @AfterAll static void stop() { server.stop(0); }
    @BeforeEach void reset() { lookups.set(0); sourceStatus.set(200); }

    @Test void requiresExplicitConfirmationBeforeLookingUpOrExecuting() throws Exception {
        UUID id = prepare("createInspectionReport", null, null, Instant.now().plusSeconds(60));
        assertThat(post(id, "{\"confirmed\":false}").statusCode()).isEqualTo(400);
        assertThat(post(id, "{}").statusCode()).isEqualTo(400);
        assertThat(lookups.get()).isZero();
    }
    @Test void executesStoredArgumentsAndReplaysTheSameResult() throws Exception {
        UUID id = prepare("createInspectionReport", null, null, Instant.now().plusSeconds(60));
        var first = post(id, "{\"confirmed\":true,\"arguments\":{\"reportTitle\":\"CHANGED BY CLIENT\"}}");
        assertThat(first.statusCode()).isEqualTo(200);
        assertThat(first.body()).contains("Stored report title").doesNotContain("CHANGED BY CLIENT");
        sourceStatus.set(404); // A completed retry must work even if the proposal is no longer available.
        var retry = post(id, "{\"confirmed\":true}");
        assertThat(retry.body()).isEqualTo(first.body());
        assertThat(lookups.get()).isEqualTo(1);
    }
    @Test void confirmsCreateUploadAndLinkEmailInSequence() throws Exception {
        UUID create = prepare("createInspectionReport", null, null, Instant.now().plusSeconds(60));
        JsonNode created = json.readTree(post(create, "{\"confirmed\":true}").body());
        String reportId = created.path("result").path("reportId").asString();
        UUID upload = prepare("uploadInspectionReport", reportId, null, Instant.now().plusSeconds(60));
        var uploadResponse = post(upload, "{\"confirmed\":true}");
        assertThat(uploadResponse.statusCode()).isEqualTo(200);
        String uploadId = json.readTree(uploadResponse.body()).path("result").path("uploadId").asString();
        UUID email = prepare("emailInspectionReport", reportId, uploadId, Instant.now().plusSeconds(60));
        var result = post(email, "{\"confirmed\":true}");
        assertThat(result.statusCode()).isEqualTo(200);
        assertThat(json.readTree(result.body()).path("result").path("deliveryMode").asString()).isEqualTo("Link");
        assertThat(json.readTree(result.body()).path("simulated").asBoolean()).isTrue();
    }
    @Test void rejectsExpiredAndCanceledProposals() throws Exception {
        UUID expired = prepare("createInspectionReport", null, null, Instant.now().minusSeconds(1));
        assertThat(post(expired, "{\"confirmed\":true}").statusCode()).isEqualTo(410);
        UUID canceled = prepare("createInspectionReport", null, null, Instant.now().plusSeconds(60));
        sourceStatus.set(404);
        assertThat(post(canceled, "{\"confirmed\":true}").statusCode()).isEqualTo(410);
    }
    @Test void rejectsAnUploadWhoseSnapshotDoesNotMatchTheReport() throws Exception {
        UUID create = prepare("createInspectionReport", null, null, Instant.now().plusSeconds(60));
        String reportId = json.readTree(post(create, "{\"confirmed\":true}").body()).path("result").path("reportId").asString();
        UUID upload = prepare("uploadInspectionReport", reportId, null, Instant.now().plusSeconds(60));
        source.set(source.get().replace("One fastener appears loose.", "Different marker details"));
        assertThat(post(upload, "{\"confirmed\":true}").statusCode()).isEqualTo(409);
    }
    @Test void rejectsInvalidStoredArguments() throws Exception {
        UUID id = prepare("createInspectionReport", null, null, Instant.now().plusSeconds(60));
        source.set(source.get().replace("Stored report title", ""));
        assertThat(post(id, "{\"confirmed\":true}").statusCode()).isEqualTo(502);
    }
    private UUID prepare(String operation, String reportId, String uploadId, Instant expires) {
        UUID id = UUID.randomUUID();
        var body = new HashMap<String, Object>();
        body.put("proposalId", id); body.put("operation", operation); body.put("marker", marker);
        body.put("createdAt", Instant.now().toString()); body.put("expiresAt", expires.toString());
        body.put("arguments", Map.of("reportTitle", "Stored report title", "templateId", "inspection-standard",
                "destinationId", "inspection-reports", "fileName", "bracket.docx", "recipients", List.of("reviewer@example.com"),
                "subject", "Bracket report", "message", "Please review the report."));
        if (reportId != null) body.put("reportId", reportId);
        if (uploadId != null) body.put("uploadId", uploadId);
        source.set(json.writeValueAsString(body));
        return id;
    }
    private HttpResponse<String> post(UUID id, String body) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1/operation-proposals/" + id + "/confirm"))
                .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body)).build(),
                HttpResponse.BodyHandlers.ofString());
    }
}
