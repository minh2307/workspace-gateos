package com.smartpark.domain.chat.service;

import com.smartpark.ai.config.AiProviderProperties;
import com.smartpark.common.exception.BusinessException;
import com.smartpark.common.exception.ResourceNotFoundException;
import com.smartpark.domain.auth.entity.User;
import com.smartpark.domain.chat.config.ChatProperties;
import com.smartpark.domain.chat.dto.ChatDto;
import com.smartpark.domain.chat.entity.ChatMessageEntity;
import com.smartpark.domain.chat.entity.ChatSessionEntity;
import com.smartpark.domain.chat.model.ChatContext;
import com.smartpark.domain.chat.model.ChatGeminiResult;
import com.smartpark.domain.chat.model.ChatEnums.ChatMode;
import com.smartpark.domain.chat.model.ChatEnums.MessageRole;
import com.smartpark.domain.chat.model.ChatEnums.SessionStatus;
import com.smartpark.domain.chat.repository.ChatMessageRepository;
import com.smartpark.domain.chat.repository.ChatSessionRepository;
import com.smartpark.security.CurrentUserService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import reactor.core.Disposable;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/** SSE bridge for Spring AI 1.0.0-M4's ChatClient.stream().content() Flux. */
@Service @RequiredArgsConstructor @Slf4j
public class ChatStreamingService {
    private static final long STREAM_TIMEOUT_MS = 65_000;
    private final ChatSessionRepository sessions;
    private final ChatMessageRepository messages;
    private final CurrentUserService currentUserService;
    private final PromptInjectionGuard injectionGuard;
    private final SensitiveDataRedactor redactor;
    private final ChatRateLimiter rateLimiter;
    private final ChatContextBuilder contextBuilder;
    private final PromptBuilder promptBuilder;
    private final CustomerAnswerService customerAnswers;
    private final ChatProperties properties;
    private final ChatAuditService audit;
    private final ChatClient.Builder chatClientBuilder;
    private final AiProviderProperties aiProperties;
    private final ChatMetrics metrics;
    private final ChatDiagnosticsState diagnostics;

    public SseEmitter stream(ChatDto.Request input) {
        if (!properties.isEnabled()) throw new BusinessException("CHAT_DISABLED", "Chatbot is disabled");
        User user = currentUserService.currentUser();
        authorize(input.mode());
        rateLimiter.check(user.getId(), currentUserService.isAdmin());
        String question = sanitize(input.question());
        ChatSessionEntity session = resolveSession(input.sessionCode(), input.mode(), question, user);
        List<ChatMessageEntity> recent = recent(session.getId(), properties.getMemoryMessages());
        save(session, MessageRole.USER, question, null, false);
        return begin(question, input.mode(), session, recent, user.getId());
    }

    public SseEmitter streamPublic(ChatDto.PublicRequest input) {
        if (!properties.isEnabled()) throw new BusinessException("CHAT_DISABLED", "Chatbot is disabled");
        return begin(sanitize(input.question()), ChatMode.CUSTOMER, null, List.of(), null);
    }

