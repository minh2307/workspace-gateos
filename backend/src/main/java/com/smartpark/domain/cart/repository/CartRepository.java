package com.smartpark.domain.cart.repository;

import com.smartpark.domain.cart.entity.Cart;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;

@Repository
public interface CartRepository extends JpaRepository<Cart, Long> {

    @EntityGraph(attributePaths = {"items", "items.ticketType", "items.ticketType.park"})
    Optional<Cart> findByUserUsername(String username);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Cart c left join fetch c.items i left join fetch i.ticketType t left join fetch t.park where c.user.username = :username")
    Optional<Cart> findByUsernameForUpdate(String username);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select distinct c from Cart c left join fetch c.items where c.user.id = :userId")
    Optional<Cart> findByUserIdForUpdate(Long userId);
}
