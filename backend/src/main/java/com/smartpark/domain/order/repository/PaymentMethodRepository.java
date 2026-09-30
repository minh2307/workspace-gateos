package com.smartpark.domain.order.repository;

import com.smartpark.domain.order.entity.PaymentMethod;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.List;

@Repository
public interface PaymentMethodRepository extends JpaRepository<PaymentMethod, Long> {
    Optional<PaymentMethod> findByCode(String code);
    List<PaymentMethod> findByStatus(PaymentMethod.PaymentMethodStatus status);
}
