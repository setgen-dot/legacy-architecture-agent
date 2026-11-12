package ru.legacyarch.agent;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.messages.*;
import ru.legacyarch.util.JsonCodec;
import ru.legacyarch.tools.RepositoryTools.Definition;
import static ru.legacyarch.agent.ArchitectureResult.*;

/** Deterministic test/demo policy. It is deliberately not represented as an LLM. */
@RequiredArgsConstructor
public final class DemoModelGateway implements ModelGateway {
    private final JsonCodec json;
    @Override public Turn next(List<Message> history, List<Definition> tools) {
        var observations = history.stream().filter(ToolResponseMessage.class::isInstance)
            .map(ToolResponseMessage.class::cast).flatMap(m -> m.getResponses().stream()).toList();
        if (observations.isEmpty()) return tool("list_files", Map.of());
        var listing = observations.stream().filter(o -> o.name().equals("list_files")).findFirst();
        var files = new ArrayList<String>();
        if (listing.isPresent()) for (var file : json.tree(listing.get().responseData()).path("files"))
            if (file.path("path").asText().endsWith(".java")) files.add(file.path("path").asText());
        var analyzed = new LinkedHashMap<String, JsonNode>();
        for (var observation : observations) if (observation.name().equals("analyze_java")) {
            var node = json.tree(observation.responseData());
            if (node.has("path")) analyzed.put(node.path("path").asText(), node);
        }
        // One bounded, predictable pass so the backend works without an API key.
        long attempted = observations.stream().filter(o -> o.name().equals("analyze_java")).count();
        if (attempted < Math.min(files.size(), 6)) return tool("analyze_java", Map.of("path", files.get((int) attempted)));
        var components = new ArrayList<Component>();
        var dependencies = new ArrayList<Dependency>();
        for (var entry : analyzed.entrySet()) for (var type : entry.getValue().path("types")) {
            String name = type.path("name").asText();
            String pkg = type.path("package").asText();
            String id = pkg.isEmpty() ? name : pkg + "." + name;
            if (components.stream().anyMatch(c -> c.id().equals(id))) continue;
            components.add(new Component(id, name, "Java type declared in " + entry.getKey(), "JAVA_TYPE", Basis.FACT,
                List.of(new Evidence(entry.getKey(), type.path("startLine").asInt(), type.path("startLine").asInt()))));
        }
        for (var entry : analyzed.entrySet()) for (var type : entry.getValue().path("types")) {
            String pkg = type.path("package").asText();
            String source = (pkg.isEmpty() ? "" : pkg + ".") + type.path("name").asText();
            for (var imported : entry.getValue().path("imports")) {
                String target = imported.path("name").asText();
                if (!source.equals(target) && components.stream().anyMatch(c -> c.id().equals(target)))
                    dependencies.add(new Dependency(source, target, "IMPORT", Basis.FACT,
                        List.of(new Evidence(entry.getKey(), imported.path("line").asInt(), imported.path("line").asInt()))));
            }
        }
        var result = new ArchitectureResult("DEMO: deterministic inventory of Java declarations and explicit imports; no LLM was called.",
            components, dependencies, List.of("Demo mode examines at most six Java files from the first 200 listed files.",
                "An import is a source-level dependency, not proof of a runtime call.",
                "Semantic component grouping requires an actual LLM run."));
        return new Turn(new AssistantMessage(json.write(result)), 0, 0);
    }
    private Turn tool(String name, Object args) {
        var call = new AssistantMessage.ToolCall(UUID.randomUUID().toString(), "function", name, json.write(args));
        return new Turn(AssistantMessage.builder().content("").toolCalls(List.of(call)).build(), 0, 0);
    }
}
