package com.example.cartService.service.impl;

import com.example.cartService.client.InventoryClient;
import com.example.cartService.client.ProductClient;
import com.example.cartService.client.UserClient;
import com.example.cartService.client.dto.StockBatchResponse;
import com.example.cartService.dto.CartResponse;
import com.example.cartService.dto.UpdateItemRequest;
import com.example.cartService.entity.Cart;
import com.example.cartService.exception.CartLockedException;
import com.example.cartService.repository.CartRepository;
import com.example.shared.exception.ForbiddenException;
import com.example.shared.exception.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class CartServiceImplTest {

    private CartRepository cartRepository;
    private ProductClient productClient;
    private InventoryClient inventoryClient;
    private CartServiceImpl service;

    @BeforeEach
    void setUp() {
        cartRepository = mock(CartRepository.class);
        productClient = mock(ProductClient.class);
        inventoryClient = mock(InventoryClient.class);
        service = new CartServiceImpl(cartRepository, productClient, inventoryClient, mock(UserClient.class));
        when(cartRepository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private static Cart.CartItem item(String id, String sku, String price, int quantity, boolean selected) {
        return Cart.CartItem.builder()
                .itemId(id)
                .productId("p-" + sku)
                .sku(sku)
                .productName("Name " + sku)
                .unitPrice(new BigDecimal(price))
                .quantity(quantity)
                .selected(selected)
                .build();
    }

    private static Cart cart(String userId, String voucher, Cart.CartItem... items) {
        return Cart.builder()
                .id("cart-" + userId)
                .userId(userId)
                .voucherCode(voucher)
                .locked(false)
                .items(new ArrayList<>(List.of(items)))
                .build();
    }

    private static StockBatchResponse stock(String sku, int available) {
        StockBatchResponse.StockItem stockItem = new StockBatchResponse.StockItem();
        stockItem.setSku(sku);
        stockItem.setAvailableQuantity(available);
        StockBatchResponse response = new StockBatchResponse();
        response.setItems(List.of(stockItem));
        return response;
    }

    @Test
    void voucherRulesAreCappedAtSubtotal() {
        assertEquals(new BigDecimal("20000"), CartServiceImpl.computeVoucherDiscount("SAVE10", new BigDecimal("200000")));
        assertEquals(new BigDecimal("50000"), CartServiceImpl.computeVoucherDiscount("WELCOME1", new BigDecimal("200000")));
        assertEquals(new BigDecimal("30000"), CartServiceImpl.computeVoucherDiscount("WELCOME1", new BigDecimal("30000")));
        assertEquals(BigDecimal.ZERO, CartServiceImpl.computeVoucherDiscount("WELCOME1", BigDecimal.ZERO));
    }

    @Test
    void selectedOnlyUpdateKeepsQuantityAndRecomputesVoucher() {
        Cart cart = cart("u1", "SAVE10", item("i1", "A", "100000", 2, true), item("i2", "B", "100000", 1, true));
        cart.setVoucherDiscount(new BigDecimal("30000"));
        when(cartRepository.findByUserId("u1")).thenReturn(Optional.of(cart));
        when(inventoryClient.getStockBatch(any())).thenReturn(stock("A", 5));

        UpdateItemRequest request = new UpdateItemRequest();
        request.setSelected(false);
        CartResponse response = service.updateItem("u1", "i2", request);

        verifyNoInteractions(productClient);
        assertEquals(2, cart.getItems().get(0).getQuantity());
        assertEquals(0, new BigDecimal("20000").compareTo(response.getVoucherDiscount()));
        assertEquals(0, new BigDecimal("180000").compareTo(response.getTotal()));
    }

    @Test
    void updateWithoutAnyFieldIsRejected() {
        assertThrows(ValidationException.class, () -> service.updateItem("u1", "i1", new UpdateItemRequest()));
        verify(cartRepository, never()).save(any());
    }

    @Test
    void lockedCartRejectsChanges() {
        Cart cart = cart("u1", null, item("i1", "A", "100", 1, true));
        cart.setLocked(true);
        when(cartRepository.findByUserId("u1")).thenReturn(Optional.of(cart));

        assertThrows(CartLockedException.class, () -> service.removeItem("u1", "i1"));
    }

    @Test
    void stockFlagsComeFromInventoryAndAreNullWhenInventoryIsDown() {
        Cart cart = cart("u1", null, item("i1", "A", "100", 3, true));
        when(cartRepository.findByUserId("u1")).thenReturn(Optional.of(cart));

        when(inventoryClient.getStockBatch(any())).thenReturn(stock("A", 2));
        CartResponse low = service.getCart("u1");
        assertEquals(2, low.getItems().get(0).getAvailableQuantity());
        assertEquals(false, low.getItems().get(0).getInStock());

        when(inventoryClient.getStockBatch(any())).thenReturn(null);
        CartResponse unknown = service.getCart("u1");
        assertNull(unknown.getItems().get(0).getInStock());
        assertNull(unknown.getItems().get(0).getAvailableQuantity());
    }

    @Test
    void mergeFromGuestSumsQuantitiesBySkuAndDeletesGuestCart() {
        Cart guest = cart("GUEST_abc", null, item("g1", "A", "100", 2, true), item("g2", "C", "50", 1, false));
        Cart user = cart("u1", null, item("u1i", "A", "100", 1, false));
        when(cartRepository.findByUserId("GUEST_abc")).thenReturn(Optional.of(guest));
        when(cartRepository.findByUserId("u1")).thenReturn(Optional.of(user));
        when(inventoryClient.getStockBatch(any())).thenReturn(stock("A", 10));

        CartResponse response = service.mergeFromGuest("u1", "GUEST_abc");

        assertEquals(2, response.getItems().size());
        CartResponse.CartItemResponse merged = response.getItems().stream()
                .filter(i -> "A".equals(i.getSku())).findFirst().orElseThrow();
        assertEquals(3, merged.getQuantity());
        assertTrue(merged.getSelected());
        verify(cartRepository).delete(guest);
    }

    @Test
    void mergeFromGuestRejectsGuestCallerAndBadGuestId() {
        assertThrows(ForbiddenException.class, () -> service.mergeFromGuest("GUEST_x", "GUEST_abc"));
        assertThrows(ValidationException.class, () -> service.mergeFromGuest("u1", "someone-else"));
    }

    @Test
    void removePurchasedDropsOnlySelectedLinesAndClearsVoucher() {
        Cart cart = cart("u1", "SAVE10", item("i1", "A", "100", 1, true), item("i2", "B", "100", 1, false));
        when(cartRepository.findByUserId("u1")).thenReturn(Optional.of(cart));

        service.removePurchasedItems("u1", List.of("A", "B"));

        assertEquals(1, cart.getItems().size());
        assertEquals("B", cart.getItems().get(0).getSku());
        assertNull(cart.getVoucherCode());
        assertNull(cart.getVoucherDiscount());
    }
}
