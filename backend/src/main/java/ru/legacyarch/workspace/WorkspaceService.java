package ru.legacyarch.workspace;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.legacyarch.config.AgentProperties;

@Service
@RequiredArgsConstructor
public class WorkspaceService {
    private static final Set<String> IGNORED = Set.of(".git", ".idea", ".gradle", "target", "build", "node_modules", "data", ".mvn");
    private static final Set<String> EXTENSIONS = Set.of("java", "xml", "yml", "yaml", "properties", "md", "sql", "gradle", "kts", "txt", "json", "toml");
    private final AgentProperties props;

    public Path resolveProject(String relative) throws IOException {
        if (relative == null || relative.isBlank() || Path.of(relative).isAbsolute())
            throw new IllegalArgumentException("Project path must be relative to REPOSITORIES_ROOT");
        Path root = props.repositoriesRoot().toRealPath();
        Path source = root.resolve(relative).normalize();
        if (!source.startsWith(root)) throw new IllegalArgumentException("Project path escapes repository root");
        if (!Files.isDirectory(source, LinkOption.NOFOLLOW_LINKS)) throw new IllegalArgumentException("Project directory does not exist");
        source = source.toRealPath();
        if (!source.startsWith(root)) throw new IllegalArgumentException("Project path escapes repository root");
        return source;
    }

    public Path importsRoot() {
        return props.snapshotsRoot().toAbsolutePath().normalize().resolveSibling("imports");
    }

    static boolean isExcludedDirectory(String name) {
        return IGNORED.contains(name);
    }

    static boolean isSupportedFile(String name) {
        int dot = name.lastIndexOf('.');
        return !name.startsWith(".") && dot >= 0
                && EXTENSIONS.contains(name.substring(dot + 1).toLowerCase(Locale.ROOT));
    }

    public Snapshot snapshot(Path source, UUID runId, Runnable check) throws IOException {
        Path root = props.repositoriesRoot().toRealPath();
        source = source.toRealPath();
        Path imports = importsRoot();
        boolean imported = Files.isDirectory(imports, LinkOption.NOFOLLOW_LINKS)
                && source.startsWith(imports.toRealPath());
        if (!source.startsWith(root) && !imported)
            throw new IllegalArgumentException("Project is outside repository root");
        Path storage = props.snapshotsRoot().toAbsolutePath().normalize();
        if (storage.startsWith(source) || source.startsWith(storage))
            throw new IllegalArgumentException("Snapshot storage and project directory must not overlap");
        Path destination = storage.resolve(runId.toString()).resolve("source");
        Files.createDirectories(destination);
        var manifest = new ArrayList<SourceFile>();
        Path sourceRoot = source;
        long[] totalBytes = {0};
        int[] visited = {0};
        Files.walkFileTree(sourceRoot, new SimpleFileVisitor<>() {
            @Override public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                check.run();
                if (++visited[0] > props.maxFiles() * 20L) throw new IllegalArgumentException("Project has too many filesystem entries");
                return !dir.equals(sourceRoot) && (isExcludedDirectory(dir.getFileName().toString()) || Files.isSymbolicLink(dir))
                        ? FileVisitResult.SKIP_SUBTREE : FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                check.run();
                if (++visited[0] > props.maxFiles() * 20L) throw new IllegalArgumentException("Project has too many filesystem entries");
                if (Files.isSymbolicLink(file) || !attrs.isRegularFile()
                        || !isSupportedFile(file.getFileName().toString())) return FileVisitResult.CONTINUE;
                if (manifest.size() >= props.maxFiles()) throw new IllegalArgumentException("Project exceeds max-files limit");
                if (attrs.size() > props.maxFileBytes()) throw new IllegalArgumentException("File exceeds size limit: " + sourceRoot.relativize(file));
                byte[] bytes;
                // Bound the actual read, even if the source changes after the size check.
                try (var input = Files.newInputStream(file, LinkOption.NOFOLLOW_LINKS)) {
                    bytes = input.readNBytes(Math.toIntExact(props.maxFileBytes() + 1));
                }
                if (bytes.length > props.maxFileBytes()) throw new IllegalArgumentException("File exceeds size limit");
                totalBytes[0] += bytes.length;
                if (totalBytes[0] > props.maxProjectBytes()) throw new IllegalArgumentException("Project exceeds total size limit");
                String relative = sourceRoot.relativize(file).toString().replace('\\', '/');
                Path copy = destination.resolve(relative);
                Files.createDirectories(copy.getParent());
                Files.write(copy, bytes, StandardOpenOption.CREATE_NEW);
                manifest.add(new SourceFile(relative, bytes.length, sha256(bytes)));
                return FileVisitResult.CONTINUE;
            }
        });
        manifest.sort(Comparator.comparing(SourceFile::path));
        if (manifest.isEmpty()) throw new IllegalArgumentException("No supported source files found");
        StringBuilder fingerprint = new StringBuilder();
        for (var file : manifest) fingerprint.append(file.path()).append('\0').append(file.sha256()).append('\n');
        return new Snapshot(destination.toRealPath(), List.copyOf(manifest), sha256(fingerprint.toString().getBytes(StandardCharsets.UTF_8)));
    }

    public static String sha256(byte[] bytes) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)); }
        catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    public record SourceFile(String path, long bytes, String sha256) {}
    public record Snapshot(Path root, List<SourceFile> files, String hash) {
        public Path resolve(String relative) throws IOException {
            if (relative == null || relative.isBlank() || Path.of(relative).isAbsolute()) throw new IllegalArgumentException("Expected a relative file path");
            Path normalized = root.resolve(relative).normalize();
            if (!normalized.startsWith(root) || !Files.isRegularFile(normalized, LinkOption.NOFOLLOW_LINKS))
                throw new IllegalArgumentException("File is outside snapshot or does not exist");
            Path real = normalized.toRealPath();
            String name = root.relativize(real).toString().replace('\\', '/');
            if (!real.startsWith(root) || files.stream().noneMatch(f -> f.path().equals(name)))
                throw new IllegalArgumentException("File is outside snapshot manifest");
            return real;
        }
    }
}
