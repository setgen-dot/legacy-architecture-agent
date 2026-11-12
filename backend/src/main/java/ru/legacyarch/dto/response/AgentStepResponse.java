package ru.legacyarch.dto.response;

import java.time.Instant;

public record AgentStepResponse(
        int sequence,
        String kind,
        String tool,
        Object input,
        Object output,
        boolean success,
        Instant createdAt
) {}
