package ru.legacyarch.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import ru.legacyarch.agent.AgentHarness;
import ru.legacyarch.config.AgentProperties;
import ru.legacyarch.util.JsonCodec;
import ru.legacyarch.entity.AgentStep;
import ru.legacyarch.entity.AnalysisRun;
import ru.legacyarch.entity.Project;
import ru.legacyarch.exception.AnalysisQueueFullException;
import ru.legacyarch.exception.ApplicationInitializingException;
import ru.legacyarch.repository.AnalysisRunRepository;
import ru.legacyarch.repository.AgentStepRepository;
import ru.legacyarch.workspace.WorkspaceService;

import static ru.legacyarch.entity.AnalysisRun.Status.COMPLETED;
import static ru.legacyarch.entity.AnalysisRun.Status.FAILED;

@Service
@Slf4j
@RequiredArgsConstructor
public class AgentExecutionService {

    private final AnalysisRunRepository runRepository;
    private final AgentStepRepository stepRepository;
    private final AnalysisRunStateService stateService;
    private final WorkspaceService workspaceService;
    private final AgentHarness agentHarness;
    private final AgentProperties properties;
    private final ThreadPoolExecutor analysisExecutor;
    private final JsonCodec jsonCodec;
    private final AtomicBoolean ready = new AtomicBoolean();

    @EventListener(ApplicationReadyEvent.class)
    public void initialize() throws IOException {
        Files.createDirectories(properties.repositoriesRoot());
        Files.createDirectories(properties.snapshotsRoot());
        stateService.recoverInterrupted();
        ready.set(true);
    }

    public AnalysisRun submit(Project project, String task) {
        if (!ready.get()) {
            throw new ApplicationInitializingException();
        }
        String model = properties.model().provider().equals("demo")
                ? "deterministic-demo" : properties.model().name();
        AnalysisRun run = AnalysisRun.builder()
                .projectId(project.getId())
                .task(task)
                .provider(properties.model().provider())
                .modelName(model)
                .build();

        // This repository transaction must commit before the worker can read the run.
        AnalysisRun savedRun = runRepository.save(run);
        try {
            analysisExecutor.execute(() -> execute(savedRun.getId(), project.getSourcePath()));
        } catch (RejectedExecutionException exception) {
            stateService.finish(savedRun.getId(), FAILED, null, "Analysis queue is full");
            throw new AnalysisQueueFullException();
        }
        return savedRun;
    }

    private void execute(UUID id, String sourcePath) {
        if (!stateService.begin(id)) {
            return;
        }
        AgentHarness.Journal journal = new PersistentJournal(id);
        BooleanSupplier cancelled = () -> stateService.getById(id).isCancelRequested();
        long deadline = agentHarness.deadline();

        try {
            WorkspaceService.Snapshot snapshot = workspaceService.snapshot(
                    Path.of(sourcePath), id, () -> AgentHarness.check(cancelled, deadline));
            Files.writeString(snapshot.root().getParent().resolve("manifest.json"),
                    jsonCodec.write(snapshot.files()), StandardOpenOption.CREATE_NEW);
            stateService.saveSnapshotHash(id, snapshot.hash());

            String result = agentHarness.run(snapshot, stateService.getById(id).getTask(), journal, cancelled, deadline);
            stateService.finish(id, COMPLETED, result, null);
        } catch (AgentHarness.Halt halt) {
            journal.event("STOP", null, null, jsonCodec.write(Map.of("reason", halt.getMessage())), false);
            stateService.finish(id, halt.status(), null, halt.getMessage());
        } catch (Exception exception) {
            log.warn("Analysis {} failed: {}", id, exception.getClass().getSimpleName());
            String error = exception instanceof IllegalArgumentException || exception instanceof IllegalStateException
                    ? exception.getMessage() : "Analysis failed: " + exception.getClass().getSimpleName();
            stateService.finish(id, FAILED, null, error);
        }
    }

    @RequiredArgsConstructor
    private class PersistentJournal implements AgentHarness.Journal {

        private final UUID runId;
        private int sequence;

        @Override
        public void event(String kind, String tool, String input, String output, boolean success) {
            AgentStep step = AgentStep.builder()
                    .runId(runId)
                    .sequenceNumber(++sequence)
                    .kind(kind)
                    .toolName(tool)
                    .inputJson(input)
                    .outputJson(output)
                    .success(success)
                    .build();
            stepRepository.save(step);
        }

        @Override
        public void usage(long inputTokens, long outputTokens) {
            stateService.addTokenUsage(runId, inputTokens, outputTokens);
        }
    }
}
