package com.smartpark.domain.chat.service;

import com.smartpark.common.exception.*;
import com.smartpark.domain.auth.entity.User;
import com.smartpark.domain.chat.client.GeminiChatClient;
import com.smartpark.domain.chat.config.ChatProperties;
import com.smartpark.domain.chat.dto.ChatDto;
import com.smartpark.domain.chat.entity.*;
import com.smartpark.domain.chat.exception.ChatGeminiException;
import com.smartpark.domain.chat.model.*;
import com.smartpark.domain.chat.model.ChatEnums.*;
import com.smartpark.domain.chat.repository.*;
import com.smartpark.security.CurrentUserService;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.*;

@Service @RequiredArgsConstructor @Slf4j
public class ChatService {
    private final ChatSessionRepository sessions;
    private final ChatMessageRepository messages;
    private final CurrentUserService currentUserService;
    private final PromptInjectionGuard injectionGuard;
    private final SensitiveDataRedactor redactor;
    private final ChatRateLimiter rateLimiter;
    private final ChatContextBuilder contextBuilder;
    private final PromptBuilder promptBuilder;
    private final GeminiChatClient gemini;
    private final ChatProperties properties;
    private final ChatMetrics metrics;
    private final ChatAuditService audit;
    private final CustomerAnswerService customerAnswers;
    private final ChatDiagnosticsState diagnostics;

    /**
     * Guests receive only the public CUSTOMER context.  No user object, order lookup,
     * history, audit payload, or admin knowledge retrieval is involved in this path.
     */
    public ChatDto.Response publicChat(ChatDto.PublicRequest input) {
        long started = System.nanoTime();
        if (!properties.isEnabled()) throw new BusinessException("CHAT_DISABLED", "Chatbot is disabled");
        String question = redactor.redact(injectionGuard.validateAndSanitize(input.question()));
        try {
            long retrievalStarted = System.nanoTime();
            ChatContext context = contextBuilder.build(ChatMode.CUSTOMER, question);
            long retrievalNanos = System.nanoTime() - retrievalStarted;
            int retrieved = knowledgeCount(context);
            Optional<ChatGeminiResult> fast = customerAnswers.answer(question, context);
            long promptStarted = System.nanoTime();
            String prompt = promptBuilder.build(ChatMode.CUSTOMER, question, context, null, List.of());
            long promptNanos = System.nanoTime() - promptStarted;
            long modelStarted = System.nanoTime();
            ChatGeminiResult result = fast.orElseGet(() -> gemini.answer(promptBuilder.systemInstruction(), prompt,
                    context.sources(), "PUBLIC-" + UUID.randomUUID()));
            long modelNanos = fast.isPresent() ? 0 : System.nanoTime() - modelStarted;
            recordDiagnostics(0, 0, retrievalNanos, promptNanos, prompt.length(), modelNanos, 0,
                    System.nanoTime() - started, retrieved, result, "SUCCESS");
            return new ChatDto.Response(null, ChatMode.CUSTOMER, result.answer(), result.grounded(), false,
                    result.provider(), result.model(), result.citations(), result.promptTokens(), result.responseTokens(),
                    LocalDateTime.now(), "AVAILABLE");
        } catch (ChatGeminiException ex) {
            throw providerFailure(ex);
        } catch (CallNotPermittedException ex) {
            throw providerUnavailable();
        }
    }

