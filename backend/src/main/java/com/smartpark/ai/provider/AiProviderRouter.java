package com.smartpark.ai.provider;

import com.smartpark.ai.config.AiProviderProperties;
import org.springframework.stereotype.Component;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class AiProviderRouter {
    private final AiProviderProperties properties; private final Map<String, AiProvider> providers;
    public AiProviderRouter(AiProviderProperties properties, List<AiProvider> providers) {
        this.properties = properties; this.providers = providers.stream().collect(Collectors.toMap(p -> p.id().toLowerCase(Locale.ROOT), Function.identity()));
    }
    public AiProvider.AiProviderResult generate(AiProvider.AiProviderRequest request) {
        AiProvider primary = provider(properties.getPrimary());
        try { return withProvider(primary.generate(request), primary.id()); }
        catch (AiProviderException failure) {
            if (!failure.isRetryable() || properties.getFallback().isBlank() || properties.getFallback().equalsIgnoreCase(primary.id())) throw failure;
            AiProvider fallback = provider(properties.getFallback());
            return withProvider(fallback.generate(request), fallback.id());
        }
    }
    public boolean isConfigured() { return provider(properties.getPrimary()).configured(); }
    public String primaryId() { return provider(properties.getPrimary()).id(); }
    private AiProvider provider(String name) {
        AiProvider provider = providers.get(name.toLowerCase(Locale.ROOT));
        if (provider == null) throw new AiProviderException("AI_PROVIDER_NOT_CONFIGURED", "Configured AI provider is unavailable", false);
        return provider;
    }
    private AiProvider.AiProviderResult withProvider(AiProvider.AiProviderResult result, String provider) {
        return result.provider() == null
                ? new AiProvider.AiProviderResult(result.text(), result.model(), provider)
                : result;
    }
}
