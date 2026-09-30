package com.smartpark.domain.chat.service;

import com.smartpark.common.exception.ResourceNotFoundException;
import com.smartpark.domain.chat.dto.KnowledgeAdminDto;
import com.smartpark.domain.chat.entity.FaqEntity;
import com.smartpark.domain.chat.entity.KnowledgeArticleEntity;
import com.smartpark.domain.chat.entity.KnowledgeCategoryEntity;
import com.smartpark.domain.chat.repository.FaqRepository;
import com.smartpark.domain.chat.repository.KnowledgeArticleRepository;
import com.smartpark.domain.chat.repository.KnowledgeCategoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class KnowledgeAdminService {
    private final KnowledgeCategoryRepository categories;
    private final KnowledgeArticleRepository articles;
    private final FaqRepository faqs;

    @Transactional(readOnly = true)
    public List<KnowledgeAdminDto.Category> categories() { return categories.findAll().stream().map(this::category).toList(); }
    @Transactional(readOnly = true)
    public List<KnowledgeAdminDto.Article> articles() { return articles.findAll().stream().map(this::article).toList(); }
    @Transactional(readOnly = true)
    public List<KnowledgeAdminDto.Faq> faqs() { return faqs.findAll().stream().map(this::faq).toList(); }

    @Transactional
    public KnowledgeAdminDto.Category saveCategory(Long id, KnowledgeAdminDto.CategoryRequest r) {
        var e = id == null ? new KnowledgeCategoryEntity() : categories.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("KnowledgeCategory", id));
        e.setCode(r.code().trim()); e.setName(r.name().trim()); e.setDescription(r.description()); e.setStatus(r.status());
        touch(e, id == null); return category(categories.save(e));
    }

    @Transactional
    public KnowledgeAdminDto.Article saveArticle(Long id, KnowledgeAdminDto.ArticleRequest r) {
        var e = id == null ? new KnowledgeArticleEntity() : articles.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("KnowledgeArticle", id));
        e.setCategory(categories.findById(r.categoryId()).orElseThrow(() -> new ResourceNotFoundException("KnowledgeCategory", r.categoryId())));
        e.setSlug(r.slug().trim()); e.setTitle(r.title().trim()); e.setContent(r.content().trim()); e.setKeywords(r.keywords());
        e.setAudience(r.audience()); e.setStatus(r.status()); touch(e, id == null); return article(articles.save(e));
    }

    @Transactional
    public KnowledgeAdminDto.Faq saveFaq(Long id, KnowledgeAdminDto.FaqRequest r) {
        var e = id == null ? new FaqEntity() : faqs.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("FAQ", id));
        e.setCategory(categories.findById(r.categoryId()).orElseThrow(() -> new ResourceNotFoundException("KnowledgeCategory", r.categoryId())));
        e.setQuestion(r.question().trim()); e.setAnswer(r.answer().trim()); e.setKeywords(r.keywords());
        e.setAudience(r.audience()); e.setStatus(r.status()); e.setSortOrder(r.sortOrder());
        touch(e, id == null); return faq(faqs.save(e));
    }

    @Transactional public void deleteArticle(Long id) { articles.delete(articles.findById(id).orElseThrow(() -> new ResourceNotFoundException("KnowledgeArticle", id))); }
    @Transactional public void deleteFaq(Long id) { faqs.delete(faqs.findById(id).orElseThrow(() -> new ResourceNotFoundException("FAQ", id))); }

    private void touch(KnowledgeCategoryEntity e, boolean created) { var now=LocalDateTime.now(); if(created)e.setCreatedAt(now); e.setUpdatedAt(now); }
    private void touch(KnowledgeArticleEntity e, boolean created) { var now=LocalDateTime.now(); if(created)e.setCreatedAt(now); e.setUpdatedAt(now); }
    private void touch(FaqEntity e, boolean created) { var now=LocalDateTime.now(); if(created)e.setCreatedAt(now); e.setUpdatedAt(now); }
    private KnowledgeAdminDto.Category category(KnowledgeCategoryEntity e) { return new KnowledgeAdminDto.Category(e.getId(),e.getCode(),e.getName(),e.getDescription(),e.getStatus(),e.getUpdatedAt()); }
    private KnowledgeAdminDto.Article article(KnowledgeArticleEntity e) { return new KnowledgeAdminDto.Article(e.getId(),e.getCategory().getId(),e.getCategory().getName(),e.getSlug(),e.getTitle(),e.getContent(),e.getKeywords(),e.getAudience(),e.getStatus(),e.getUpdatedAt()); }
    private KnowledgeAdminDto.Faq faq(FaqEntity e) { return new KnowledgeAdminDto.Faq(e.getId(),e.getCategory().getId(),e.getCategory().getName(),e.getQuestion(),e.getAnswer(),e.getKeywords(),e.getAudience(),e.getStatus(),e.getSortOrder(),e.getUpdatedAt()); }
}
