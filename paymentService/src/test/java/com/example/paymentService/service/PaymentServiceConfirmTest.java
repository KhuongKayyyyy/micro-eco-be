package com.example.paymentService.service;

import com.example.paymentService.client.OrderClient;
import com.example.paymentService.entity.PaymentIntentRecord;
import com.example.paymentService.entity.PaymentIntentStatus;
import com.example.paymentService.entity.PaymentRecord;
import com.example.paymentService.entity.PaymentStatus;
import com.example.paymentService.repository.PaymentIntentRepository;
import com.example.paymentService.repository.PaymentRepository;
import com.example.shared.exception.ConflictException;
import com.example.shared.exception.ExternalServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PaymentServiceConfirmTest {

    private PaymentIntentRepository intentRepository;
    private PaymentRepository paymentRepository;
    private OrderClient orderClient;
    private PaymentService paymentService;

    @BeforeEach
    void setUp() {
        intentRepository = mock(PaymentIntentRepository.class);
        paymentRepository = mock(PaymentRepository.class);
        orderClient = mock(OrderClient.class);
        paymentService = new PaymentService(intentRepository, paymentRepository, orderClient);
        when(paymentRepository.save(any(PaymentRecord.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    private PaymentIntentRecord intent(PaymentIntentStatus status) {
        return PaymentIntentRecord.builder()
                .id("i1").orderId("o1").amount(new BigDecimal("1000")).currency("VND").provider("MOCK")
                .status(status).build();
    }

    @Test
    void confirmRecordsPaidPaymentAndNotifiesOrder() {
        when(intentRepository.findById("i1")).thenReturn(Optional.of(intent(PaymentIntentStatus.REQUIRES_CONFIRMATION)));

        PaymentService.PaymentResponse response = paymentService.confirmIntent("i1");

        assertEquals("PAID", response.getStatus());
        verify(orderClient).updatePaymentStatus("o1", new OrderClient.PaymentStatusUpdate("PAID"));
    }

    @Test
    void confirmIsIdempotentForConfirmedIntent() {
        PaymentRecord existing = PaymentRecord.builder().id("p1").orderId("o1").status(PaymentStatus.PAID).build();
        when(intentRepository.findById("i1")).thenReturn(Optional.of(intent(PaymentIntentStatus.CONFIRMED)));
        when(paymentRepository.findByOrderId("o1")).thenReturn(Optional.of(existing));

        PaymentService.PaymentResponse response = paymentService.confirmIntent("i1");

        assertEquals("p1", response.getPaymentId());
        verify(paymentRepository, never()).save(any());
        verify(orderClient).updatePaymentStatus("o1", new OrderClient.PaymentStatusUpdate("PAID"));
    }

    @Test
    void confirmRejectsCanceledIntent() {
        when(intentRepository.findById("i1")).thenReturn(Optional.of(intent(PaymentIntentStatus.CANCELED)));

        assertThrows(ConflictException.class, () -> paymentService.confirmIntent("i1"));
        verify(orderClient, never()).updatePaymentStatus(any(), any());
    }

    @Test
    void internalFailureMarksOrderPaymentFailed() {
        when(intentRepository.findById("i1")).thenReturn(Optional.of(intent(PaymentIntentStatus.REQUIRES_CONFIRMATION)));
        when(paymentRepository.save(any(PaymentRecord.class))).thenThrow(new IllegalStateException("db down"));

        assertThrows(IllegalStateException.class, () -> paymentService.confirmIntent("i1"));
        verify(orderClient).updatePaymentStatus("o1", new OrderClient.PaymentStatusUpdate("FAILED"));
    }

    @Test
    void orderServiceFailureSurfacesAsExternalServiceError() {
        when(intentRepository.findById("i1")).thenReturn(Optional.of(intent(PaymentIntentStatus.REQUIRES_CONFIRMATION)));
        doThrow(new ExternalServiceException("down")).when(orderClient).updatePaymentStatus(eq("o1"), any());

        assertThrows(ExternalServiceException.class, () -> paymentService.confirmIntent("i1"));
    }
}
