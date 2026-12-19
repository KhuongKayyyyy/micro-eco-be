package com.example.orderService.service;

import com.example.orderService.client.InventoryClient;
import com.example.orderService.client.ProductClient;
import com.example.orderService.client.dto.ProductSnapshot;
import com.example.orderService.client.dto.ReservationResponse;
import com.example.orderService.entity.OrderRecord;
import com.example.orderService.repository.OrderRepository;
import com.example.shared.exception.InsufficientResourceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrderServicePricingTest {

    private OrderRepository orderRepository;
    private ProductClient productClient;
    private InventoryClient inventoryClient;
    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderRepository = mock(OrderRepository.class);
        productClient = mock(ProductClient.class);
        inventoryClient = mock(InventoryClient.class);
        orderService = new OrderService(orderRepository, productClient, inventoryClient,
                mock(com.example.orderService.client.CartClient.class),
                mock(com.example.orderService.client.ShippingClient.class));
        when(orderRepository.findByIdempotencyKey("key-1")).thenReturn(Optional.empty());
        when(orderRepository.save(any(OrderRecord.class))).thenAnswer(inv -> inv.getArgument(0));

        ProductSnapshot snapshot = new ProductSnapshot();
        snapshot.setProductId("p1");
        snapshot.setSku("SKU-1");
        snapshot.setName("Real name");
        snapshot.setSalePrice(new BigDecimal("1000"));
        when(productClient.getSkuSnapshot("SKU-1")).thenReturn(snapshot);
    }

    private OrderService.CheckoutRequest request() {
        OrderService.CheckoutItemRequest item = new OrderService.CheckoutItemRequest();
        item.setProductId("p1");
        item.setSku("SKU-1");
        item.setProductName("Fake name");
        item.setQuantity(2);
        item.setUnitPrice(new BigDecimal("1"));
        OrderService.CheckoutRequest request = new OrderService.CheckoutRequest();
        request.setItems(List.of(item));
        request.setShippingAddressId("addr-1");
        request.setShippingFee(BigDecimal.ZERO);
        return request;
    }

    @Test
    void checkoutIgnoresClientPriceAndStoresReservation() {
        ReservationResponse reservation = new ReservationResponse();
        reservation.setReservationId("res-1");
        reservation.setStatus("SUCCESS");
        when(inventoryClient.reserve(any())).thenReturn(reservation);

        OrderService.CheckoutResponse response = orderService.checkout("u1", "key-1", request());

        assertEquals(new BigDecimal("2000"), response.getSubtotal());
        assertEquals(new BigDecimal("2000"), response.getTotal());
        org.mockito.ArgumentCaptor<OrderRecord> captor = org.mockito.ArgumentCaptor.forClass(OrderRecord.class);
        verify(orderRepository).save(captor.capture());
        assertEquals("res-1", captor.getValue().getReservationId());
        assertEquals("Real name", captor.getValue().getItems().get(0).getProductName());
        assertEquals(new BigDecimal("1000"), captor.getValue().getItems().get(0).getUnitPrice());
    }

    @Test
    void checkoutFailsAndReleasesWhenStockInsufficient() {
        ReservationResponse reservation = new ReservationResponse();
        reservation.setReservationId("res-2");
        reservation.setStatus("PARTIAL_FAILURE");
        ReservationResponse.Item failed = new ReservationResponse.Item();
        failed.setSku("SKU-1");
        failed.setSuccess(false);
        failed.setFailureReason("Insufficient stock. Available: 1");
        reservation.setItems(List.of(failed));
        when(inventoryClient.reserve(any())).thenReturn(reservation);

        assertThrows(InsufficientResourceException.class, () -> orderService.checkout("u1", "key-1", request()));
        verify(inventoryClient).release("res-2");
        verify(orderRepository, never()).save(any());
    }
}
