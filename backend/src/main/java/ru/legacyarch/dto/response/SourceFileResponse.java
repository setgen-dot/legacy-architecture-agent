package ru.legacyarch.dto.response;

import java.util.List;

public record SourceFileResponse(String path, int totalLines, List<SourceLineResponse> lines) {}
