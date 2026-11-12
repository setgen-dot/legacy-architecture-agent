package ru.legacyarch.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "analysis_runs")
public class AnalysisRun {

    public enum Status {
        QUEUED, RUNNING, COMPLETED, CANCELLED, LIMIT_REACHED, FAILED
    }

    @Id
    @Builder.Default
    private UUID id = UUID.randomUUID();

    @Column(name = "project_id", nullable = false)
    private UUID projectId;

    @Column(nullable = false, columnDefinition = "text")
    private String task;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    @Builder.Default
    private Status status = Status.QUEUED;

    @Column(name = "model_name", nullable = false, length = 120)
    private String modelName;

    @Column(nullable = false, length = 32)
    private String provider;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    @Column(name = "cancel_requested", nullable = false)
    private boolean cancelRequested;

    @Column(name = "snapshot_hash", length = 64)
    private String snapshotHash;

    @Column(name = "result_json", columnDefinition = "text")
    private String resultJson;

    @Column(columnDefinition = "text")
    private String error;

    @Column(name = "input_tokens", nullable = false)
    private long inputTokens;

    @Column(name = "output_tokens", nullable = false)
    private long outputTokens;

    public boolean isTerminal() {
        return status != Status.QUEUED && status != Status.RUNNING;
    }
}
