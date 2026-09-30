package com.smartpark.domain.chat.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpark.domain.chat.config.ChatProperties;
import com.smartpark.domain.chat.entity.*;
import com.smartpark.domain.chat.model.ChatEnums.*;
import com.smartpark.domain.chat.model.KnowledgeSnippet;
import com.smartpark.domain.chat.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.text.Normalizer;
import java.time.Duration;
import java.util.*;
import java.util.stream.Stream;

@Service @RequiredArgsConstructor
public class KnowledgeRetrievalService {
    private static final Set<String> STOP_WORDS = Set.of("ai", "bao", "bi", "cac", "cho", "co", "cua",
            "dich", "duoc", "gi", "hay", "ho", "khong", "la", "mot", "nao", "nhung", "o", "toi",
            "the", "thi", "va", "voi", "vu");
    private final KnowledgeArticleRepository articles;
    private final FaqRepository faqs;
    private final StringRedisTemplate redis;
    private final ObjectMapper mapper;
    private final ChatProperties properties;
    private final ChatMetrics metrics;

    @Transactional(readOnly = true)
    public List<KnowledgeSnippet> retrieve(String query, ChatMode mode) {
        String key = "chat:kb:v2:" + mode + ":" + sha256(query);
        try {
            String cached = redis.opsForValue().get(key);
            if (cached != null) {
                metrics.cache(true);
                return mapper.readValue(cached, new TypeReference<>() {});
            }
        } catch (Exception ignored) { /* Redis degradation must not disable RAG. */ }
        metrics.cache(false);

        List<Audience> audiences = mode != ChatMode.CUSTOMER
                ? List.of(Audience.ALL, Audience.ADMIN) : List.of(Audience.ALL, Audience.CUSTOMER);
        Set<String> terms = terms(query);
        Stream<KnowledgeSnippet> articleStream = articles.findByStatusAndAudienceIn(RecordStatus.ACTIVE, audiences).stream()
                .map(a -> new KnowledgeSnippet("ARTICLE:" + a.getSlug(), a.getTitle(), clip(a.getContent()),
                        score(terms, a.getTitle(), a.getKeywords(), a.getContent())));
        Stream<KnowledgeSnippet> faqStream = faqs.findByStatusAndAudienceInOrderBySortOrder(RecordStatus.ACTIVE, audiences).stream()
                .map(f -> new KnowledgeSnippet("FAQ:" + f.getId(), f.getQuestion(), clip(f.getAnswer()),
                        score(terms, f.getQuestion(), f.getKeywords(), f.getAnswer())));
        List<KnowledgeSnippet> result = Stream.concat(articleStream, faqStream)
                .filter(s -> s.score() >= 3).sorted(Comparator.comparingDouble(KnowledgeSnippet::score).reversed()
                        .thenComparing(KnowledgeSnippet::sourceId))
                .limit(properties.getRetrievalTopK()).toList();
        try {
            redis.opsForValue().set(key, mapper.writeValueAsString(result), Duration.ofMinutes(properties.getCacheMinutes()));
        } catch (Exception ignored) { /* cache is optional */ }
        return result;
    }

    private double score(Set<String> terms, String title, String keywords, String content) {
        Set<String> t = tokens(title), k = tokens(keywords), c = tokens(content);
        double result = 0;
        for (String term : terms) {
            if (t.contains(term)) result += 5;
            if (k.contains(term)) result += 3;
            if (c.contains(term)) result += 1;
        }
        return result;
    }
    private Set<String> terms(String input) {
        Set<String> result = tokens(input);
        result.removeAll(STOP_WORDS);
        return result;
    }
    private Set<String> tokens(String input) {
        Set<String> result = new LinkedHashSet<>();
        for (String part : normalize(input).split("[^\\p{L}\\p{N}]+")) if (part.length() >= 2) result.add(part);
        return result;
    }
    private String normalize(String value) {
        if (value == null) return "";
        return Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}+", "")
                .replace('đ', 'd').replace('Đ', 'D').toLowerCase(Locale.ROOT);
    }
    private String clip(String value) {
        if (value == null) return "";
        return value.length() <= 420 ? value : value.substring(0, 420);
    }
    private String sha256(String value) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception ex) { throw new IllegalStateException(ex); }
    }
}
