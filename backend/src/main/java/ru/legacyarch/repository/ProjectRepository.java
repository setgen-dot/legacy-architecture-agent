package ru.legacyarch.repository;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.legacyarch.entity.Project;

public interface ProjectRepository extends JpaRepository<Project, UUID> {}
