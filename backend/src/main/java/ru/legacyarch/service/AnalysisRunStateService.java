package ru.legacyarch.service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.legacyarch.entity.AnalysisRun;
import ru.legacyarch.entity.AnalysisRun.Status;
import ru.legacyarch.exception.AnalysisRunNotFoundException;
import ru.legacyarch.repository.AnalysisRunRepository;

import static ru.legacyarch.entity.AnalysisRun.Status.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AnalysisRunStateService {

    private final AnalysisRunRepository runRepository;

    public AnalysisRun getById(UUID id) {
        return runRepository.findById(id).orElseThrow(() -> new AnalysisRunNotFoundException(id));
    }

    private AnalysisRun getLockedById(UUID id) {
        return runRepository.findLocked(id).orElseThrow(() -> new AnalysisRunNotFoundException(id));
    }

    @Transactional
    public boolean begin(UUID id) {
        AnalysisRun run = getLockedById(id);
        if (run.getStatus() != QUEUED) {
            return false;
        }
        run.setStatus(RUNNING);
        run.setStartedAt(Instant.now());
        return true;
    }

    @Transactional
    public AnalysisRun cancel(UUID id) {
        AnalysisRun run = getLockedById(id);
        if (!run.isTerminal()) {
            run.setCancelRequested(true);
            if (run.getStatus() == QUEUED) {
                run.setStatus(CANCELLED);
                run.setFinishedAt(Instant.now());
            }
        }
        return run;
    }

    @Transactional
    public void saveSnapshotHash(UUID id, String hash) {
        getLockedById(id).setSnapshotHash(hash);
    }

    @Transactional
    public void addTokenUsage(UUID id, long input, long output) {
        AnalysisRun run = getLockedById(id);
        run.setInputTokens(run.getInputTokens() + input);
        run.setOutputTokens(run.getOutputTokens() + output);
    }

    @Transactional
    public void finish(UUID id, Status status, String result, String error) {
        AnalysisRun run = getLockedById(id);
        if (run.isTerminal()) {
            return;
        }
        run.setStatus(run.isCancelRequested() ? CANCELLED : status);
        run.setResultJson(run.getStatus() == COMPLETED ? result : null);
        run.setError(error);
        run.setFinishedAt(Instant.now());
    }

    @Transactional
    public void recoverInterrupted() {
        for (AnalysisRun run : runRepository.findByStatusIn(List.of(QUEUED, RUNNING))) {
            run.setStatus(FAILED);
            run.setFinishedAt(Instant.now());
            run.setError("Application restarted before this run finished. Create a new run.");
        }
    }
}
