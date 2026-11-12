package ru.legacyarch;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import ru.legacyarch.config.AgentProperties;

@SpringBootApplication
@EnableConfigurationProperties(AgentProperties.class)
public class LegacyArchitectureApplication {
    public static void main(String[] args) {
        SpringApplication.run(LegacyArchitectureApplication.class, args);
    }
}
