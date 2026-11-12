package ru.legacyarch.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateProjectRequest(
        @NotBlank(message = "Название проекта обязательно")
        @Size(max = 120, message = "Название проекта должно содержать не более 120 символов")
        String name,

        @NotBlank(message = "Путь к проекту обязателен")
        @Size(max = 1000, message = "Путь должен содержать не более 1000 символов")
        String path
) {}
