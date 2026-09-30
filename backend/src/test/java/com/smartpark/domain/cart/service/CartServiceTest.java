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
import com.smartpark.domain.park.entity.Park;
import com.smartpark.domain.ticket.entity.TicketType;
import com.smartpark.domain.ticket.repository.TicketTypeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CartServiceTest {

    @Mock
    private CartRepository cartRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TicketTypeRepository ticketTypeRepository;

    @InjectMocks
    private CartService cartService;

    private User user;
    private Park park;
    private TicketType adultTicket;

    @BeforeEach
    void setUp() {
        user = User.builder()
                .id(1L)
                .username("customer")
                .email("customer@example.com")
                .passwordHash("hash")
                .build();
        park = Park.builder()
                .id(1L)
                .name("SmartPark Central")
                .code("SPC")
                .build();
        adultTicket = TicketType.builder()
                .id(10L)
                .park(park)
                .name("Adult Day Pass")
                .standardPrice(new BigDecimal("120000.00"))
                .availableQuantity(5)
                .status(TicketType.TicketTypeStatus.ACTIVE)
                .type(TicketType.TicketCategory.ADULT)
                .build();
    }

    @Test
    void addItem_createsCartAndUsesDatabasePrice() {
        when(cartRepository.findByUsernameForUpdate("customer")).thenReturn(Optional.empty());
        when(userRepository.findByUsername("customer")).thenReturn(Optional.of(user));
        when(cartRepository.save(any(Cart.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(ticketTypeRepository.findById(10L)).thenReturn(Optional.of(adultTicket));

        CartDto.CartResponse response = cartService.addItem("customer", 10L, 2);

        assertEquals(new BigDecimal("240000.00"), response.getSubtotal());
        assertEquals(new BigDecimal("240000.00"), response.getTotal());
        assertEquals(1, response.getItems().size());
        assertEquals(new BigDecimal("120000.00"), response.getItems().get(0).getUnitPrice());

        ArgumentCaptor<Cart> cartCaptor = ArgumentCaptor.forClass(Cart.class);
        verify(cartRepository, atLeastOnce()).save(cartCaptor.capture());
        Cart savedWithItem = cartCaptor.getAllValues().get(cartCaptor.getAllValues().size() - 1);
        assertEquals(2, savedWithItem.getItems().get(0).getQuantity());
    }

    @Test
    void addItem_existingItemAccumulatesQuantity() {
        Cart cart = cartWithItem(100L, adultTicket, 1);
        when(cartRepository.findByUsernameForUpdate("customer")).thenReturn(Optional.of(cart));
        when(ticketTypeRepository.findById(10L)).thenReturn(Optional.of(adultTicket));
        when(cartRepository.save(any(Cart.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CartDto.CartResponse response = cartService.addItem("customer", 10L, 3);

        assertEquals(4, response.getItems().get(0).getQuantity());
        assertEquals(new BigDecimal("480000.00"), response.getTotal());
    }

    @Test
    void updateItem_rejectsZeroQuantity() {
        assertThrows(BusinessException.class, () -> cartService.updateItem("customer", 100L, 0));
        verify(cartRepository, never()).save(any());
    }

    @Test
    void addItem_rejectsInactiveTicketType() {
        adultTicket.setStatus(TicketType.TicketTypeStatus.INACTIVE);
        when(cartRepository.findByUsernameForUpdate("customer")).thenReturn(Optional.of(cartWithItem(100L, adultTicket, 1)));
        when(ticketTypeRepository.findById(10L)).thenReturn(Optional.of(adultTicket));

        assertThrows(BusinessException.class, () -> cartService.addItem("customer", 10L, 1));
    }

    @Test
    void addItem_rejectsOutOfStockTicketType() {
        adultTicket.setAvailableQuantity(0);
        when(cartRepository.findByUsernameForUpdate("customer")).thenReturn(Optional.of(emptyCart()));
        when(ticketTypeRepository.findById(10L)).thenReturn(Optional.of(adultTicket));

        assertThrows(ConflictException.class, () -> cartService.addItem("customer", 10L, 1));
    }

    @Test
    void removeItem_rejectsItemOutsideCurrentUsersCart() {
        when(cartRepository.findByUsernameForUpdate("customer")).thenReturn(Optional.of(emptyCart()));

        assertThrows(ResourceNotFoundException.class, () -> cartService.removeItem("customer", 999L));
    }

    private Cart emptyCart() {
        return Cart.builder()
                .id(1L)
                .user(user)
                .items(new ArrayList<>())
                .build();
    }

    private Cart cartWithItem(Long itemId, TicketType ticketType, int quantity) {
        Cart cart = emptyCart();
        CartItem item = CartItem.builder()
                .id(itemId)
                .cart(cart)
                .ticketType(ticketType)
                .quantity(quantity)
                .build();
        cart.getItems().add(item);
        return cart;
    }
}
