package com.smartpark.domain.membership.repository;

import com.smartpark.domain.membership.entity.Membership;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MembershipRepository extends JpaRepository<Membership, Long> {
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "tier")
    Optional<Membership> findById(Long id);
    Optional<Membership> findByCustomerId(Long customerId);
    Optional<Membership> findByMembershipCode(String membershipCode);

    @org.springframework.data.jpa.repository.Query("SELECT m FROM Membership m WHERE m.id = :id AND m.customer.userId = :userId")
    @org.springframework.data.jpa.repository.EntityGraph(attributePaths = "tier")
    Optional<Membership> findByIdAndCustomerUserId(Long id, Long userId);
}
