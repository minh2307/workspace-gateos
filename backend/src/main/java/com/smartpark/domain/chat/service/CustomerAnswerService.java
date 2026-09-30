package com.smartpark.domain.chat.service;

import com.smartpark.domain.chat.model.ChatContext;
import com.smartpark.domain.chat.model.ChatGeminiResult;
import com.smartpark.domain.chat.model.KnowledgeSnippet;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.*;

import static com.smartpark.domain.chat.service.ChatIntentClassifier.Intent;

/** Fast, grounded answers for stable customer FAQs and an explicit no-context path. */
@Component
public class CustomerAnswerService {
    public static final String NO_CONTEXT = "Hiện tại tôi chưa tìm thấy thông tin này trong dữ liệu SmartPark. "
            + "Bạn có thể hỏi về giá vé, giờ mở cửa, khu vui chơi hoặc hướng dẫn đặt vé.";

    public Optional<ChatGeminiResult> answer(String question, ChatContext context) {
        Intent intent = ChatIntentClassifier.classify(question);
        return switch (intent) {
            case HOURS -> Optional.of(hours(context));
            case TICKETS -> Optional.of(tickets(context));
            case PAYMENT -> Optional.of(payment(context));
            case REFUND -> Optional.of(knowledgeAnswer(context, intent));
            case PARKS, GENERAL -> isSmartParkQuestion(question) && hasUsefulContext(context)
                    ? Optional.empty() : Optional.of(noContext());
        };
    }

    private boolean isSmartParkQuestion(String question) {
        String value = ChatIntentClassifier.fold(question);
        return List.of("smartpark", "cong vien", "khu vui choi", "tro choi", "tham quan",
                        "quy dinh", "vat dung", "cam", "dia chi", "dat ve", "gia ve",
                        "gio mo cua", "hoan tien", "thanh toan", "payos", "khuyen mai")
                .stream().anyMatch(value::contains);
    }

    private ChatGeminiResult hours(ChatContext context) {
        List<Map<String, Object>> parks = maps(context, "parks");
        if (parks.isEmpty()) return noContext();
        String answer = parks.stream().map(park -> "%s mở cửa từ %s đến %s"
                        .formatted(park.get("name"), park.get("openTime"), park.get("closeTime")))
                .reduce((left, right) -> left + "; " + right).orElseThrow() + ".";
        return grounded(answer, sources(context, "BUSINESS:PARKS"));
    }

    private ChatGeminiResult tickets(ChatContext context) {
        List<Map<String, Object>> ticketTypes = maps(context, "ticketTypes");
        if (ticketTypes.isEmpty()) return noContext();
        NumberFormat currency = NumberFormat.getCurrencyInstance(new Locale("vi", "VN"));
        String answer = "Các loại vé đang mở bán: " + ticketTypes.stream().limit(12).map(ticket -> {
            Object rawPrice = ticket.get("standardPrice");
            String price = rawPrice instanceof BigDecimal number ? currency.format(number) : Objects.toString(rawPrice, "");
            return ticket.get("name") + (price.isBlank() ? "" : " (" + price + ")");
        }).reduce((left, right) -> left + "; " + right).orElseThrow() + ".";
        return grounded(answer, sources(context, "BUSINESS:TICKET_TYPES"));
    }

    private ChatGeminiResult payment(ChatContext context) {
        List<Map<String, Object>> methods = maps(context, "paymentMethods");
        if (methods.isEmpty()) return knowledgeAnswer(context, Intent.PAYMENT);
        String answer = "Bạn có thể thanh toán bằng " + methods.stream()
                .map(method -> Objects.toString(method.get("name"), Objects.toString(method.get("code"))))
                .reduce((left, right) -> left + ", " + right).orElseThrow()
                + ". Sau khi tạo đơn, SmartPark hiển thị mã QR thanh toán ngay trên website.";
        return grounded(answer, sources(context, "BUSINESS:PAYMENT_METHODS"));
    }

    private ChatGeminiResult knowledgeAnswer(ChatContext context, Intent intent) {
        List<KnowledgeSnippet> snippets = snippets(context);
        Optional<KnowledgeSnippet> relevant = snippets.stream().filter(snippet -> {
            String value = ChatIntentClassifier.fold(snippet.title() + " " + snippet.content());
            return intent == Intent.REFUND
                    ? value.contains("hoan") || value.contains("refund")
                    : value.contains("thanh toan") || value.contains("payos") || value.contains("chuyen khoan");
        }).findFirst();
        if (relevant.isEmpty()) return noContext();
        KnowledgeSnippet snippet = relevant.get();
        return grounded(clip(snippet.content(), 900), List.of(snippet.sourceId()));
    }

    private ChatGeminiResult noContext() {
        return new ChatGeminiResult(NO_CONTEXT, false, List.of(), 0, 0, "smartpark-data-guard", "deterministic");
    }

    private ChatGeminiResult grounded(String answer, List<String> sources) {
        return new ChatGeminiResult(answer, !sources.isEmpty(), sources, 0, 0,
                "smartpark-faq", "deterministic");
    }

    private boolean hasUsefulContext(ChatContext context) {
        return !snippets(context).isEmpty() || context.facts().entrySet().stream()
                .anyMatch(entry -> !"knowledge".equals(entry.getKey()) && entry.getValue() instanceof Collection<?> values && !values.isEmpty());
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> maps(ChatContext context, String key) {
        Object value = context.facts().get(key);
        return value instanceof List<?> ? (List<Map<String, Object>>) value : List.of();
    }

    @SuppressWarnings("unchecked")
    private List<KnowledgeSnippet> snippets(ChatContext context) {
        Object value = context.facts().get("knowledge");
        return value instanceof List<?> ? (List<KnowledgeSnippet>) value : List.of();
    }

    private List<String> sources(ChatContext context, String expected) {
        return context.sources().contains(expected) ? List.of(expected) : List.of();
    }

    private String clip(String value, int max) {
        if (value == null || value.isBlank()) return NO_CONTEXT;
        return value.length() <= max ? value : value.substring(0, max).trim() + "…";
    }
}
