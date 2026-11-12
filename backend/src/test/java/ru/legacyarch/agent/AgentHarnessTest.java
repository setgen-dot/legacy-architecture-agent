package ru.legacyarch.agent;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.ai.chat.messages.*;
import ru.legacyarch.config.*;
import ru.legacyarch.util.JsonCodec;
import ru.legacyarch.entity.AnalysisRun.Status;
import ru.legacyarch.tools.RepositoryTools;
import ru.legacyarch.workspace.WorkspaceService;
import static org.junit.jupiter.api.Assertions.*;

class AgentHarnessTest {
    @TempDir Path directory;
    private final JsonCodec json = new JsonCodec();
    private final RepositoryTools tools = new RepositoryTools(json);
    private ExecutorService executor;
    private WorkspaceService.Snapshot snapshot;
    private final List<String> events = new ArrayList<>();
    private final AgentHarness.Journal journal = new AgentHarness.Journal() {
        public void event(String kind, String tool, String input, String output, boolean success) { events.add(kind + ":" + success); }
        public void usage(long in, long out) {}
    };
    @BeforeEach void setUp() throws Exception {
        executor = Executors.newVirtualThreadPerTaskExecutor();
        Files.writeString(directory.resolve("Sample.java"), "package example;\npublic class Sample {}\n");
        byte[] content = Files.readAllBytes(directory.resolve("Sample.java"));
        snapshot = new WorkspaceService.Snapshot(directory.toRealPath(),
            List.of(new WorkspaceService.SourceFile("Sample.java", content.length, WorkspaceService.sha256(content))), "test-hash");
    }
    @AfterEach void close() { executor.shutdownNow(); }
    private AgentProperties props(int steps, int context, long tokens) {
        return new AgentProperties(directory, directory.resolve("snapshots"), 100, 10000, 100000,
            steps, 30, 10, context, tokens, new AgentProperties.Model("demo", "demo", "", ""));
    }
    private AgentHarness harness(ModelGateway gateway, AgentProperties props) {
        return new AgentHarness(props, gateway, tools, new ResultValidator(), json, executor);
    }
    private long deadline() { return System.nanoTime() + TimeUnit.SECONDS.toNanos(5); }
    private ModelGateway.Turn tool(String name, String args) {
        return new ModelGateway.Turn(AssistantMessage.builder().content("").toolCalls(List.of(
            new AssistantMessage.ToolCall(UUID.randomUUID().toString(), "function", name, args))).build(), 0, 0);
    }
    @Test void demoCompletesThroughOwnLoopWithEvidence() throws Exception {
        var harness = harness(new DemoModelGateway(json), props(10, 80000, 100000));
        var result = json.read(harness.run(snapshot, "Describe architecture", journal, () -> false, deadline()), ArchitectureResult.class);
        assertEquals("example.Sample", result.components().getFirst().id());
        assertEquals("Sample.java", result.components().getFirst().evidence().getFirst().path());
        assertTrue(events.contains("RESULT_VALIDATED:true"));
        assertEquals(2, events.stream().filter(e -> e.equals("TOOL:true")).count());
    }
    @Test void repeatedToolCallsStopInsteadOfLoopingForever() {
        var harness = harness((h, t) -> tool("list_files", "{}"), props(10, 80000, 100000));
        var halt = assertThrows(AgentHarness.Halt.class, () -> harness.run(snapshot, "task", journal, () -> false, deadline()));
        assertEquals(Status.LIMIT_REACHED, halt.status());
        assertTrue(halt.getMessage().contains("Repeated"));
    }
    @Test void distinctCallsStillRespectStepBudget() {
        var count = new AtomicInteger();
        var harness = harness((h, t) -> tool("list_files", "{\"prefix\":\"" + count.incrementAndGet() + "\"}"), props(2, 80000, 100000));
        var halt = assertThrows(AgentHarness.Halt.class, () -> harness.run(snapshot, "task", journal, () -> false, deadline()));
        assertEquals(Status.LIMIT_REACHED, halt.status());
        assertEquals(2, count.get());
    }
    @Test void cancellationPreventsModelCall() {
        var calls = new AtomicInteger();
        var harness = harness((h, t) -> { calls.incrementAndGet(); return tool("list_files", "{}"); }, props(10, 80000, 100000));
        var halt = assertThrows(AgentHarness.Halt.class, () -> harness.run(snapshot, "task", journal, () -> true, deadline()));
        assertEquals(Status.CANCELLED, halt.status());
        assertEquals(0, calls.get());
    }
    @Test void cancellationInterruptsPendingModelRequest() {
        var cancelled = new AtomicBoolean();
        var harness = harness((h, t) -> {
            cancelled.set(true);
            try { Thread.sleep(10000); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
            return tool("list_files", "{}");
        }, props(10, 80000, 100000));
        assertTimeoutPreemptively(java.time.Duration.ofSeconds(2), () -> {
            var halt = assertThrows(AgentHarness.Halt.class, () -> harness.run(snapshot, "task", journal, cancelled::get, deadline()));
            assertEquals(Status.CANCELLED, halt.status());
        });
    }
    @Test void contextLimitStopsBeforeProviderRequest() {
        var harness = harness((h, t) -> { fail("Provider should not be called"); return null; }, props(10, 100, 100000));
        var halt = assertThrows(AgentHarness.Halt.class, () -> harness.run(snapshot, "task", journal, () -> false, deadline()));
        assertEquals(Status.LIMIT_REACHED, halt.status());
    }
    @Test void tokenBudgetStopsAfterReportedUsage() {
        var harness = harness((h, t) -> new ModelGateway.Turn(new AssistantMessage("{}"), 20, 20), props(10, 80000, 10));
        var halt = assertThrows(AgentHarness.Halt.class, () -> harness.run(snapshot, "task", journal, () -> false, deadline()));
        assertEquals(Status.LIMIT_REACHED, halt.status());
        assertTrue(halt.getMessage().contains("token"));
    }
    @Test void deadlineStopsAnalysis() {
        var harness = harness(new DemoModelGateway(json), props(10, 80000, 100000));
        var halt = assertThrows(AgentHarness.Halt.class, () -> harness.run(snapshot, "task", journal, () -> false, System.nanoTime() - 1));
        assertEquals(Status.LIMIT_REACHED, halt.status());
    }
    @Test void malformedFinalResultsHaveBoundedRepairAttempts() {
        var harness = harness((h, t) -> new ModelGateway.Turn(new AssistantMessage("not json"), 0, 0), props(10, 80000, 100000));
        assertThrows(IllegalArgumentException.class, () -> harness.run(snapshot, "task", journal, () -> false, deadline()));
        assertEquals(3, events.stream().filter(e -> e.equals("VALIDATION_ERROR:false")).count());
    }
    @Test void toolErrorsAreReturnedToModelAsObservations() throws Exception {
        var count = new AtomicInteger();
        var demo = new DemoModelGateway(json);
        ModelGateway gateway = (history, definitions) -> {
            if (count.getAndIncrement() == 0) return tool("unknown_tool", "{}");
            if (count.get() == 2) {
                var response = (ToolResponseMessage) history.getLast();
                assertTrue(response.getResponses().getFirst().responseData().contains("Unknown tool"));
                return tool("list_files", "{}");
            }
            return demo.next(history, definitions);
        };
        harness(gateway, props(10, 80000, 100000)).run(snapshot, "task", journal, () -> false, deadline());
        assertTrue(events.contains("TOOL:false"));
        assertTrue(events.contains("RESULT_VALIDATED:true"));
    }
}
