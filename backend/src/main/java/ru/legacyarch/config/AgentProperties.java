package ru.legacyarch.config;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "app")
public record AgentProperties(Path repositoriesRoot, Path snapshotsRoot, int maxFiles,
        long maxFileBytes, long maxProjectBytes, int maxSteps, int maxToolCalls,
        int timeoutSeconds, int maxContextChars, long maxTotalTokens, Model model) {
    public record Model(String provider, String name, String apiKey, String baseUrl) {}
}
