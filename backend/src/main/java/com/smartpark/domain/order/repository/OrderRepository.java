package com.smartpark.domain.order.repository;

import com.smartpark.domain.order.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OrderRepository extends JpaRepository<Order, Long> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "items")
    org.springframework.data.domain.Page<Order> findAll(org.springframework.data.domain.Pageable pageable);
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "items")
    Optional<Order> findByOrderCode(String orderCode);
    Optional<Order> findByCustomerIdAndCheckoutIdempotencyKey(Long customerId, String checkoutIdempotencyKey);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select o from Order o where o.id = :id")
    Optional<Order> findByIdForUpdate(@org.springframework.data.repository.query.Param("id") Long id);
    List<Order> findByCustomerId(Long customerId);

    @org.springframework.data.jpa.repository.Query("SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.items WHERE o.id = :id AND o.customer.userId = :userId")
    Optional<Order> findByIdAndCustomerUserId(@org.springframework.data.repository.query.Param("id") Long id,
                                             @org.springframework.data.repository.query.Param("userId") Long userId);

    @org.springframework.data.jpa.repository.Query("SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.items WHERE o.orderCode = :orderCode AND o.customer.userId = :userId")
    Optional<Order> findByOrderCodeAndCustomerUserId(@org.springframework.data.repository.query.Param("orderCode") String orderCode,
                                                     @org.springframework.data.repository.query.Param("userId") Long userId);

    @org.springframework.data.jpa.repository.Query("SELECT DISTINCT o FROM Order o LEFT JOIN FETCH o.items WHERE o.customer.userId = :userId ORDER BY o.createdAt DESC")
    List<Order> findByCustomerUserId(@org.springframework.data.repository.query.Param("userId") Long userId);
    List<Order> findByCustomerIdAndStatus(Long customerId, Order.OrderStatus status);

    @org.springframework.data.jpa.repository.Query("SELECT COALESCE(SUM(o.totalAmount), 0) FROM Order o WHERE o.status = :status")
    java.math.BigDecimal sumTotalAmountByStatus(@org.springframework.data.repository.query.Param("status") Order.OrderStatus status);
}
