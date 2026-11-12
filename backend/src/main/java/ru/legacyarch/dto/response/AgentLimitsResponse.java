package ru.legacyarch.dto.response;

public record AgentLimitsResponse(
        int maxSteps,
        int maxToolCalls,
        int timeoutSeconds,
        int maxContextChars,
        long maxTotalTokens
) {}
