package ru.legacyarch.tools;

import com.fasterxml.jackson.databind.JsonNode;
import com.github.javaparser.*;
import com.github.javaparser.ast.body.*;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ru.legacyarch.util.JsonCodec;
import ru.legacyarch.workspace.WorkspaceService.Snapshot;

@Component
@RequiredArgsConstructor
public class RepositoryTools {
    private final JsonCodec json;
    public record Definition(String name, String description, String schema) {}
    public List<Definition> definitions() {
        return List.of(
            new Definition("list_files", "List source files in the immutable snapshot. Optional prefix filters paths.",
                "{\"type\":\"object\",\"properties\":{\"prefix\":{\"type\":\"string\"}},\"additionalProperties\":false}"),
            new Definition("read_file", "Read up to 200 source lines. Use relative paths from list_files and 1-based startLine.",
                "{\"type\":\"object\",\"properties\":{\"path\":{\"type\":\"string\"},\"startLine\":{\"type\":\"integer\",\"minimum\":1},\"maxLines\":{\"type\":\"integer\",\"minimum\":1,\"maximum\":200}},\"required\":[\"path\"],\"additionalProperties\":false}"),
            new Definition("search_code", "Search a literal string in source files, returning at most 50 matching lines. Optional prefix narrows scope.",
                "{\"type\":\"object\",\"properties\":{\"query\":{\"type\":\"string\"},\"prefix\":{\"type\":\"string\"}},\"required\":[\"query\"],\"additionalProperties\":false}"),
            new Definition("analyze_java", "Parse one Java source file. Return declared types, annotations, imports and source locations. Imports are syntax facts, not proven runtime calls.",
                "{\"type\":\"object\",\"properties\":{\"path\":{\"type\":\"string\"}},\"required\":[\"path\"],\"additionalProperties\":false}")
        );
    }

    public String execute(String name, String arguments, Snapshot snapshot, Runnable check) throws IOException {
        check.run();
        JsonNode args = json.tree(arguments);
        if (args == null || !args.isObject()) throw new IllegalArgumentException("Tool arguments must be a JSON object");
        var definition = definitions().stream().filter(d -> d.name().equals(name)).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Unknown tool: " + name));
        JsonNode schema = json.tree(definition.schema());
        args.fieldNames().forEachRemaining(key -> {
            if (!schema.path("properties").has(key)) throw new IllegalArgumentException("Unknown argument: " + key);
            String type = schema.path("properties").path(key).path("type").asText();
            if (type.equals("string") && !args.path(key).isTextual() || type.equals("integer") && !args.path(key).isInt())
                throw new IllegalArgumentException("Invalid type for argument: " + key);
        });
        for (var field : schema.path("required")) {
            if (!args.hasNonNull(field.asText())) throw new IllegalArgumentException("Missing argument: " + field.asText());
        }
        Object result = switch (name) {
            case "list_files" -> {
                var files = snapshot.files().stream().filter(f -> f.path().startsWith(args.path("prefix").asText(""))).toList();
                yield Map.of("files", files.stream().limit(200).toList(), "total", files.size(), "truncated", files.size() > 200);
            }
            case "read_file" -> read(snapshot, text(args, "path"), args.path("startLine").asInt(1), args.path("maxLines").asInt(100));
            case "search_code" -> search(snapshot, text(args, "query"), args.path("prefix").asText(""), check);
            case "analyze_java" -> analyze(snapshot, text(args, "path"));
            default -> throw new IllegalArgumentException("Unknown tool");
        };
        String output = json.write(result);
        if (output.length() > 24000) throw new IllegalArgumentException("Tool output is too large; narrow the request");
        return output;
    }
    private String text(JsonNode args, String key) {
        String value = args.path(key).asText();
        if (value.isBlank() || value.length() > 512) throw new IllegalArgumentException("Invalid " + key);
        return value;
    }
    private Object read(Snapshot snapshot, String path, int start, int count) throws IOException {
        if (start < 1 || count < 1 || count > 200) throw new IllegalArgumentException("Invalid line range");
        var lines = Files.readAllLines(snapshot.resolve(path));
        if (start > Math.max(1, lines.size())) throw new IllegalArgumentException("startLine is beyond end of file");
        var result = new ArrayList<Object>();
        for (int i = start - 1; i < Math.min(lines.size(), (long) start - 1 + count); i++)
            result.add(Map.of("line", i + 1, "text", redact(lines.get(i))));
        return Map.of("path", path, "totalLines", lines.size(), "lines", result);
    }
    private Object search(Snapshot snapshot, String query, String prefix, Runnable check) throws IOException {
        var matches = new ArrayList<Object>();
        for (var file : snapshot.files()) {
            check.run();
            if (!file.path().startsWith(prefix)) continue;
            var lines = Files.readAllLines(snapshot.resolve(file.path()));
            for (int i = 0; i < lines.size(); i++) {
                String line = redact(lines.get(i));
                if (line.contains(query)) {
                    if (matches.size() == 50) return Map.of("matches", matches, "truncated", true);
                    matches.add(Map.of("path", file.path(), "line", i + 1, "text", line));
                }
            }
        }
        return Map.of("matches", matches, "truncated", false);
    }
    private Object analyze(Snapshot snapshot, String path) throws IOException {
        if (!path.endsWith(".java")) throw new IllegalArgumentException("Expected a .java file");
        var parsed = new JavaParser(new ParserConfiguration().setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_21))
                .parse(snapshot.resolve(path));
        if (!parsed.isSuccessful() || parsed.getResult().isEmpty())
            throw new IllegalArgumentException("Cannot parse Java source: " + parsed.getProblems().stream().limit(3).map(Object::toString).toList());
        var unit = parsed.getResult().orElseThrow();
        String pkg = unit.getPackageDeclaration().map(p -> p.getNameAsString()).orElse("");
        var types = new ArrayList<Object>();
        for (TypeDeclaration<?> declaration : unit.findAll(TypeDeclaration.class)) {
            types.add(Map.of("name", declaration.getNameAsString(), "package", pkg,
                "annotations", declaration.getAnnotations().stream().map(a -> a.getNameAsString()).toList(),
                "methods", declaration.getMethods().stream().map(MethodDeclaration::getNameAsString).toList(),
                "startLine", declaration.getBegin().map(p -> p.line).orElse(1),
                "endLine", declaration.getEnd().map(p -> p.line).orElse(1)));
        }
        return Map.of("path", path, "package", pkg, "types", types,
            "imports", unit.getImports().stream().map(i -> Map.of("name", i.getNameAsString(), "wildcard", i.isAsterisk(),
                "line", i.getBegin().map(p -> p.line).orElse(1))).toList());
    }
    private String redact(String line) {
        // Best-effort masking for common configuration assignments, not a secret scanner.
        return line.replaceAll("(?i)((?:password|api[-_]?key|secret|access[-_]?token)\\s*[:=]\\s*).*", "$1[REDACTED]");
    }
}
