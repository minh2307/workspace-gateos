package com.smartpark.domain.cart.service;

import com.smartpark.common.exception.BusinessException;
import com.smartpark.common.exception.ConflictException;
import com.smartpark.common.exception.ResourceNotFoundException;
import com.smartpark.domain.auth.entity.User;
import com.smartpark.domain.auth.repository.UserRepository;
import com.smartpark.domain.cart.dto.CartDto;
import com.smartpark.domain.cart.entity.Cart;
import com.smartpark.domain.cart.entity.CartItem;
import com.smartpark.domain.cart.repository.CartRepository;
import com.smartpark.domain.order.entity.Order;
import com.smartpark.domain.order.entity.OrderItem;
import com.smartpark.domain.ticket.entity.TicketType;
import com.smartpark.domain.ticket.repository.TicketTypeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class CartService {

    private final CartRepository cartRepository;
    private final UserRepository userRepository;
    private final TicketTypeRepository ticketTypeRepository;

    @Transactional(readOnly = true)
    public CartDto.CartResponse getCart(String username) {
        Cart cart = cartRepository.findByUserUsername(username)
                .orElseGet(() -> emptyDetachedCart(username));
        return toResponse(cart);
    }

    @Transactional
    public CartDto.CartResponse addItem(String username, Long ticketTypeId, int quantity) {
        validatePositiveQuantity(quantity);

        Cart cart = getOrCreateCartForUpdate(username);
        TicketType ticketType = loadSellableTicketType(ticketTypeId);

        CartItem existing = cart.getItems().stream()
                .filter(item -> item.getTicketType().getId().equals(ticketTypeId))
                .findFirst()
                .orElse(null);

        int newQuantity = quantity + (existing == null ? 0 : existing.getQuantity());
        validateAvailableQuantity(ticketType, newQuantity);

        if (existing == null) {
            CartItem item = CartItem.builder()
                    .cart(cart)
                    .ticketType(ticketType)
                    .quantity(quantity)
                    .build();
            cart.getItems().add(item);
        } else {
            existing.setQuantity(newQuantity);
        }

        return toResponse(cartRepository.save(cart));
    }

    @Transactional
    public CartDto.CartResponse updateItem(String username, Long itemId, int quantity) {
        validatePositiveQuantity(quantity);

        Cart cart = getExistingCartForUpdate(username);
        CartItem item = findOwnedItem(cart, itemId);
        TicketType ticketType = loadSellableTicketType(item.getTicketType().getId());
        validateAvailableQuantity(ticketType, quantity);

        item.setQuantity(quantity);
        return toResponse(cartRepository.save(cart));
    }

    @Transactional
    public CartDto.CartResponse removeItem(String username, Long itemId) {
        Cart cart = getExistingCartForUpdate(username);
        CartItem item = findOwnedItem(cart, itemId);
        cart.getItems().remove(item);
        return toResponse(cartRepository.save(cart));
    }

    @Transactional
    public CartDto.CartResponse clearCart(String username) {
        Cart cart = getExistingCartForUpdate(username);
        cart.getItems().clear();
        return toResponse(cartRepository.save(cart));
    }

    /**
     * Remove exactly the checkout snapshot from the authoritative server cart after a
     * verified gateway success. This intentionally does not clear the whole cart:
     * if a customer adds another item while PayOS is pending, the new quantity stays.
     */
    @Transactional
    public void clearAfterVerifiedPayment(Long userId, Order order) {
        Map<Long, Integer> purchasedQuantities = new LinkedHashMap<>();
        for (OrderItem item : order.getItems()) {
            if ("TICKET".equals(item.getItemType()) && item.getReferenceId() != null) {
                purchasedQuantities.merge(item.getReferenceId(), item.getQuantity(), Integer::sum);
            }
        }
        if (purchasedQuantities.isEmpty()) return;
        cartRepository.findByUserIdForUpdate(userId).ifPresent(cart -> {
            List<CartItem> removed = new ArrayList<>();
            for (CartItem item : cart.getItems()) {
                Long ticketTypeId = item.getTicketType().getId();
                Integer purchased = purchasedQuantities.get(ticketTypeId);
                if (purchased == null || purchased <= 0) continue;
                if (item.getQuantity() <= purchased) {
                    removed.add(item);
                    purchasedQuantities.put(ticketTypeId, purchased - item.getQuantity());
                } else {
                    item.setQuantity(item.getQuantity() - purchased);
                    purchasedQuantities.put(ticketTypeId, 0);
                }
            }
            cart.getItems().removeAll(removed);
            cartRepository.save(cart);
        });
    }

    private Cart getOrCreateCartForUpdate(String username) {
        return cartRepository.findByUsernameForUpdate(username)
                .orElseGet(() -> {
                    User user = userRepository.findByUsername(username)
                            .orElseThrow(() -> new ResourceNotFoundException("User", username));
                    return cartRepository.save(Cart.builder()
                            .user(user)
                            .items(new ArrayList<>())
                            .build());
                });
    }

    private Cart getExistingCartForUpdate(String username) {
        return cartRepository.findByUsernameForUpdate(username)
                .orElseThrow(() -> new ResourceNotFoundException("Cart", username));
    }

    private Cart emptyDetachedCart(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("User", username));
        return Cart.builder()
                .user(user)
                .items(List.of())
                .build();
    }

    private TicketType loadSellableTicketType(Long ticketTypeId) {
        TicketType ticketType = ticketTypeRepository.findById(ticketTypeId)
                .orElseThrow(() -> new ResourceNotFoundException("TicketType", ticketTypeId));
        if (ticketType.getStatus() != TicketType.TicketTypeStatus.ACTIVE) {
            throw new BusinessException("ERR-CART-002", "Loại vé này không hoạt động.");
        }
        if (ticketType.getAvailableQuantity() <= 0) {
            throw new ConflictException("ERR-CART-003", "Loại vé này đã hết hàng.");
        }
        return ticketType;
    }

    private void validateAvailableQuantity(TicketType ticketType, int quantity) {
        if (ticketType.getAvailableQuantity() < quantity) {
            throw new ConflictException("ERR-CART-004", "Số lượng vé còn lại không đủ.");
        }
    }

    private void validatePositiveQuantity(int quantity) {
        if (quantity <= 0) {
            throw new BusinessException("ERR-CART-001", "Số lượng vé phải lớn hơn 0.");
        }
    }

    private CartItem findOwnedItem(Cart cart, Long itemId) {
        return cart.getItems().stream()
                .filter(item -> item.getId().equals(itemId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("CartItem", itemId));
    }

    private CartDto.CartResponse toResponse(Cart cart) {
        List<CartDto.CartItemResponse> items = cart.getItems().stream()
                .map(item -> {
                    BigDecimal unitPrice = item.getTicketType().getStandardPrice();
                    BigDecimal lineTotal = unitPrice.multiply(BigDecimal.valueOf(item.getQuantity()));
                    return CartDto.CartItemResponse.builder()
                            .id(item.getId())
                            .ticketTypeId(item.getTicketType().getId())
                            .ticketTypeName(item.getTicketType().getName())
                            .parkName(item.getTicketType().getPark().getName())
                            .quantity(item.getQuantity())
                            .unitPrice(unitPrice)
                            .lineTotal(lineTotal)
                            .build();
                })
                .toList();

        BigDecimal subtotal = items.stream()
                .map(CartDto.CartItemResponse::getLineTotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal discount = BigDecimal.ZERO;
        BigDecimal total = subtotal.subtract(discount);

        return CartDto.CartResponse.builder()
                .cartId(cart.getId())
                .items(items)
                .subtotal(subtotal)
                .discount(discount)
                .total(total)
                .build();
    }
}
