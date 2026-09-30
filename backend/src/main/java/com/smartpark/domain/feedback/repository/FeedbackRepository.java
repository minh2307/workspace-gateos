package com.smartpark.domain.feedback.repository;

import com.smartpark.domain.feedback.entity.Feedback;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FeedbackRepository extends JpaRepository<Feedback, Long> {
    List<Feedback> findByCustomerId(Long customerId);
    List<Feedback> findByStatus(Feedback.FeedbackStatus status);
    Optional<Feedback> findByIdAndCustomerUserId(Long id, Long userId);
}