    private SseEmitter begin(String question, ChatMode mode, ChatSessionEntity session,
                             List<ChatMessageEntity> recent, Long userId) {
        long started = System.nanoTime();
        SseEmitter emitter = new SseEmitter(STREAM_TIMEOUT_MS);
        AtomicReference<Disposable> subscription = new AtomicReference<>();
        AtomicBoolean closed = new AtomicBoolean(false);
        emitter.onCompletion(() -> dispose(subscription));
        emitter.onTimeout(() -> { dispose(subscription); completeSilently(emitter); });
        emitter.onError(error -> dispose(subscription));
        try {
            send(emitter, "stage", Map.of("stage", "retrieval", "message", "Đang tìm thông tin…"));
            long retrievalStarted = System.nanoTime();
            ChatContext context = contextBuilder.build(mode, question);
            long retrievalNanos = System.nanoTime() - retrievalStarted;
            Optional<ChatGeminiResult> fast = mode == ChatMode.CUSTOMER || mode == ChatMode.KNOWLEDGE
                    ? customerAnswers.answer(question, context) : Optional.empty();
            if (fast.isPresent()) {
                sendAnswerChunks(emitter, fast.get().answer());
                finish(emitter, session, mode, fast.get(), fast.get().citations(), userId, closed,
                        started, retrievalNanos, 0, 0, 0);
                return emitter;
            }
            send(emitter, "stage", Map.of("stage", "model", "message", "Đang soạn câu trả lời…"));
            long promptStarted = System.nanoTime();
            String prompt = promptBuilder.build(mode, question, context,
                    session == null ? null : session.getSummary(), recent);
            long promptNanos = System.nanoTime() - promptStarted;
            long modelStarted = System.nanoTime();
            String system = promptBuilder.systemInstruction()
                    + "\nChỉ trả về nội dung câu trả lời, không JSON, không Markdown, không phần suy nghĩ.";
            StringBuilder answer = new StringBuilder();
            Disposable disposable = chatClientBuilder.build().prompt().system(system).user(prompt).stream().content()
                    .subscribe(token -> {
                        if (closed.get() || token == null || token.isEmpty()) return;
                        answer.append(token);
                        try { send(emitter, "token", Map.of("content", token)); }
                        catch (IOException disconnected) { closed.set(true); dispose(subscription); }
                    }, error -> {
                        if (closed.compareAndSet(false, true)) {
                            log.warn("chat_stream_failed provider={} category={}", aiProperties.getPrimary(), error.getClass().getSimpleName());
                            try { send(emitter, "error", Map.of("code", "AI_STREAM_FAILED",
                                    "message", "Luồng trả lời bị gián đoạn. Vui lòng thử lại.", "retryable", true)); }
                            catch (IOException ignored) { }
                            completeSilently(emitter);
                        }
                    }, () -> {
                        if (closed.get()) return;
                        String content = sanitizeAnswer(answer.toString());
                        if (content.isBlank()) {
                            try { send(emitter, "error", Map.of("code", "EMPTY_AI_RESPONSE",
                                    "message", "Trợ lý chưa tạo được câu trả lời. Vui lòng thử lại.", "retryable", true)); }
                            catch (IOException ignored) { }
                            closed.set(true); completeSilently(emitter); return;
                        }
                        ChatGeminiResult result = new ChatGeminiResult(content, !context.sources().isEmpty(),
                                context.sources(), 0, 0, aiProperties.getOllamaChatModel(), aiProperties.getPrimary());
                        finish(emitter, session, mode, result, context.sources(), userId, closed,
                                started, retrievalNanos, promptNanos, prompt.length(), System.nanoTime() - modelStarted);
                    });
            subscription.set(disposable);
        } catch (RuntimeException | IOException failure) {
            completeSilently(emitter);
            throw failure instanceof RuntimeException runtime ? runtime : new IllegalStateException(failure);
        }
        return emitter;
    }

    private void finish(SseEmitter emitter, ChatSessionEntity session, ChatMode mode, ChatGeminiResult result,
                        List<String> sources, Long userId, AtomicBoolean closed, long started,
                        long retrievalNanos, long promptNanos, int promptCharacters, long modelNanos) {
        if (!closed.compareAndSet(false, true)) return;
        LocalDateTime now = LocalDateTime.now();
        if (session != null) {
            save(session, MessageRole.ASSISTANT, result.answer(), result.model(), result.grounded());
            session.setUpdatedAt(now); sessions.save(session);
            audit.record("CHAT_CREATED", userId, session.getId(), mode, "SUCCESS");
            if (mode != ChatMode.CUSTOMER) audit.record("CHAT_ADMIN_QUERY", userId, session.getId(), mode, "SUCCESS");
        }
        long totalNanos = System.nanoTime() - started;
        metrics.duration(totalNanos); metrics.stage("retrieval", retrievalNanos);
        metrics.stage("prompt", promptNanos); metrics.stage("model", modelNanos);
        metrics.prompt(promptCharacters); metrics.retrieved(sources.size());
        diagnostics.record(new ChatDiagnosticsState.Snapshot(0, 0, ms(retrievalNanos), ms(promptNanos),
                promptCharacters, promptCharacters / 4, ms(modelNanos), 0, ms(totalNanos), sources.size(),
                Objects.toString(result.provider(), "unknown"), Objects.toString(result.model(), "unknown"),
                "SUCCESS_STREAM", java.time.Instant.now()));
        ChatDto.Response response = new ChatDto.Response(session == null ? null : session.getSessionCode(), mode,
                result.answer(), result.grounded(), false, result.provider(), result.model(), sources,
                result.promptTokens(), result.responseTokens(), now, "AVAILABLE");
        try { send(emitter, "complete", response); }
        catch (IOException ignored) { }
        completeSilently(emitter);
    }