    public ChatDto.Response chat(ChatDto.Request input) {
        long started = System.nanoTime();
        if (!properties.isEnabled()) throw new BusinessException("CHAT_DISABLED", "Chatbot is disabled");
        long authenticationStarted = System.nanoTime();
        User user = currentUserService.currentUser();
        authorize(input.mode());
        metrics.request(input.mode().name());
        rateLimiter.check(user.getId(), currentUserService.isAdmin());
        long authenticationNanos = System.nanoTime() - authenticationStarted;
        String question;
        try {
            question = redactor.redact(injectionGuard.validateAndSanitize(input.question()));
        } catch (BusinessException ex) {
            if ("PROMPT_INJECTION_BLOCKED".equals(ex.getErrorCode()))
                audit.record("PROMPT_INJECTION_BLOCKED", user.getId(), null, input.mode(), "BLOCKED");
            metrics.failure(ex.getErrorCode());
            throw ex;
        }

        long sessionStarted = System.nanoTime();
        ChatSessionEntity session = resolveSession(input.sessionCode(), input.mode(), question, user);
        List<ChatMessageEntity> recent = recent(session.getId(), properties.getMemoryMessages());
        saveMessage(session, MessageRole.USER, question, null, false, false, null, null);
        long sessionNanos = System.nanoTime() - sessionStarted;

        ChatGeminiResult result;
        String dataStatus = "AVAILABLE";
        long retrievalNanos = 0, promptNanos = 0, modelNanos = 0;
        int promptCharacters = 0, retrieved = 0;
        try {
            long retrievalStarted = System.nanoTime();
            ChatContext context = contextBuilder.build(input.mode(), question);
            retrievalNanos = System.nanoTime() - retrievalStarted;
            retrieved = knowledgeCount(context);
            dataStatus = Objects.toString(context.facts().getOrDefault("dataStatus", "AVAILABLE"));
            if ((input.mode() == ChatMode.ANALYTICS || input.mode() == ChatMode.FORECAST)
                    && "INSUFFICIENT_DATA".equals(dataStatus)) {
                result = new ChatGeminiResult("Hiện chưa có đủ dữ liệu phân tích đã xác minh cho câu hỏi này.",
                        false, List.of(), 0, 0, "smartpark-data-guard");
                metrics.success(input.mode().name());
            } else {
                Optional<ChatGeminiResult> fast = input.mode() == ChatMode.CUSTOMER || input.mode() == ChatMode.KNOWLEDGE
                        ? customerAnswers.answer(question, context) : Optional.empty();
                long promptStarted = System.nanoTime();
                String prompt = promptBuilder.build(input.mode(), question, context, session.getSummary(), recent);
                promptNanos = System.nanoTime() - promptStarted;
                promptCharacters = prompt.length();
                long modelStarted = System.nanoTime();
                result = fast.orElseGet(() -> gemini.answer(promptBuilder.systemInstruction(), prompt,
                        context.sources(), session.getSessionCode()));
                modelNanos = fast.isPresent() ? 0 : System.nanoTime() - modelStarted;
                metrics.success(input.mode().name());
                metrics.tokens(result.promptTokens(), result.responseTokens());
            }
        } catch (ChatGeminiException ex) {
            metrics.failure(ex.getErrorCode());
            audit.record("CHAT_PROVIDER_FAILED", user.getId(), session.getId(), input.mode(), ex.getErrorCode());
            throw providerFailure(ex);
        } catch (CallNotPermittedException ex) {
            metrics.failure("AI_PROVIDER_UNAVAILABLE");
            audit.record("CHAT_PROVIDER_FAILED", user.getId(), session.getId(), input.mode(), "AI_PROVIDER_UNAVAILABLE");
            throw providerUnavailable();
        } catch (RuntimeException ex) {
            String code = input.mode() == ChatMode.CUSTOMER || input.mode() == ChatMode.KNOWLEDGE
                    ? "KNOWLEDGE_BASE_UNAVAILABLE" : "ANALYTICS_CONTEXT_UNAVAILABLE";
            metrics.failure(code);
            audit.record("CHAT_CONTEXT_FAILED", user.getId(), session.getId(), input.mode(), code);
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE, code,
                    "Nguồn dữ liệu xác minh tạm thời không khả dụng. Vui lòng thử lại sau.");
        }

