package com.smartpark.domain.feedback.service;

import com.smartpark.common.exception.BusinessException;
import com.smartpark.common.exception.ResourceNotFoundException;
import com.smartpark.domain.customer.entity.Customer;
import com.smartpark.domain.customer.repository.CustomerRepository;
import com.smartpark.domain.feedback.entity.Feedback;
import com.smartpark.domain.feedback.repository.FeedbackRepository;
import com.smartpark.security.CurrentUserService;
import com.smartpark.domain.feedback.dto.FeedbackDto;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class FeedbackService {

    private final FeedbackRepository feedbackRepository;
    private final CustomerRepository customerRepository;
    private final CurrentUserService currentUserService;

    @Transactional(readOnly = true)
    public Page<Feedback> findAll(Pageable pageable) {
        return feedbackRepository.findAll(pageable);
    }

    @Transactional
    public Feedback create(Feedback feedback) {
        Long currentCustomerId = currentUserService.currentCustomerId();
        Customer customer = customerRepository.findById(currentCustomerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer", currentCustomerId));
        feedback.setCustomer(customer);
        feedback.setStatus(Feedback.FeedbackStatus.OPEN);
        return feedbackRepository.save(feedback);
    }

    @Transactional
    public Feedback create(FeedbackDto.Request request) {
        Feedback feedback = Feedback.builder().category(request.category()).content(request.content())
                .rating(request.rating()).build();
        return create(feedback);
    }

    @Transactional
    public Feedback updateOwn(Long id, FeedbackDto.Request request) {
        Feedback feedback = feedbackRepository.findByIdAndCustomerUserId(id, currentUserService.currentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Feedback", id));
        feedback.setCategory(request.category());
        feedback.setContent(request.content());
        feedback.setRating(request.rating());
        return feedbackRepository.save(feedback);
    }

    @Transactional
    public void deleteOwn(Long id) {
        Feedback feedback = feedbackRepository.findByIdAndCustomerUserId(id, currentUserService.currentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Feedback", id));
        feedbackRepository.delete(feedback);
    }

    @Transactional
    public Feedback updateStatus(Long id, Feedback.FeedbackStatus status) {
        Feedback feedback = feedbackRepository.findById(id)
                .orElseThrow(() -> new BusinessException("Phản hồi không tồn tại: " + id));
        feedback.setStatus(status);
        return feedbackRepository.save(feedback);
    }
}
