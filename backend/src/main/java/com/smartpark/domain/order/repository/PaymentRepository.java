package com.smartpark.domain.order.repository;

import com.smartpark.domain.order.entity.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {
    interface TransitionTarget {
        Long getPaymentId();
        Long getOrderId();
    }
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"order", "paymentMethod"})
    org.springframework.data.domain.Page<Payment> findAll(org.springframework.data.domain.Pageable pageable);
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"order", "paymentMethod"})
    Optional<Payment> findById(Long id);
    @Query("SELECT p.id AS paymentId, p.order.id AS orderId FROM Payment p WHERE p.payosOrderCode = :orderCode")
    Optional<TransitionTarget> findTransitionTargetByPayosOrderCode(Long orderCode);
    List<Payment> findByOrderId(Long orderId);
    Optional<Payment> findFirstByOrderId(Long orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Payment p JOIN FETCH p.order JOIN FETCH p.paymentMethod WHERE p.id = :id")
    Optional<Payment> findByIdForUpdate(Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Payment p JOIN FETCH p.order JOIN FETCH p.paymentMethod WHERE p.order.id = :orderId")
    Optional<Payment> findFirstByOrderIdForUpdate(Long orderId);

    @Query("SELECT p FROM Payment p WHERE p.id = :paymentId AND p.order.customer.userId = :userId")
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = {"order", "paymentMethod"})
    Optional<Payment> findByIdAndCustomerUserId(Long paymentId, Long userId);

}