        long mappingStarted = System.nanoTime();
        LocalDateTime now = LocalDateTime.now();
        saveMessage(session, MessageRole.ASSISTANT, result.answer(), result.model(), result.grounded(), false,
                result.promptTokens(), result.responseTokens());
        session.setUpdatedAt(now);
        sessions.save(session);
        compactMemory(session);
        audit.record("CHAT_CREATED", user.getId(), session.getId(), input.mode(), "SUCCESS");
        if (input.mode() != ChatMode.CUSTOMER)
            audit.record("CHAT_ADMIN_QUERY", user.getId(), session.getId(), input.mode(), "SUCCESS");
        long mappingNanos = System.nanoTime() - mappingStarted;
        long totalNanos = System.nanoTime() - started;
        metrics.duration(totalNanos);
        recordDiagnostics(authenticationNanos, sessionNanos, retrievalNanos, promptNanos, promptCharacters,
                modelNanos, mappingNanos, totalNanos, retrieved, result, "SUCCESS");
        return new ChatDto.Response(session.getSessionCode(), session.getMode(), result.answer(), result.grounded(), false,
                result.provider(), result.model(), result.citations(), result.promptTokens(), result.responseTokens(),
                now, dataStatus);
    }

    @Transactional(readOnly = true)
    public ChatDto.History history() {
        Long userId = currentUserService.currentUserId();
        List<ChatDto.Session> result = sessions.findByUserIdOrderByUpdatedAtDesc(userId, PageRequest.of(0, 20)).stream()
                .map(s -> new ChatDto.Session(s.getSessionCode(), s.getMode(), s.getTitle(), s.getSummary(),
                        s.getCreatedAt(), s.getUpdatedAt(), recent(s.getId(), properties.getMemoryMessages()).stream()
                        .map(this::toMessage).toList())).toList();
        return new ChatDto.History(result);
    }

    @Transactional
    public long deleteHistory() {
        Long userId = currentUserService.currentUserId();
        audit.record("CHAT_DELETED", userId, null, null, "USER_HISTORY");
        return sessions.deleteByUserId(userId);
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

    private ChatMessageEntity saveMessage(ChatSessionEntity session, MessageRole role, String content, String model,
                                          boolean grounded, boolean fallback, Integer promptTokens, Integer responseTokens) {
        return messages.save(ChatMessageEntity.builder().session(session).senderRole(role).content(content).modelName(model)
                .grounded(grounded).fallbackUsed(fallback).promptTokens(promptTokens).responseTokens(responseTokens)
                .createdAt(LocalDateTime.now()).build());
    }
    private List<ChatMessageEntity> recent(Long sessionId, int limit) {
        List<ChatMessageEntity> desc = new ArrayList<>(messages.findBySessionIdOrderByCreatedAtDescIdDesc(sessionId, PageRequest.of(0, limit)));
        Collections.reverse(desc); return desc;
    }
    private void compactMemory(ChatSessionEntity session) {
        int max = properties.getMemoryMessages();
        List<ChatMessageEntity> desc = messages.findBySessionIdOrderByCreatedAtDescIdDesc(session.getId(), PageRequest.of(0, max + 2));
        if (desc.size() <= max) return;
        List<ChatMessageEntity> overflow = desc.subList(max, desc.size());
        List<ChatMessageEntity> chronological = new ArrayList<>(overflow); Collections.reverse(chronological);
        String addition = chronological.stream().map(m -> m.getSenderRole() + ": " + clip(m.getContent(), 180))
                .reduce((a, b) -> a + " | " + b).orElse("");
        session.setSummary(clip((session.getSummary() == null ? "" : session.getSummary() + " | ") + addition, 2000));
        sessions.save(session);
        messages.deleteAllInBatch(overflow);
    }
    private ChatDto.Message toMessage(ChatMessageEntity m) {
        return new ChatDto.Message(m.getSenderRole(), m.getContent(), m.getModelName(), m.isGrounded(), m.isFallbackUsed(),
                m.getPromptTokens(), m.getResponseTokens(), m.getCreatedAt());
    }
    private BusinessException providerFailure(ChatGeminiException exception) {
        String provider = exception.getProvider() == null ? gemini.modelName() : exception.getProvider();
        String safeMessage = exception.getSafeUserMessage();
        return switch (exception.getErrorCode()) {
            case "AI_CONFIG_MISSING" -> aiFailure(HttpStatus.SERVICE_UNAVAILABLE, exception,
                    "Cấu hình AI chưa đầy đủ. Vui lòng liên hệ quản trị viên.", provider);
            case "AI_AUTHENTICATION_FAILED", "AI_MODEL_NOT_FOUND" -> aiFailure(HttpStatus.BAD_GATEWAY,
                    exception, "Dịch vụ AI từ chối cấu hình backend.", provider);
            case "AI_RATE_LIMITED" -> aiFailure(HttpStatus.TOO_MANY_REQUESTS, exception,
                    "Dịch vụ AI đã đạt giới hạn lượt gọi. Vui lòng thử lại sau.", provider);
            case "AI_PROVIDER_TIMEOUT" -> aiFailure(HttpStatus.GATEWAY_TIMEOUT, exception,
                    "Trợ lý phản hồi quá thời gian cho phép. Vui lòng thử lại.", provider);
            case "EMPTY_AI_RESPONSE", "AI_INVALID_RESPONSE" -> aiFailure(HttpStatus.BAD_GATEWAY, exception,
                    "Trợ lý chưa tạo được câu trả lời hợp lệ. Vui lòng thử lại.", provider);
            default -> new AiServiceException(HttpStatus.SERVICE_UNAVAILABLE, exception.getErrorCode(),
                    safeMessage == null ? "Trợ lý AI tạm thời không khả dụng. Vui lòng thử lại sau." : safeMessage,
                    exception.isRetryable(), provider);
        };
    }
    private AiServiceException aiFailure(HttpStatus status, ChatGeminiException exception,
                                         String fallbackMessage, String provider) {
        return new AiServiceException(status, exception.getErrorCode(),
                exception.getSafeUserMessage() == null ? fallbackMessage : exception.getSafeUserMessage(),
                exception.isRetryable(), provider);
    }
    private AiServiceException providerUnavailable() {
        return new AiServiceException(HttpStatus.SERVICE_UNAVAILABLE, "AI_PROVIDER_UNAVAILABLE",
                "Trợ lý AI tạm thời không khả dụng. Vui lòng thử lại sau.", true, gemini.modelName());
    }
    private String clip(String value, int max) { return value.length() <= max ? value : value.substring(0, max); }

    @SuppressWarnings("unchecked")
    private int knowledgeCount(ChatContext context) {
        Object value = context.facts().get("knowledge");
        return value instanceof Collection<?> collection ? collection.size() : 0;
    }

    private void recordDiagnostics(long auth, long session, long retrieval, long prompt, int promptCharacters,
                                   long model, long mapping, long total, int retrieved,
                                   ChatGeminiResult result, String outcome) {
        metrics.stage("authentication", auth); metrics.stage("session", session);
        metrics.stage("retrieval", retrieval); metrics.stage("prompt", prompt);
        metrics.stage("model", model); metrics.stage("mapping", mapping);
        metrics.prompt(promptCharacters); metrics.retrieved(retrieved);
        ChatDiagnosticsState.Snapshot snapshot = new ChatDiagnosticsState.Snapshot(ms(auth), ms(session),
                ms(retrieval), ms(prompt), promptCharacters, Math.max(0, promptCharacters / 4),
                ms(model), ms(mapping), ms(total), retrieved,
                Objects.toString(result.provider(), "unknown"), Objects.toString(result.model(), "unknown"),
                outcome, java.time.Instant.now());
        diagnostics.record(snapshot);
        log.info("chat_stage_metrics authMs={} sessionMs={} retrievalMs={} promptMs={} promptChars={} estimatedTokens={} modelMs={} mappingMs={} totalMs={} documents={} provider={} model={} outcome={}",
                snapshot.authenticationDurationMs(), snapshot.sessionLoadDurationMs(), snapshot.retrievalDurationMs(),
                snapshot.promptBuildDurationMs(), snapshot.promptCharacterCount(), snapshot.estimatedPromptTokenCount(),
                snapshot.modelDurationMs(), snapshot.responseMappingDurationMs(), snapshot.totalDurationMs(),
                snapshot.retrievedDocumentCount(), snapshot.provider(), snapshot.model(), snapshot.outcome());
    }

    private long ms(long nanos) { return java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(Math.max(0, nanos)); }
}
