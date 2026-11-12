package ru.legacyarch.config;

import java.util.concurrent.*;
import org.springframework.context.annotation.*;
import ru.legacyarch.agent.*;
import ru.legacyarch.util.JsonCodec;

@Configuration
public class AgentConfiguration {
    @Bean public ModelGateway modelGateway(AgentProperties props, JsonCodec json) {
        return switch (props.model().provider()) {
            case "demo" -> new DemoModelGateway(json);
            case "openai" -> new SpringAiModelGateway(props.model());
            default -> throw new IllegalArgumentException("Supported LLM_PROVIDER values: demo, openai");
        };
    }
    @Bean(destroyMethod = "shutdownNow") public ThreadPoolExecutor analysisExecutor() {
        return new ThreadPoolExecutor(1, 1, 0, TimeUnit.SECONDS, new ArrayBlockingQueue<>(8),
            Thread.ofPlatform().name("analysis-worker-", 0).factory(), new ThreadPoolExecutor.AbortPolicy());
    }
    @Bean(destroyMethod = "shutdownNow") public ExecutorService modelExecutor() {
        return Executors.newThreadPerTaskExecutor(Thread.ofVirtual().name("model-call-", 0).factory());
    }
}
