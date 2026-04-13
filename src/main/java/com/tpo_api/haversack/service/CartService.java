package com.tpo_api.haversack.service;

import com.tpo_api.haversack.dto.CartItemDTO;
import com.tpo_api.haversack.model.Cart;
import com.tpo_api.haversack.model.CartItem;
import com.tpo_api.haversack.model.Product;
import com.tpo_api.haversack.model.User;
import com.tpo_api.haversack.repository.CartItemRepository;
import com.tpo_api.haversack.repository.CartRepository;
import com.tpo_api.haversack.repository.ProductRepository;
import com.tpo_api.haversack.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class CartService {

    private final CartRepository cartRepository;
    private final CartItemRepository cartItemRepository;
    private final UserRepository userRepository;
    private final ProductRepository productRepository;

    public List<CartItem> getCartItems(Long userId) {
        return cartItemRepository.findByCart_User_Id(userId);
    }

    @Transactional
    public CartItem addToCart(Long userId, CartItemDTO cartItemDTO) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found with id: " + userId));

        Product product = productRepository.findById(cartItemDTO.getProductId())
                .orElseThrow(() -> new RuntimeException("Product not found with id: " + cartItemDTO.getProductId()));

        Cart cart = getOrCreateCart(user);

        CartItem cartItem = cartItemRepository.findByCart_IdAndProduct_Id(cart.getId(), product.getId())
                .orElseGet(CartItem::new);

        cartItem.setCart(cart);
        cartItem.setProduct(product);
        int cantidadActual = cartItem.getCantidad() != null ? cartItem.getCantidad() : 0;
        int cantidadNueva = cartItemDTO.getCantidad() != null ? cartItemDTO.getCantidad() : 1;
        cartItem.setCantidad(cantidadActual + cantidadNueva);

        return cartItemRepository.save(cartItem);
    }

    @Transactional
    public void removeFromCart(Long userId, String productId) {
        cartItemRepository.deleteByCart_User_IdAndProduct_Id(userId, productId);
    }

    @Transactional
    public void clearCart(Long userId) {
        cartItemRepository.deleteByCart_User_Id(userId);
    }

    public Double calculateCartTotal(Long userId) {
        List<CartItem> cartItems = cartItemRepository.findByCart_User_Id(userId);
        return cartItems.stream()
                .mapToDouble(item -> item.getProduct().getPrice() * item.getCantidad())
                .sum();
    }

    @Transactional
    public Cart ensureCartForUser(User user) {
        return getOrCreateCart(user);
    }

    private Cart getOrCreateCart(User user) {
        return cartRepository.findByUser_Id(user.getId())
                .orElseGet(() -> {
                    Cart cart = new Cart();
                    cart.setUser(user);
                    return cartRepository.save(cart);
                });
    }
}
