package ru.legacyarch.controller;

import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.*;
import ru.legacyarch.util.JsonCodec;
import ru.legacyarch.entity.AnalysisRun;
import ru.legacyarch.repository.AnalysisRunRepository;
import ru.legacyarch.service.AnalysisRunStateService;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "spring.datasource.url=jdbc:h2:mem:backend-test;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1",
    "app.model.provider=demo"
})
class BackendIntegrationTest {
    private static final Path ROOT = Path.of("target", "integration-" + UUID.randomUUID()).toAbsolutePath();
    @DynamicPropertySource static void properties(DynamicPropertyRegistry registry) throws Exception {
        Path project = ROOT.resolve("repos/example");
        Files.createDirectories(project);
        Files.writeString(project.resolve("Example.java"), "package demo;\npublic class Example {}\n");
        registry.add("app.repositories-root", () -> ROOT.resolve("repos").toString());
        registry.add("app.snapshots-root", () -> ROOT.resolve("snapshots").toString());
    }
    @LocalServerPort int port;
    @Autowired JsonCodec json;
    @Autowired AnalysisRunRepository runs;
    @Autowired AnalysisRunStateService store;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();
    private HttpResponse<String> request(String method, String path, String body) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path))
            .header("Content-Type", "application/json").timeout(Duration.ofSeconds(10))
            .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }
    private String project() throws Exception {
        var response = request("POST", "/api/v1/projects", "{\"name\":\"Example\",\"path\":\"example\"}");
        assertEquals(201, response.statusCode(), response.body());
        return json.tree(response.body()).path("id").asText();
    }
    @Test void completeHttpWorkflowPersistsRunEvidenceStepsAndReport() throws Exception {
        String project = project();
        var created = request("POST", "/api/v1/projects/" + project + "/runs", "{\"task\":\"Describe architecture\"}");
        assertEquals(202, created.statusCode(), created.body());
        String id = json.tree(created.body()).path("id").asText();
        String status = "";
        String finalBody = "";
        long deadline = System.nanoTime() + Duration.ofSeconds(15).toNanos();
        do {
            var response = request("GET", "/api/v1/runs/" + id, null);
            assertEquals(200, response.statusCode());
            finalBody = response.body();
            status = json.tree(finalBody).path("status").asText();
            if (!Set.of("QUEUED", "RUNNING").contains(status)) break;
            Thread.sleep(50);
        } while (System.nanoTime() < deadline);
        assertEquals("COMPLETED", status, finalBody);
        var result = json.tree(finalBody);
        assertEquals("demo", result.path("provider").asText());
        assertEquals(64, result.path("snapshotHash").asText().length());
        assertEquals("demo.Example", result.path("result").path("components").get(0).path("id").asText());
        assertFalse(result.has("sourcePath"));
        assertFalse(result.has("resultJson"));
        var steps = request("GET", "/api/v1/runs/" + id + "/steps", null);
        assertEquals(200, steps.statusCode());
        assertTrue(steps.body().contains("RESULT_VALIDATED"));
        assertTrue(steps.body().contains("analyze_java"));
        assertTrue(json.tree(steps.body()).get(0).path("sequence").asInt() > 0);
        assertFalse(json.tree(steps.body()).get(0).has("inputJson"));
        var source = request("GET", "/api/v1/runs/" + id + "/source?path=Example.java", null);
        assertEquals(200, source.statusCode(), source.body());
        assertTrue(source.body().contains("public class Example"));
        assertEquals(1, json.tree(source.body()).path("lines").get(0).path("line").asInt());
        var report = request("GET", "/api/v1/runs/" + id + "/report", null);
        assertEquals(200, report.statusCode());
        assertTrue(report.body().contains("Example.java"));
        var cancel = request("POST", "/api/v1/runs/" + id + "/cancel", "{}");
        assertEquals("COMPLETED", json.tree(cancel.body()).path("status").asText());
        assertEquals(400, request("GET", "/api/v1/runs/" + id + "/source?path=../manifest.json", null).statusCode());
    }
    @Test void invalidPathsBodiesAndMissingResourcesReturnClientErrors() throws Exception {
        assertEquals(400, request("POST", "/api/v1/projects", "{\"name\":\"Escape\",\"path\":\"../../\"}").statusCode());
        var invalid = request("POST", "/api/v1/projects", "{\"name\":\"\",\"path\":\"example\"}");
        assertEquals(400, invalid.statusCode());
        assertEquals("VALIDATION_ERROR", json.tree(invalid.body()).path("code").asText());
        assertEquals("name", json.tree(invalid.body()).path("errors").get(0).path("field").asText());
        var missingRun = request("GET", "/api/v1/runs/" + UUID.randomUUID(), null);
        assertEquals(404, missingRun.statusCode());
        assertEquals("ANALYSIS_RUN_NOT_FOUND", json.tree(missingRun.body()).path("code").asText());
        var missingProject = request("GET", "/api/v1/projects/" + UUID.randomUUID(), null);
        assertEquals(404, missingProject.statusCode());
        assertEquals("PROJECT_NOT_FOUND", json.tree(missingProject.body()).path("code").asText());
        assertEquals(200, request("GET", "/actuator/health", null).statusCode());
    }
    @Test void queuedCancellationIsTerminalAndInterruptedRunsAreRecovered() throws Exception {
        UUID project = UUID.fromString(project());
        var queued = runs.save(AnalysisRun.builder().projectId(project).task("queued").provider("demo").modelName("demo").build());
        assertEquals(AnalysisRun.Status.CANCELLED, store.cancel(queued.getId()).getStatus());
        assertFalse(store.begin(queued.getId()));
        var interrupted = runs.save(AnalysisRun.builder().projectId(project).task("interrupted").provider("demo").modelName("demo").build());
        assertTrue(store.begin(interrupted.getId()));
        store.recoverInterrupted();
        assertEquals(AnalysisRun.Status.FAILED, store.getById(interrupted.getId()).getStatus());
        assertEquals(AnalysisRun.Status.CANCELLED, store.getById(queued.getId()).getStatus());
    }
}
