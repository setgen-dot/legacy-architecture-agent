package ru.legacyarch.agent;

import java.util.List;

public record ArchitectureResult(String summary, List<Component> components,
        List<Dependency> dependencies, List<String> limitations) {
    public enum Basis { FACT, HYPOTHESIS }
    public record Evidence(String path, int startLine, int endLine) {}
    public record Component(String id, String name, String description, String kind,
            Basis basis, List<Evidence> evidence) {}
    public record Dependency(String sourceId, String targetId, String type,
            Basis basis, List<Evidence> evidence) {}
}
