package ru.legacyarch.workspace;

import java.nio.file.*;
import java.util.UUID;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;
import ru.legacyarch.config.AgentProperties;
import static org.junit.jupiter.api.Assertions.*;

class WorkspaceServiceTest {
    @TempDir Path directory;
    private WorkspaceService service(int maxFiles) throws Exception {
        Files.createDirectories(directory.resolve("repos/project"));
        var props = new AgentProperties(directory.resolve("repos"), directory.resolve("snapshots"), maxFiles,
            10000, 100000, 20, 50, 180, 80000, 100000, new AgentProperties.Model("demo", "demo", "", ""));
        return new WorkspaceService(props);
    }
    @Test void snapshotIsIndependentOfLaterSourceChangesAndFingerprintIsStable() throws Exception {
        var service = service(10);
        Path project = directory.resolve("repos/project");
        Files.writeString(project.resolve("Example.java"), "public class Example {}\n");
        Files.writeString(project.resolve(".env"), "SECRET=private");
        var first = service.snapshot(project, UUID.randomUUID(), () -> {});
        var second = service.snapshot(project, UUID.randomUUID(), () -> {});
        assertEquals(first.hash(), second.hash());
        assertEquals(1, first.files().size());
        Files.writeString(project.resolve("Example.java"), "changed");
        assertEquals("public class Example {}\n", Files.readString(first.resolve("Example.java")));
    }
    @Test void sourceCannotEscapeConfiguredRoot() throws Exception {
        var service = service(10);
        assertThrows(IllegalArgumentException.class, () -> service.resolveProject("../../"));
        assertThrows(IllegalArgumentException.class, () -> service.resolveProject(directory.toString()));
    }
    @Test void fileCountLimitIsEnforced() throws Exception {
        var service = service(1);
        Path project = directory.resolve("repos/project");
        Files.writeString(project.resolve("A.java"), "class A {}");
        Files.writeString(project.resolve("B.java"), "class B {}");
        assertThrows(IllegalArgumentException.class, () -> service.snapshot(project, UUID.randomUUID(), () -> {}));
    }
}
