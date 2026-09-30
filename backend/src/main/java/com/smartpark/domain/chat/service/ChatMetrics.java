package com.smartpark.domain.chat.service;

import io.micrometer.core.instrument.*;
import org.springframework.stereotype.Component;
import java.time.Duration;

@Component
public class ChatMetrics {
    private final MeterRegistry registry;
    public ChatMetrics(MeterRegistry registry) {
        this.registry = registry;
        for (String name : new String[]{"chat_requests", "chat_success", "chat_failure", "prompt_tokens",
                "response_tokens", "cache_hit", "cache_miss"}) registry.counter(name);
        Timer.builder("chat_duration").register(registry);
        for (String stage : new String[]{"authentication", "session", "retrieval", "prompt", "model", "mapping"})
            Timer.builder("chat_stage_duration").tag("stage", stage).register(registry);
        DistributionSummary.builder("chat_prompt_characters").register(registry);
        DistributionSummary.builder("chat_retrieved_documents").register(registry);
    }
    public void request(String mode) { registry.counter("chat_requests", "mode", mode).increment(); }
    public void success(String mode) { registry.counter("chat_success", "mode", mode).increment(); }
    public void failure(String code) { registry.counter("chat_failure", "code", code).increment(); }
    public void tokens(int prompt, int response) {
        registry.counter("prompt_tokens").increment(Math.max(0, prompt));
        registry.counter("response_tokens").increment(Math.max(0, response));
    }
    public void cache(boolean hit) { registry.counter(hit ? "cache_hit" : "cache_miss").increment(); }
    public void duration(long nanos) { registry.timer("chat_duration").record(Duration.ofNanos(nanos)); }
    public void stage(String stage, long nanos) {
        registry.timer("chat_stage_duration", "stage", stage).record(Duration.ofNanos(Math.max(0, nanos)));
    }
    public void prompt(int characters) { registry.summary("chat_prompt_characters").record(Math.max(0, characters)); }
    public void retrieved(int documents) { registry.summary("chat_retrieved_documents").record(Math.max(0, documents)); }
}