    private void sendAnswerChunks(SseEmitter emitter, String answer) throws IOException {
        String[] chunks = answer.split("(?<=\\s)");
        for (String chunk : chunks) send(emitter, "token", Map.of("content", chunk));
    }

    private void send(SseEmitter emitter, String event, Object data) throws IOException {
        emitter.send(SseEmitter.event().name(event).data(data));
    }

    private String sanitize(String question) {
        return redactor.redact(injectionGuard.validateAndSanitize(question));
    }

    private String sanitizeAnswer(String value) {
        return value.replaceAll("(?is)<script[^>]*>.*?</script>", "")
                .replaceAll("(?i)(api[_ -]?key|password|jwt|secret)\\s*[:=]\\s*\\S+", "$1: [REDACTED]").trim();
    }

    private void authorize(ChatMode mode) {
        if (mode != ChatMode.CUSTOMER && !currentUserService.isAdmin())
            throw new BusinessException(HttpStatus.FORBIDDEN, "CHAT_MODE_FORBIDDEN", "Bạn không có quyền dùng chế độ quản trị.");
        if (!currentUserService.isAdmin() && !currentUserService.isCustomer())
            throw new BusinessException(HttpStatus.FORBIDDEN, "CHAT_ROLE_FORBIDDEN", "Vai trò hiện tại không được dùng trợ lý.");
    }

    private ChatSessionEntity resolveSession(String code, ChatMode mode, String question, User user) {
        if (code != null && !code.isBlank()) {
            ChatSessionEntity found = sessions.findBySessionCodeAndUserId(code, user.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Chat session", code));
            if (found.getMode() != mode) throw new BusinessException("CHAT_MODE_MISMATCH", "Không thể đổi mode của phiên chat.");
            return found;
        }
        LocalDateTime now = LocalDateTime.now();
        return sessions.save(ChatSessionEntity.builder().sessionCode("CHAT-" + UUID.randomUUID().toString().toUpperCase())
                .user(user).mode(mode).title(clip(question, 150)).status(SessionStatus.ACTIVE)
                .createdAt(now).updatedAt(now).build());
    }

    private List<ChatMessageEntity> recent(Long sessionId, int limit) {
        List<ChatMessageEntity> result = new ArrayList<>(messages.findBySessionIdOrderByCreatedAtDescIdDesc(
                sessionId, PageRequest.of(0, limit)));
        Collections.reverse(result); return result;
    }

    private void save(ChatSessionEntity session, MessageRole role, String content, String model, boolean grounded) {
        messages.save(ChatMessageEntity.builder().session(session).senderRole(role).content(content).modelName(model)
                .grounded(grounded).fallbackUsed(false).createdAt(LocalDateTime.now()).build());
    }

    private String clip(String value, int max) { return value.length() <= max ? value : value.substring(0, max); }
    private long ms(long nanos) { return java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(Math.max(0, nanos)); }
    private void dispose(AtomicReference<Disposable> reference) { Disposable value = reference.get(); if (value != null) value.dispose(); }
    private void completeSilently(SseEmitter emitter) { try { emitter.complete(); } catch (RuntimeException ignored) { } }
}
