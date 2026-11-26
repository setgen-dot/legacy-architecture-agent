package ru.legacyarch.config;

import java.util.concurrent.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import ru.legacyarch.agent.*;
import ru.legacyarch.util.JsonCodec;

@Configuration
public class AgentConfiguration {
    @Bean public ModelGateway modelGateway(AgentProperties props, JsonCodec json,
            @Value("${DEEPSEEK_API_KEY:}") String deepSeekKey) {
        return switch (props.model().provider()) {
            case "demo" -> new DemoModelGateway(json);
            case "openai" -> new SpringAiModelGateway(props.model());
            case "deepseek" -> new SpringAiModelGateway(new AgentProperties.Model(
                    props.model().provider(), props.model().name(), deepSeekKey, props.model().baseUrl()));
            default -> throw new IllegalArgumentException("Supported LLM_PROVIDER values: demo, openai, deepseek");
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
