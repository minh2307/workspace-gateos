package com.smartpark.domain.chat.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.chat.dto.KnowledgeAdminDto;
import com.smartpark.domain.chat.service.KnowledgeAdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/api/v1/admin/knowledge-base")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class KnowledgeAdminController {
    private final KnowledgeAdminService service;
    @GetMapping("/categories") public ApiResponse<List<KnowledgeAdminDto.Category>> categories(){ return ApiResponse.success(service.categories()); }
    @PostMapping("/categories") public ApiResponse<KnowledgeAdminDto.Category> createCategory(@Valid @RequestBody KnowledgeAdminDto.CategoryRequest r){ return ApiResponse.created(service.saveCategory(null,r)); }
    @PutMapping("/categories/{id}") public ApiResponse<KnowledgeAdminDto.Category> updateCategory(@PathVariable Long id,@Valid @RequestBody KnowledgeAdminDto.CategoryRequest r){ return ApiResponse.success(service.saveCategory(id,r)); }
    @GetMapping("/articles") public ApiResponse<List<KnowledgeAdminDto.Article>> articles(){ return ApiResponse.success(service.articles()); }
    @PostMapping("/articles") public ApiResponse<KnowledgeAdminDto.Article> createArticle(@Valid @RequestBody KnowledgeAdminDto.ArticleRequest r){ return ApiResponse.created(service.saveArticle(null,r)); }
    @PutMapping("/articles/{id}") public ApiResponse<KnowledgeAdminDto.Article> updateArticle(@PathVariable Long id,@Valid @RequestBody KnowledgeAdminDto.ArticleRequest r){ return ApiResponse.success(service.saveArticle(id,r)); }
    @DeleteMapping("/articles/{id}") public ResponseEntity<ApiResponse<Void>> deleteArticle(@PathVariable Long id){ service.deleteArticle(id); return ResponseEntity.ok(ApiResponse.success(null)); }
    @GetMapping("/faq") public ApiResponse<List<KnowledgeAdminDto.Faq>> faq(){ return ApiResponse.success(service.faqs()); }
    @PostMapping("/faq") public ApiResponse<KnowledgeAdminDto.Faq> createFaq(@Valid @RequestBody KnowledgeAdminDto.FaqRequest r){ return ApiResponse.created(service.saveFaq(null,r)); }
    @PutMapping("/faq/{id}") public ApiResponse<KnowledgeAdminDto.Faq> updateFaq(@PathVariable Long id,@Valid @RequestBody KnowledgeAdminDto.FaqRequest r){ return ApiResponse.success(service.saveFaq(id,r)); }
    @DeleteMapping("/faq/{id}") public ResponseEntity<ApiResponse<Void>> deleteFaq(@PathVariable Long id){ service.deleteFaq(id); return ResponseEntity.ok(ApiResponse.success(null)); }
}
