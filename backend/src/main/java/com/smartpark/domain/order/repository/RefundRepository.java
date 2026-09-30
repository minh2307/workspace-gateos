package com.smartpark.domain.order.repository;

import com.smartpark.domain.order.entity.Refund;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RefundRepository extends JpaRepository<Refund, Long> {
    List<Refund> findByPaymentId(Long paymentId);
    Optional<Refund> findFirstByPaymentIdAndStatusIn(Long paymentId, List<Refund.RefundStatus> statuses);
}
