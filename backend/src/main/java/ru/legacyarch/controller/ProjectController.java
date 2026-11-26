package ru.legacyarch.controller;

import jakarta.validation.Valid;
import java.io.IOException;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import ru.legacyarch.dto.request.CreateProjectRequest;
import ru.legacyarch.dto.request.ImportGitProjectRequest;
import ru.legacyarch.dto.request.StartAnalysisRequest;
import ru.legacyarch.dto.response.AnalysisRunResponse;
import ru.legacyarch.dto.response.ProjectResponse;
import ru.legacyarch.service.AnalysisService;
import ru.legacyarch.service.ProjectService;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/v1/projects")
public class ProjectController {

    private final ProjectService projectService;
    private final AnalysisService analysisService;

    @PostMapping
    public ResponseEntity<ProjectResponse> create(@RequestBody @Valid CreateProjectRequest request) throws IOException {
        return created(projectService.create(request));
    }

    @PostMapping(value = "/import/zip", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProjectResponse> importZip(@RequestParam String name, @RequestPart MultipartFile file)
            throws IOException {
        return created(projectService.importZip(name, file));
    }

    @PostMapping(value = "/import/git", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ProjectResponse> importGit(@RequestBody @Valid ImportGitProjectRequest request)
            throws IOException {
        return created(projectService.importGit(request));
    }

    private ResponseEntity<ProjectResponse> created(ProjectResponse response) {
        return ResponseEntity.created(URI.create("/api/v1/projects/" + response.id())).body(response);
    }

    @GetMapping
    public ResponseEntity<List<ProjectResponse>> getAll(@RequestParam(defaultValue = "0") int page) {
        return ResponseEntity.ok(projectService.getAll(page));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProjectResponse> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(projectService.getById(id));
    }

    @PostMapping("/{id}/runs")
    public ResponseEntity<AnalysisRunResponse> startAnalysis(@PathVariable UUID id, @RequestBody @Valid StartAnalysisRequest request) {
        AnalysisRunResponse response = analysisService.start(id, request);
        return ResponseEntity.accepted().location(URI.create("/api/v1/runs/" + response.id())).body(response);
    }

    @GetMapping("/{id}/runs")
    public ResponseEntity<List<AnalysisRunResponse>> getRuns(@PathVariable UUID id, @RequestParam(defaultValue = "0") int page) {
        return ResponseEntity.ok(analysisService.getByProjectId(id, page));
    }
}
