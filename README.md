# Pinpoint services

Java 21 / Gradle / Spring Boot API for enterprise operations on the **selected marker**. The current Document, SharePoint, and Email adapters are stubs: each logs its invocation, creates a simulated result, and makes no enterprise calls. Creating a report stores a JSON snapshot in memory; it does not generate a Word/PDF file. Uploading does not transfer bytes, and emailing does not send a message. Every operation result contains `"simulated": true`.

## Run and import

Import this directory in Spring Tools for Eclipse using **File > Import > Gradle > Existing Gradle Project**, choose the wrapper and Java 21, then run `PinpointServicesApplication` as a Spring Boot application.

From PowerShell in the project directory:

```powershell
# Use the Java 21 installation on this workstation for Gradle.
$env:JAVA_HOME = 'C:\Program Files\Zulu\zulu-21'
.\gradlew.bat test bootJar
.\gradlew.bat bootRun
```

Alternatively:

```powershell
java -jar .\build\libs\pinpoint-services-0.0.1-SNAPSHOT.jar
```

Default address: `http://localhost:8082`. VTT uses 8080 and LLM uses 8081, so all three can run together. The stubs require neither Ollama nor Microsoft credentials.

## API

| Operation | Method | Path |
|---|---|---|
| Application health | GET | `/actuator/health` |
| Operation catalog | GET | `/api/v1/operations` |
| `createInspectionReport` | POST | `/api/v1/inspection-reports` |
| Read the stored report snapshot | GET | `/api/v1/inspection-reports/{reportId}` |
| `uploadInspectionReport` | POST | `/api/v1/inspection-reports/{reportId}/uploads` |
| `emailInspectionReport` | POST | `/api/v1/inspection-reports/{reportId}/emails` |

POST requests use `Content-Type: application/json` and require an **Idempotency-Key** header containing 1-128 characters. Use a unique key for each intended operation. Retrying the same operation with the same key and identical arguments returns the original result without calling the adapter again. Reusing the key with different arguments, including a different target report, returns 409. Keys are scoped by operation name. This protection is process-local and resets when the application restarts.

Successful operations return 200. Errors use `application/problem+json`: 400 for invalid arguments/keys/identifiers, 404 for unknown reports/uploads, and 409 for conflicting keys or an upload belonging to a different report.

### Create a report

`POST http://localhost:8082/api/v1/inspection-reports`

Header: `Idempotency-Key: demo-create-1`

```json
{
  "marker": {
    "markerId": "a0fc8229-67eb-4bcf-b333-11b236b60000",
    "title": "Loose mounting bracket",
    "severity": "Medium",
    "status": "Open",
    "notes": "The bracket moves slightly when touched. One fastener appears loose."
  },
  "reportTitle": "Mounting bracket inspection",
  "templateId": "inspection-standard"
}
```

The response includes a generated `reportId`, the submitted marker snapshot, report title, template ID, creation timestamp, and `simulated: true`. Copy `reportId` for the subsequent calls. The snapshot is immutable: later marker edits require creating a new report with a new request key.

All five marker fields are required. Use a UUID for `markerId`; the headset's 32-character marker IDs should be converted to standard hyphenated UUIDs before transmission. Title and reportTitle must contain text and be at most 200 characters; notes must contain text and be at most 20,000 characters; templateId must contain text and be at most 100 characters. Severity is `Low`, `Medium`, `High`, or `Critical`. Status is `Open`, `InProgress`, `Blocked`, or `Closed`. Enum values are case-sensitive. The stub accepts any nonblank template ID; there is no template lookup.

### Upload a report

`POST http://localhost:8082/api/v1/inspection-reports/{reportId}/uploads`

Header: `Idempotency-Key: demo-upload-1`

```json
{
  "destinationId": "inspection-reports",
  "fileName": "mounting-bracket-inspection.docx"
}
```

Both fields must contain text and be at most 200 characters. The stub accepts an opaque destination ID without resolving a SharePoint site. The result includes `uploadId`, `reportId`, destination, filename, timestamp, a nonfunctional URL under `https://pinpoint-stub.invalid/`, and `simulated: true`.

### Email a report

`POST http://localhost:8082/api/v1/inspection-reports/{reportId}/emails`

Header: `Idempotency-Key: demo-email-1`

```json
{
  "recipients": ["reviewer@example.com"],
  "subject": "Mounting bracket inspection for review",
  "message": "Please review the attached inspection report."
}
```

Omitting `uploadId` simulates emailing the report as an attachment. To simulate emailing a link instead, add `"uploadId": "<uploadId returned by the upload call>"` to the body, change the message accordingly, and use a new request key. The upload must belong to the report in the URL.

