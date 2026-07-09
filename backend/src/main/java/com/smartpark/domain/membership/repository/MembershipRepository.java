package com.smartpark.domain.membership.repository;

import com.smartpark.domain.membership.entity.Membership;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MembershipRepository extends JpaRepository<Membership, Long> {
    Optional<Membership> findByCustomerId(Long customerId);
    Optional<Membership> findByMembershipCode(String membershipCode);
}
