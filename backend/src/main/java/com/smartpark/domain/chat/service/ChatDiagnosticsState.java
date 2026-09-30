package com.smartpark.domain.chat.service;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;

@Component
public class ChatDiagnosticsState {
    public record Snapshot(long authenticationDurationMs, long sessionLoadDurationMs,
                           long retrievalDurationMs, long promptBuildDurationMs,
                           int promptCharacterCount, int estimatedPromptTokenCount,
                           long modelDurationMs, long responseMappingDurationMs,
                           long totalDurationMs, int retrievedDocumentCount,
                           String provider, String model, String outcome, Instant recordedAt) {
        public static Snapshot empty() {
            return new Snapshot(0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                    "unknown", "unknown", "NO_REQUEST", Instant.EPOCH);
        }
    }

    private final AtomicReference<Snapshot> last = new AtomicReference<>(Snapshot.empty());

    public Snapshot last() { return last.get(); }
    public void record(Snapshot snapshot) { last.set(snapshot); }
}
