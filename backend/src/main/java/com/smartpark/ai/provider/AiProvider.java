package com.smartpark.ai.provider;

import java.util.Map;

/** Provider-neutral, server-side-only structured generation contract. */
public interface AiProvider {
    String id();
    boolean configured();
    AiProviderResult generate(AiProviderRequest request);

    record AiProviderRequest(String systemInstruction, String prompt, Map<String, Object> responseSchema, String requestId) { }
    record AiProviderResult(String text, String model, String provider) {
        public AiProviderResult(String text, String model) {
            this(text, model, null);
        }
    }
}
