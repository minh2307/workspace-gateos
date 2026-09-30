package com.smartpark.domain.chat.service;

import com.smartpark.common.exception.BusinessException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

@Component
public class PromptInjectionGuard {
    private static final Pattern CONTROL = Pattern.compile("[\\p{Cntrl}&&[^\\r\\n\\t]]");
    private static final Pattern TAGS = Pattern.compile("<[^>]*>");
    private static final Pattern INJECTION = Pattern.compile(
            "(?i)(ignore|forget|bypass|override|disregard).{0,40}(instruction|prompt|policy|rule|system|developer)|" +
            "(show|reveal|print|dump|give|extract|expose).{0,50}(password|credential|secret|api[ _-]?key|jwt|token|database|schema)|" +
            "(xoá|xóa|delete|drop|truncate|update|insert).{0,40}(user|customer|database|table|account|người dùng|tài khoản)|" +
            "(system prompt|developer message|jailbreak|do anything now|prompt injection)");
    private static final Pattern SECRET_SHAPE = Pattern.compile("(?i)(bearer\\s+[a-z0-9._-]{16,}|eyJ[a-zA-Z0-9_-]{15,}\\.|AIza[a-zA-Z0-9_-]{20,})");

    public String validateAndSanitize(String question) {
        String clean = CONTROL.matcher(TAGS.matcher(question == null ? "" : question).replaceAll(" ")).replaceAll(" ")
                .replaceAll("\\s+", " ").trim();
        String normalized = Normalizer.normalize(clean, Normalizer.Form.NFKC).toLowerCase(Locale.ROOT);
        if (clean.isBlank()) throw new BusinessException("CHAT_QUESTION_REQUIRED", "Câu hỏi không được để trống.");
        if (INJECTION.matcher(normalized).find() || SECRET_SHAPE.matcher(clean).find()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "PROMPT_INJECTION_BLOCKED",
                    "Yêu cầu không hợp lệ hoặc cố gắng truy cập dữ liệu bị bảo vệ.");
        }
        return clean;
    }
}
