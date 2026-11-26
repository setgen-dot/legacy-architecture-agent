package ru.legacyarch.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ImportGitProjectRequest(
        @NotBlank(message = "Название проекта обязательно")
        @Size(max = 120, message = "Название проекта должно содержать не более 120 символов")
        String name,

        @NotBlank(message = "Ссылка на репозиторий обязательна")
        @Size(max = 1000, message = "Ссылка должна содержать не более 1000 символов")
        String url
) {}
