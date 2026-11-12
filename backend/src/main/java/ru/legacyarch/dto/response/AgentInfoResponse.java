package ru.legacyarch.dto.response;

import java.util.List;

public record AgentInfoResponse(
        String name,
        String version,
        String provider,
        String model,
        List<String> tools,
        AgentLimitsResponse limits
) {}
