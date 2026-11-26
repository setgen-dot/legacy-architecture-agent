package ru.legacyarch.workspace;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.*;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.legacyarch.config.AgentProperties;

@Service
@RequiredArgsConstructor
public class ProjectSourceImporter {
    private static final int MAX_ARCHIVE_BYTES = 25 * 1024 * 1024;
    private static final long MAX_EXPANDED_BYTES = 128 * 1024 * 1024;
    private static final Pattern GIT_URL = Pattern.compile(
            "https://(?:github\\.com|gitlab\\.com|bitbucket\\.org)/(?:[A-Za-z0-9_-][A-Za-z0-9_.-]*/)+[A-Za-z0-9_-][A-Za-z0-9_.-]*");

    private final AgentProperties props;
    private final WorkspaceService workspace;

    public Path newSourceDirectory() throws IOException {
        return Files.createTempDirectory(Files.createDirectories(workspace.importsRoot()), "project-").toRealPath();
    }

    public void importZip(String fileName, InputStream input, Path source) throws IOException {
        if (fileName == null || !fileName.toLowerCase(Locale.ROOT).endsWith(".zip")) {
            throw new IllegalArgumentException("Выберите ZIP-архив.");
        }
        Path archive = Files.createTempFile("project-upload-", ".zip");
        try {
            saveArchive(input, archive);
            extractArchive(archive, source);
        } finally {
            Files.deleteIfExists(archive);
        }
    }

    public void importGit(String url, Path source) throws IOException {
        if (url.length() > 1000 || !GIT_URL.matcher(url).matches()) {
            throw new IllegalArgumentException(
                    "Укажите HTTPS-ссылку на публичный репозиторий GitHub, GitLab или Bitbucket.");
        }

        Path staging = Files.createTempDirectory("project-git-");
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(45);
        try {
            runGit(staging, List.of("clone", "--depth=1", "--no-tags", "--no-checkout", "--", url, "repository"),
                    null, deadline);
            Path archive = staging.resolve("source.zip");
            runGit(staging.resolve("repository"), List.of("archive", "--format=zip", "HEAD"), archive, deadline);
            extractArchive(archive, source);
        } finally {
            deleteTree(staging);
        }
    }

    private void runGit(Path directory, List<String> args, Path output, long deadline) throws IOException {
        var builder = new ProcessBuilder("git", "-c", "http.followRedirects=false",
                "-c", "protocol.allow=never", "-c", "protocol.https.allow=always",
                "-c", "credential.helper=", "-c", "core.hooksPath=" + Path.of(directory.toString(), "disabled-hooks"));
        builder.command().addAll(args);
        builder.directory(directory.toFile()).redirectError(ProcessBuilder.Redirect.DISCARD);
        if (output == null) builder.redirectOutput(ProcessBuilder.Redirect.DISCARD);

        Map<String, String> environment = builder.environment();
        environment.keySet().removeIf(key -> key.startsWith("GIT_"));
        environment.put("GIT_CONFIG_NOSYSTEM", "1");
        environment.put("GIT_CONFIG_GLOBAL", new java.io.File(directory.toFile(), "disabled-config").getPath());
        environment.put("GIT_TERMINAL_PROMPT", "0");

        Process process;
        try {
            process = builder.start();
        } catch (IOException e) {
            throw new IllegalStateException("Для импорта нужен Git на сервере. При запуске через Docker пересоберите backend.", e);
        }
        process.onExit().orTimeout(Math.max(1, deadline - System.nanoTime()), TimeUnit.NANOSECONDS)
                .exceptionally(error -> {
                    stopGit(process);
                    return null;
                });
        try {
            if (output != null) {
                try (var input = process.getInputStream()) {
                    saveArchive(input, output);
                }
            }
            if (!process.waitFor(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS)
                    || System.nanoTime() >= deadline) {
                throw new IllegalArgumentException("Импорт Git занял больше 45 секунд.");
            }
            if (process.exitValue() != 0) {
                throw new IllegalArgumentException(
                        "Не удалось загрузить Git-репозиторий. Проверьте HTTPS-ссылку и публичный доступ.");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Git import interrupted", e);
        } finally {
            if (process.isAlive()) stopGit(process);
        }
    }

    private static void stopGit(Process process) {
        process.descendants().forEach(ProcessHandle::destroyForcibly);
        process.destroyForcibly();
    }

    private static void saveArchive(InputStream input, Path archive) throws IOException {
        try (var output = Files.newOutputStream(archive)) {
            byte[] buffer = new byte[8192];
            long total = 0;
            for (int read; (read = input.read(buffer)) != -1;) {
                total += read;
                if (total > MAX_ARCHIVE_BYTES) throw new IllegalArgumentException("Размер ZIP превышает 25 МиБ.");
                output.write(buffer, 0, read);
            }
        }
    }

    private void extractArchive(Path archive, Path source) throws IOException {
        int files = 0;
        long expanded = 0;
        long selectedBytes = 0;
        try (var zip = new ZipFile(archive.toFile())) {
            if (zip.size() > props.maxFiles() * 20L)
                throw new IllegalArgumentException("В архиве слишком много файлов и каталогов.");
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                var entry = entries.nextElement();
                Path relative = entryPath(entry.getName());
                long size = entry.getSize();
                if (size < 0 || size > MAX_EXPANDED_BYTES - expanded)
                    throw new IllegalArgumentException("Размер распакованного архива превышает 128 МиБ.");
                expanded += size;
                if (entry.isDirectory() || !isSupported(relative)) continue;

                if (++files > props.maxFiles() || size > props.maxFileBytes())
                    throw new IllegalArgumentException("Превышен лимит размера или количества исходных файлов.");
                byte[] bytes;
                try (var input = zip.getInputStream(entry)) {
                    bytes = input.readNBytes(Math.toIntExact(props.maxFileBytes() + 1));
                }
                if (bytes.length != size) throw new IllegalArgumentException("ZIP содержит файл с неверным размером.");
                selectedBytes += bytes.length;
                if (selectedBytes > props.maxProjectBytes())
                    throw new IllegalArgumentException("Превышен общий лимит размера исходников.");
                Path destination = source.resolve(relative);
                Files.createDirectories(destination.getParent());
                Files.write(destination, bytes, StandardOpenOption.CREATE_NEW);
            }
        } catch (ZipException | FileAlreadyExistsException e) {
            throw new IllegalArgumentException("ZIP повреждён или содержит конфликтующие пути.", e);
        }
        if (files == 0) throw new IllegalArgumentException("В проекте нет поддерживаемых исходных файлов.");
    }

    private static Path entryPath(String name) {
        while (name.startsWith("./")) name = name.substring(2);
        if (name.startsWith("/") || name.indexOf('\\') >= 0 || name.indexOf(':') >= 0)
            throw new IllegalArgumentException("ZIP содержит недопустимый путь.");
        Path path = Path.of(name);
        for (Path part : path) {
            if (part.toString().equals("..")) throw new IllegalArgumentException("ZIP содержит недопустимый путь.");
        }
        return path;
    }

    private static boolean isSupported(Path path) {
        for (int i = 0; i < path.getNameCount() - 1; i++) {
            if (WorkspaceService.isExcludedDirectory(path.getName(i).toString())) return false;
        }
        return WorkspaceService.isSupportedFile(path.getFileName().toString());
    }

    public static void deleteTree(Path directory) throws IOException {
        try (var paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
        }
    }
}
