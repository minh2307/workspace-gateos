import apiClient from './apiClient';
import type { ApiResponse, KnowledgeArticle, KnowledgeCategory, KnowledgeFaq } from '../types';

export const knowledgeService = {
  async categories(): Promise<KnowledgeCategory[]> { return (await apiClient.get<ApiResponse<KnowledgeCategory[]>>('/admin/knowledge-base/categories')).data.data; },
  async articles(): Promise<KnowledgeArticle[]> { return (await apiClient.get<ApiResponse<KnowledgeArticle[]>>('/admin/knowledge-base/articles')).data.data; },
  async faqs(): Promise<KnowledgeFaq[]> { return (await apiClient.get<ApiResponse<KnowledgeFaq[]>>('/admin/knowledge-base/faq')).data.data; },
  async saveCategory(category:Partial<KnowledgeCategory> & {code:string;name:string}):Promise<void>{
    const body={code:category.code,name:category.name,description:category.description||'',status:category.status||'ACTIVE'};
    if(category.id)await apiClient.put(`/admin/knowledge-base/categories/${category.id}`,body);else await apiClient.post('/admin/knowledge-base/categories',body);
  },
  async saveArticle(article: Partial<KnowledgeArticle> & { categoryId:number; slug:string; title:string; content:string }): Promise<void> {
    const body = { categoryId:article.categoryId, slug:article.slug, title:article.title, content:article.content,
      keywords:article.keywords || '', audience:article.audience || 'ALL', status:article.status || 'ACTIVE' };
    if (article.id) await apiClient.put(`/admin/knowledge-base/articles/${article.id}`, body); else await apiClient.post('/admin/knowledge-base/articles', body);
  },
  async saveFaq(faq: Partial<KnowledgeFaq> & { categoryId:number; question:string; answer:string }): Promise<void> {
    const body = { categoryId:faq.categoryId, question:faq.question, answer:faq.answer, keywords:faq.keywords || '',
      audience:faq.audience || 'ALL', status:faq.status || 'ACTIVE', sortOrder:faq.sortOrder || 0 };
    if (faq.id) await apiClient.put(`/admin/knowledge-base/faq/${faq.id}`, body); else await apiClient.post('/admin/knowledge-base/faq', body);
  },
  async deleteArticle(id:number):Promise<void>{ await apiClient.delete(`/admin/knowledge-base/articles/${id}`); },
  async deleteFaq(id:number):Promise<void>{ await apiClient.delete(`/admin/knowledge-base/faq/${id}`); },
};
