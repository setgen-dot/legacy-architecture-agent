package ru.legacyarch.agent;

import java.io.IOException;
import java.nio.file.Files;
import java.util.*;
import org.springframework.stereotype.Component;
import ru.legacyarch.workspace.WorkspaceService.Snapshot;
import static ru.legacyarch.agent.ArchitectureResult.*;

@Component
public class ResultValidator {
    public void validate(ArchitectureResult result, Snapshot snapshot, Set<String> inspected) throws IOException {
        if (result == null || result.summary() == null || result.summary().isBlank() || result.summary().length() > 10000
                || result.components() == null || result.dependencies() == null || result.limitations() == null)
            throw new IllegalArgumentException("Result requires summary, components, dependencies and limitations");
        if (result.components().isEmpty() || result.components().size() > 200 || result.dependencies().size() > 1000)
            throw new IllegalArgumentException("Expected 1..200 components and at most 1000 dependencies");
        var ids = new HashSet<String>();
        for (var component : result.components()) {
            if (component == null || component.id() == null || component.id().isBlank() || component.id().length() > 256
                    || !ids.add(component.id()) || component.name() == null || component.name().isBlank()
                    || component.description() == null || component.kind() == null || component.basis() == null)
                throw new IllegalArgumentException("Each component requires a unique id, name, description, kind and basis");
            evidence(component.evidence(), snapshot, inspected);
        }
        for (var dependency : result.dependencies()) {
            if (dependency == null || !ids.contains(dependency.sourceId()) || !ids.contains(dependency.targetId())
                    || dependency.type() == null || dependency.type().isBlank() || dependency.basis() == null)
                throw new IllegalArgumentException("Dependency must reference existing components and include type and basis");
            evidence(dependency.evidence(), snapshot, inspected);
        }
    }
    private void evidence(List<Evidence> items, Snapshot snapshot, Set<String> inspected) throws IOException {
        if (items == null || items.isEmpty() || items.size() > 30) throw new IllegalArgumentException("Expected 1..30 evidence references");
        for (var evidence : items) {
            if (evidence == null || !inspected.contains(evidence.path()))
                throw new IllegalArgumentException("Evidence must refer to a file inspected by an analysis/read/search tool");
            int lines = Files.readAllLines(snapshot.resolve(evidence.path())).size();
            if (evidence.startLine() < 1 || evidence.endLine() < evidence.startLine() || evidence.endLine() > lines)
                throw new IllegalArgumentException("Evidence references an invalid source line range");
        }
    }
}
