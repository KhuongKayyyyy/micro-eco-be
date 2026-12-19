package com.example.orderService.service;

import com.example.orderService.client.CartClient;
import com.example.orderService.client.InventoryClient;
import com.example.orderService.client.ProductClient;
import com.example.orderService.client.ShippingClient;
import com.example.orderService.client.dto.CreateShipmentRequest;
import com.example.orderService.client.dto.ProductSnapshot;
import com.example.orderService.client.dto.RemovePurchasedRequest;
import com.example.orderService.client.dto.ReservationResponse;
import com.example.orderService.client.dto.ShipmentResponse;
import com.example.orderService.entity.OrderItemRecord;
import com.example.orderService.entity.OrderRecord;
import com.example.orderService.entity.OrderStatus;
import com.example.orderService.entity.PaymentStatus;
import com.example.orderService.entity.ShippingStatus;
import com.example.orderService.repository.OrderRepository;
import com.example.shared.exception.ConflictException;
import com.example.shared.exception.ExternalServiceException;
import com.example.shared.exception.InsufficientResourceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class OrderServiceRulesTest {

    private OrderRepository orderRepository;
    private ProductClient productClient;
    private InventoryClient inventoryClient;
    private CartClient cartClient;
    private ShippingClient shippingClient;
    private OrderService orderService;

    @BeforeEach
    void setUp() {
        orderRepository = mock(OrderRepository.class);
        productClient = mock(ProductClient.class);
        inventoryClient = mock(InventoryClient.class);
        cartClient = mock(CartClient.class);
        shippingClient = mock(ShippingClient.class);
        orderService = new OrderService(orderRepository, productClient, inventoryClient, cartClient, shippingClient);
        when(orderRepository.save(any(OrderRecord.class))).thenAnswer(inv -> inv.getArgument(0));
        when(orderRepository.findByIdempotencyKey(anyString())).thenReturn(Optional.empty());

        ProductSnapshot snapshot = new ProductSnapshot();
        snapshot.setProductId("p1");
        snapshot.setSku("SKU-1");
        snapshot.setName("Phone");
        snapshot.setThumbnail("http://img/1.png");
        snapshot.setConfigName("256GB");
        snapshot.setColor("Black");
        snapshot.setSalePrice(new BigDecimal("1000"));
        when(productClient.getSkuSnapshot("SKU-1")).thenReturn(snapshot);
    }

    private OrderRecord order(OrderStatus status, PaymentStatus payment) {
        return OrderRecord.builder()
                .id("o1")
                .userId("u1")
                .items(new ArrayList<>(List.of(OrderItemRecord.builder()
                        .productId("p1").sku("SKU-1").productName("Phone").quantity(2).build())))
                .total(new BigDecimal("2000"))
                .shippingFee(BigDecimal.ZERO)
                .paymentMethod("ONLINE")
                .status(status)
                .paymentStatus(payment)
                .shippingStatus(ShippingStatus.NOT_CREATED)
                .reservationId("res-1")
                .timeline(new ArrayList<>())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();
    }

    private OrderService.CheckoutRequest checkoutRequest(String paymentMethod) {
        OrderService.CheckoutItemRequest item = new OrderService.CheckoutItemRequest();
        item.setProductId("p1");
        item.setSku("SKU-1");
        item.setQuantity(2);
        OrderService.CheckoutRequest request = new OrderService.CheckoutRequest();
        request.setItems(List.of(item));
        request.setShippingAddressId("addr-1");
        request.setShippingFee(BigDecimal.ZERO);
        request.setPaymentMethod(paymentMethod);
        request.setNote("Leave at the door");
        return request;
    }

    private void reservationSucceeds() {
        ReservationResponse reservation = new ReservationResponse();
        reservation.setReservationId("res-1");
        reservation.setStatus("SUCCESS");
        when(inventoryClient.reserve(any())).thenReturn(reservation);
    }

    @Test
    void cancelAllowedFromPendingPaymentAndReleasesReservation() {
        when(orderRepository.findById("o1")).thenReturn(Optional.of(order(OrderStatus.PENDING_PAYMENT, PaymentStatus.PENDING)));

        orderService.cancelOrder("u1", "o1");

        verify(inventoryClient).release("res-1");
        ArgumentCaptor<OrderRecord> captor = ArgumentCaptor.forClass(OrderRecord.class);
        verify(orderRepository).save(captor.capture());
        assertEquals(OrderStatus.CANCELED, captor.getValue().getStatus());
    }

    @Test
    void cancelRejectedFromShipping() {
        when(orderRepository.findById("o1")).thenReturn(Optional.of(order(OrderStatus.SHIPPING, PaymentStatus.PAID)));

        ConflictException ex = assertThrows(ConflictException.class, () -> orderService.cancelOrder("u1", "o1"));

        assertEquals("INVALID_ORDER_STATE", ex.getErrorCode());
        verify(orderRepository, never()).save(any());
    }

    @Test
    void confirmReceivedOnlyFromShipping() {
        when(orderRepository.findById("o1")).thenReturn(Optional.of(order(OrderStatus.PAID, PaymentStatus.PAID)));
        assertThrows(ConflictException.class, () -> orderService.confirmReceived("u1", "o1"));

        when(orderRepository.findById("o1")).thenReturn(Optional.of(order(OrderStatus.SHIPPING, PaymentStatus.PAID)));
        orderService.confirmReceived("u1", "o1");
        ArgumentCaptor<OrderRecord> captor = ArgumentCaptor.forClass(OrderRecord.class);
        verify(orderRepository).save(captor.capture());
        assertEquals(OrderStatus.DELIVERED, captor.getValue().getStatus());
    }

    @Test
    void insufficientStockExposesStructuredDetails() {
        ReservationResponse reservation = new ReservationResponse();
        reservation.setReservationId("res-2");
        reservation.setStatus("PARTIAL_FAILURE");
        ReservationResponse.Item failed = new ReservationResponse.Item();
        failed.setSku("SKU-1");
        failed.setSuccess(false);
        failed.setAvailableQuantity(1);
        reservation.setItems(List.of(failed));
        when(inventoryClient.reserve(any())).thenReturn(reservation);

        InsufficientResourceException ex = assertThrows(InsufficientResourceException.class,
                () -> orderService.checkout("u1", "k", checkoutRequest("ONLINE")));

        assertEquals(1, ex.getDetails().size());
        OrderService.StockShortage shortage = (OrderService.StockShortage) ex.getDetails().get(0);
        assertEquals("SKU-1", shortage.getSku());
        assertEquals(2, shortage.getRequested());
        assertEquals(1, shortage.getAvailable());
    }

    @Test
    void codCheckoutCreatesShipmentStoresNoteAndClearsCart() {
        reservationSucceeds();
        ShipmentResponse shipment = new ShipmentResponse();
        shipment.setTrackingCode("TRK-1");
        shipment.setProvider("GHN");
        when(shippingClient.createShipment(anyString(), any(CreateShipmentRequest.class))).thenReturn(shipment);

        orderService.checkout("u1", "k", checkoutRequest("COD"));

        ArgumentCaptor<OrderRecord> captor = ArgumentCaptor.forClass(OrderRecord.class);
        verify(orderRepository, org.mockito.Mockito.atLeastOnce()).save(captor.capture());
        OrderRecord saved = captor.getValue();
        assertEquals("TRK-1", saved.getTrackingCode());
        assertEquals("Leave at the door", saved.getNote());
        assertEquals("256GB / Black", saved.getItems().get(0).getVariantLabel());
        assertEquals("http://img/1.png", saved.getItems().get(0).getThumbnail());
        ArgumentCaptor<RemovePurchasedRequest> cart = ArgumentCaptor.forClass(RemovePurchasedRequest.class);
        verify(cartClient).removePurchased(eq("u1"), cart.capture());
        assertEquals(List.of("SKU-1"), cart.getValue().getSkus());
    }

    @Test
    void checkoutSucceedsWhenShipmentAndCartCallsFail() {
        reservationSucceeds();
        when(shippingClient.createShipment(anyString(), any())).thenThrow(new ExternalServiceException("down"));
        doThrow(new ExternalServiceException("down")).when(cartClient).removePurchased(anyString(), any());

        OrderService.CheckoutResponse response = orderService.checkout("u1", "k", checkoutRequest("COD"));

        assertEquals("PENDING_PAYMENT", response.getStatus());
        assertEquals("NOT_CREATED", response.getShippingStatus());
    }

    @Test
    void onlinePaymentPaidCreatesShipment() {
        when(orderRepository.findById("o1")).thenReturn(Optional.of(order(OrderStatus.PENDING_PAYMENT, PaymentStatus.PENDING)));
        ShipmentResponse shipment = new ShipmentResponse();
        shipment.setTrackingCode("TRK-2");
        when(shippingClient.createShipment(eq("o1"), any())).thenReturn(shipment);
        OrderService.PaymentStatusUpdateRequest request = new OrderService.PaymentStatusUpdateRequest();
        request.setPaymentStatus("PAID");

        OrderService.OrderResponse response = orderService.updatePaymentStatus("o1", request);

        assertEquals("PAID", response.getStatus());
        assertEquals("TRK-2", response.getTrackingCode());
        verify(inventoryClient).confirm("res-1");
    }

    @Test
    void paidOnCanceledOrderIsRejected() {
        when(orderRepository.findById("o1")).thenReturn(Optional.of(order(OrderStatus.CANCELED, PaymentStatus.PENDING)));
        OrderService.PaymentStatusUpdateRequest request = new OrderService.PaymentStatusUpdateRequest();
        request.setPaymentStatus("PAID");

        assertThrows(ConflictException.class, () -> orderService.updatePaymentStatus("o1", request));
    }

    @Test
    void summaryHasItemCountAndFirstItem() {
        when(orderRepository.findByUserIdOrderByCreatedAtDesc("u1"))
                .thenReturn(List.of(order(OrderStatus.PAID, PaymentStatus.PAID)));

        OrderService.OrderSummaryResponse summary = orderService.listOrders("u1").get(0);

        assertEquals(2, summary.getItemCount());
        assertEquals("SKU-1", summary.getFirstItem().getSku());
        assertTrue(summary.getCreatedAt() != null);
    }

    @Test
    void purchasedDelegatesToDeliveredLookup() {
        when(orderRepository.existsByUserAndStatusAndProduct("u1", "DELIVERED", "p1")).thenReturn(true);

        assertTrue(orderService.hasPurchased("u1", "p1").isPurchased());
        assertFalse(orderService.hasPurchased("u1", "p2").isPurchased());
    }
}
