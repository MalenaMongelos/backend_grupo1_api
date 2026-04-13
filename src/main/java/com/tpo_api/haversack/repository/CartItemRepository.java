package com.tpo_api.haversack.repository;

import com.tpo_api.haversack.model.CartItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CartItemRepository extends JpaRepository<CartItem, Long> {
    
    List<CartItem> findByCart_User_Id(Long userId);

    Optional<CartItem> findByCart_IdAndProduct_Id(Long cartId, String productId);

    void deleteByCart_User_Id(Long userId);

    void deleteByCart_User_IdAndProduct_Id(Long userId, String productId);
}
