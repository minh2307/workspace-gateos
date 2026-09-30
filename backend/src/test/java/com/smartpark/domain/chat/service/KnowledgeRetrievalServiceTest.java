package com.smartpark.domain.chat.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpark.domain.chat.config.ChatProperties;
import com.smartpark.domain.chat.entity.KnowledgeArticleEntity;
import com.smartpark.domain.chat.model.ChatEnums.*;
import com.smartpark.domain.chat.repository.*;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.redis.core.*;
import java.time.Duration;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class KnowledgeRetrievalServiceTest {
    @Test void ranksTopFiveAndUsesOnlyHashedQueryAsCacheKey() throws Exception {
        KnowledgeArticleRepository articles = mock(KnowledgeArticleRepository.class);
        FaqRepository faqs = mock(FaqRepository.class);
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values); when(values.get(anyString())).thenReturn(null);
        List<KnowledgeArticleEntity> data = new ArrayList<>();
        for (int i = 0; i < 7; i++) data.add(KnowledgeArticleEntity.builder().id((long)i).slug("ticket-" + i)
                .title("Vé công viên " + i).content("Thông tin giá vé và mua vé " + i).keywords("vé,giá")
                .audience(Audience.CUSTOMER).status(RecordStatus.ACTIVE).build());
        when(articles.findByStatusAndAudienceIn(eq(RecordStatus.ACTIVE), anyCollection())).thenReturn(data);
        when(faqs.findByStatusAndAudienceInOrderBySortOrder(eq(RecordStatus.ACTIVE), anyCollection())).thenReturn(List.of());
        ChatProperties properties = new ChatProperties(); properties.setRetrievalTopK(5);
        ChatMetrics metrics = new ChatMetrics(new SimpleMeterRegistry());
        KnowledgeRetrievalService service = new KnowledgeRetrievalService(articles, faqs, redis,
                new ObjectMapper(), properties, metrics);

        assertEquals(5, service.retrieve("giá vé a@b.com", ChatMode.CUSTOMER).size());
        ArgumentCaptor<String> key = ArgumentCaptor.forClass(String.class);
        verify(values).set(key.capture(), anyString(), any(Duration.class));
        assertFalse(key.getValue().contains("giá")); assertFalse(key.getValue().contains("a@b.com"));
    }

    @Test void doesNotTreatShortSubstringAsAWordMatch() {
        KnowledgeArticleRepository articles = mock(KnowledgeArticleRepository.class);
        FaqRepository faqs = mock(FaqRepository.class);
        StringRedisTemplate redis = mock(StringRedisTemplate.class);
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values); when(values.get(anyString())).thenReturn(null);
        when(articles.findByStatusAndAudienceIn(eq(RecordStatus.ACTIVE), anyCollection())).thenReturn(List.of(
                KnowledgeArticleEntity.builder().id(1L).slug("unrelated").title("Công viên SmartPark")
                        .content("Thông tin tham quan").keywords("công viên")
                        .audience(Audience.CUSTOMER).status(RecordStatus.ACTIVE).build()));
        when(faqs.findByStatusAndAudienceInOrderBySortOrder(eq(RecordStatus.ACTIVE), anyCollection())).thenReturn(List.of());
        ChatProperties properties = new ChatProperties(); properties.setRetrievalTopK(2);
        KnowledgeRetrievalService service = new KnowledgeRetrievalService(articles, faqs, redis,
                new ObjectMapper(), properties, new ChatMetrics(new SimpleMeterRegistry()));

        assertTrue(service.retrieve("Có dịch vụ sửa xe máy không?", ChatMode.CUSTOMER).isEmpty());
    }
}