There must be 1-20 valid nonblank email addresses of at most 254 characters. Subject must contain text and be at most 200 characters; message must contain text and be at most 10,000 characters. The result includes a simulated `messageId`, report ID, recipients, subject, deliveryMode (`Attachment` or `Link`), optional upload ID and URL, submission timestamp, and `simulated: true`. A simulated submission is not a delivery confirmation.

## Postman

Import `postman/PinpointServices.postman_collection.json`. The collection's `baseUrl` defaults to `http://localhost:8082`. Run **Create inspection report** first; its test script captures `reportId`. Run **Upload inspection report** to capture `uploadId`, then run either email example. The collection includes health, catalog, and report lookup requests. No Postman environment is needed.

In a manually created request, choose **POST > Body > raw > JSON**, paste the corresponding example above, and add its Idempotency-Key header. The same example key can be reused to test replay. Change the key whenever you intentionally change the arguments or target report.

## Configuration

| Variable | Default | Purpose |
|---|---|---|
| `SERVICES_BIND_ADDRESS` | `0.0.0.0` | Network interface; use `127.0.0.1` for workstation-only testing |
| `SERVICES_PORT` | `8082` | HTTP port |
| `SERVICES_PROVIDER` | `stub` | Adapter implementation selection; only `stub` is implemented |

Set variables before starting the application, or edit `src/main/resources/application.properties`. Custom IDE metadata describes `pinpoint.services.provider` in `src/main/resources/META-INF/spring-configuration-metadata.json`. Unknown provider names fail at startup rather than silently enabling stubs.

When calling from the headset, use the PC's LAN address instead of localhost and allow TCP 8082 through the appropriate Windows Firewall rule. This is a home-network prototype without authentication or TLS. Reports, uploads, and duplicate-request records are held in memory and lost on restart; the in-memory stores are not intended for sustained production use.

## Implementation boundaries

`InspectionReportController` exposes the REST contract. `InspectionReportOperations` validates report/upload relationships, retains the report snapshot, and coordinates duplicate-request protection. `DocumentService`, `SharePointService`, and `EmailService` are the replaceable enterprise adapter interfaces. Their `Stub*` implementations write `SIMULATED` log messages with operation and result IDs. Marker notes and email bodies are not logged.

The operation catalog records `createInspectionReport`, `uploadInspectionReport`, and `emailInspectionReport`, their required arguments and HTTP routes, and the voice phrases used by Pinpoint. It is discovery metadata; reading it does not execute operations. The direct POST APIs above remain available for Postman stub testing. The headset workflow uses the separate confirmation API described below.

Tests exercise real local HTTP requests, the three adapters, validation, link/attachment email behavior, report/upload ownership, duplicate and concurrent retries, and operation discovery. They make no enterprise calls.

Commit `gradle/`, `gradlew`, and `gradlew.bat`. Generated `.gradle/` and `build/` directories are excluded from Git.

## Confirmed voice operations

The headset obtains a stored proposal from `pinpoint-llm`, displays its arguments, then sends:

`POST /api/v1/operation-proposals/{proposalId}/confirm`

```json
{"confirmed": true}
```

No request key or operation arguments are required in this body. The proposal ID is the execution's duplicate-protection key. Missing/false confirmation returns 400 before looking up or executing the proposal. The server retrieves the immutable proposal from the configured trusted LLM service, validates its operation/arguments and expiry, and dispatches through the existing service adapters. Client-supplied replacement arguments are ignored. Upload/email also require that the report's stored marker snapshot exactly matches the proposed marker snapshot.

The result contains `proposalId`, `operation`, `markerId`, `simulated`, and `result` (the existing report/upload/email response). Repeating a completed confirmation returns the original result, even if the proposal has subsequently expired or disappeared. Failed attempts are not cached; a retry uses the same ID. Duplicate protection and reports remain process-local, so restarting this service clears both. Do not restart it between create, upload, and email during a test.

| Variable | Default | Purpose |
|---|---|---|
| `PROPOSAL_SERVICE_URL` | `http://127.0.0.1:8081` | Trusted proposal service base URL as reached from this server |
| `PROPOSAL_LOOKUP_TIMEOUT` | `10s` | Timeout for reading an already-generated proposal |

The confirmation path does not generate another LLM response. Canceled/expired proposals return 410, changed/wrong report snapshots return 409, and invalid stored arguments are rejected before adapters are called. The original direct operation APIs are prototype testing endpoints, so this is not an authentication or authorization system.
