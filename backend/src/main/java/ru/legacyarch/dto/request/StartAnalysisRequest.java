package ru.legacyarch.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record StartAnalysisRequest(
        @NotBlank(message = "Задача исследования обязательна")
        @Size(max = 4000, message = "Задача должна содержать не более 4000 символов")
        String task
) {}
