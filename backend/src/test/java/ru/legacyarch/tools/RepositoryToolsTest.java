package ru.legacyarch.tools;

import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import ru.legacyarch.agent.*;
import ru.legacyarch.util.JsonCodec;
import ru.legacyarch.workspace.WorkspaceService;
import static org.junit.jupiter.api.Assertions.*;
import static ru.legacyarch.agent.ArchitectureResult.*;

class RepositoryToolsTest {
    @TempDir Path directory;
    private final JsonCodec json = new JsonCodec();
    private final RepositoryTools tools = new RepositoryTools(json);
    private WorkspaceService.Snapshot snapshot;
    @BeforeEach void setUp() throws Exception {
        Files.writeString(directory.resolve("Example.java"), "package demo;\nimport java.util.List;\npublic class Example {\n public void run() {}\n}\n");
        Files.writeString(directory.resolve("config.properties"), "password=hunter2\nnormal=value\n");
        snapshot = new WorkspaceService.Snapshot(directory.toRealPath(), List.of(
            new WorkspaceService.SourceFile("Example.java", 100, "x"),
            new WorkspaceService.SourceFile("config.properties", 20, "y")), "hash");
    }
    @Test void parserProducesDeclarationsAndLineReferences() throws Exception {
        var result = json.tree(tools.execute("analyze_java", "{\"path\":\"Example.java\"}", snapshot, () -> {}));
        assertEquals("Example", result.path("types").get(0).path("name").asText());
        assertEquals(3, result.path("types").get(0).path("startLine").asInt());
        assertEquals("java.util.List", result.path("imports").get(0).path("name").asText());
    }
    @Test void traversalAndUnlistedFilesAreRejected() throws Exception {
        Files.writeString(directory.resolve("private.txt"), "not in snapshot manifest");
        assertThrows(IllegalArgumentException.class, () -> tools.execute("read_file", "{\"path\":\"../outside.txt\"}", snapshot, () -> {}));
        assertThrows(IllegalArgumentException.class, () -> tools.execute("read_file", "{\"path\":\"private.txt\"}", snapshot, () -> {}));
    }
    @Test void invalidToolArgumentsAreRejected() {
        assertThrows(IllegalArgumentException.class, () -> tools.execute("read_file", "{\"path\":\"Example.java\",\"maxLines\":201}", snapshot, () -> {}));
        assertThrows(IllegalArgumentException.class, () -> tools.execute("read_file", "{\"path\":42}", snapshot, () -> {}));
        assertThrows(IllegalArgumentException.class, () -> tools.execute("list_files", "{\"command\":\"delete\"}", snapshot, () -> {}));
    }
    @Test void commonConfigurationSecretsAreMasked() throws Exception {
        String output = tools.execute("read_file", "{\"path\":\"config.properties\"}", snapshot, () -> {});
        assertFalse(output.contains("hunter2"));
        assertTrue(output.contains("[REDACTED]"));
    }
    @Test void validatorRejectsUninspectedAndInvalidEvidence() {
        var evidence = new Evidence("Example.java", 3, 3);
        var component = new Component("id", "Example", "declared class", "CLASS", Basis.FACT, List.of(evidence));
        var result = new ArchitectureResult("summary", List.of(component), List.of(), List.of());
        var validator = new ResultValidator();
        assertThrows(IllegalArgumentException.class, () -> validator.validate(result, snapshot, Set.of()));
        assertDoesNotThrow(() -> validator.validate(result, snapshot, Set.of("Example.java")));
        var invalid = new Component("id", "Example", "class", "CLASS", Basis.FACT, List.of(new Evidence("Example.java", 100, 101)));
        assertThrows(IllegalArgumentException.class, () -> validator.validate(new ArchitectureResult("summary", List.of(invalid), List.of(), List.of()), snapshot, Set.of("Example.java")));
    }
}
