package ru.legacyarch.controller;

import java.io.IOException;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import ru.legacyarch.dto.response.AgentStepResponse;
import ru.legacyarch.dto.response.AnalysisRunResponse;
import ru.legacyarch.dto.response.SourceFileResponse;
import ru.legacyarch.service.AnalysisService;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/runs")
public class AnalysisController {

    private final AnalysisService analysisService;

    @GetMapping("/{id}")
    public ResponseEntity<AnalysisRunResponse> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(analysisService.getById(id));
    }

    @PostMapping("/{id}/cancel")
    public ResponseEntity<AnalysisRunResponse> cancel(@PathVariable UUID id) {
        return ResponseEntity.ok(analysisService.cancel(id));
    }

    @GetMapping("/{id}/steps")
    public ResponseEntity<List<AgentStepResponse>> getSteps(@PathVariable UUID id) {
        return ResponseEntity.ok(analysisService.getSteps(id));
    }

    @GetMapping("/{id}/source")
    public ResponseEntity<SourceFileResponse> getSource(@PathVariable UUID id, @RequestParam String path,
            @RequestParam(defaultValue = "1") int startLine, @RequestParam(defaultValue = "100") int maxLines) throws IOException {
        return ResponseEntity.ok(analysisService.getSource(id, path, startLine, maxLines));
    }

    @GetMapping(value = "/{id}/report", produces = "text/markdown;charset=UTF-8")
    public ResponseEntity<String> getReport(@PathVariable UUID id) {
        return ResponseEntity.ok(analysisService.getReport(id));
    }
}
