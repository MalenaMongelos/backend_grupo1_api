package com.tpo_api.haversack.repository;

import com.tpo_api.haversack.model.Cart;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CartRepository extends JpaRepository<Cart, Long> {

    Optional<Cart> findByUser_Id(Long userId);

    void deleteByUser_Id(Long userId);
}
