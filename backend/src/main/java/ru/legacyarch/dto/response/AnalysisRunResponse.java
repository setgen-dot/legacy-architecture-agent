package ru.legacyarch.dto.response;

import java.time.Instant;
import java.util.UUID;
import ru.legacyarch.entity.AnalysisRun.Status;

public record AnalysisRunResponse(
        UUID id,
        UUID projectId,
        String task,
        Status status,
        String provider,
        String model,
        Instant createdAt,
        Instant startedAt,
        Instant finishedAt,
        boolean cancelRequested,
        String snapshotHash,
        Object result,
        String error,
        long inputTokens,
        long outputTokens
) {}
