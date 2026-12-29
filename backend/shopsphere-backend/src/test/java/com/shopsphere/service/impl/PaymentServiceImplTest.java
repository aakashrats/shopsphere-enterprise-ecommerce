
package com.shopsphere.service.impl;

import com.shopsphere.entity.Order;
import com.shopsphere.entity.Payment;
import com.shopsphere.entity.User;
import com.shopsphere.repository.OrderRepository;
import com.shopsphere.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentServiceImplTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @InjectMocks
    private PaymentServiceImpl paymentService;

    private User user;
    private Order order;
    private Payment payment;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(1L);

        order = new Order();
        order.setId(10L);
        order.setUser(user);
        order.setStatus("PLACED");
        order.setTotalAmount(new BigDecimal("125.00"));

        payment = new Payment();
        payment.setId(100L);
        payment.setOrder(order);
        payment.setPaymentReference("PAY-TEST-123");
        payment.setPaymentMethod("MOCK");
        payment.setStatus("PENDING");
        payment.setAmount(new BigDecimal("125.00"));
    }

    @Test
    void initiatePayment_shouldRejectInvalidUserId() {
        assertThrows(IllegalArgumentException.class,
                () -> paymentService.initiatePayment(0L, 10L));

        verifyNoInteractions(orderRepository, paymentRepository);
    }

    @Test
    void initiatePayment_shouldRejectInvalidOrderId() {
        assertThrows(IllegalArgumentException.class,
                () -> paymentService.initiatePayment(1L, -10L));

        verifyNoInteractions(orderRepository, paymentRepository);
    }

    @Test
    void initiatePayment_shouldRejectOrderNotFound() {
        when(orderRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> paymentService.initiatePayment(1L, 10L));

        verify(paymentRepository, never())
                .findAllByOrderIdOrderByCreatedAtDesc(any());
    }

    @Test
    void initiatePayment_shouldRejectAnotherUsersOrder() {
        user.setId(2L);

        when(orderRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(order));

        assertThrows(IllegalArgumentException.class,
                () -> paymentService.initiatePayment(1L, 10L));

        verifyNoInteractions(paymentRepository);
    }

    @Test
    void initiatePayment_shouldRejectNonPlacedOrder() {
        order.setStatus("CANCELLED");

        when(orderRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(order));

        assertThrows(IllegalArgumentException.class,
                () -> paymentService.initiatePayment(1L, 10L));

        verifyNoInteractions(paymentRepository);
    }

    @Test
    void initiatePayment_shouldReturnExistingPendingPayment() {
        when(orderRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(order));
        when(paymentRepository.findAllByOrderIdOrderByCreatedAtDesc(10L))
                .thenReturn(List.of(payment));

        Payment result = paymentService.initiatePayment(1L, 10L);

        assertSame(payment, result);
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void initiatePayment_shouldReturnExistingSuccessfulPayment() {
        payment.setStatus("SUCCESS");

        when(orderRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(order));
        when(paymentRepository.findAllByOrderIdOrderByCreatedAtDesc(10L))
                .thenReturn(List.of(payment));

        Payment result = paymentService.initiatePayment(1L, 10L);

        assertSame(payment, result);
        verify(paymentRepository, never()).save(any(Payment.class));
    }

    @Test
    void initiatePayment_shouldCreateNewPayment() {
        when(orderRepository.findByIdForUpdate(10L))
                .thenReturn(Optional.of(order));
        when(paymentRepository.findAllByOrderIdOrderByCreatedAtDesc(10L))
                .thenReturn(List.of());
        when(paymentRepository.save(any(Payment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Payment result = paymentService.initiatePayment(1L, 10L);

        assertNotNull(result);
        assertSame(order, result.getOrder());
        assertEquals("MOCK", result.getPaymentMethod());
        assertEquals("PENDING", result.getStatus());
        assertEquals(new BigDecimal("125.00"), result.getAmount());
        assertTrue(result.getPaymentReference().startsWith("PAY-"));

        verify(paymentRepository).save(any(Payment.class));
    }

    @Test
    void processMockPayment_shouldRejectBlankReference() {
        assertThrows(IllegalArgumentException.class,
                () -> paymentService.processMockPayment(1L, " ", true));

        verifyNoInteractions(paymentRepository);
    }

    @Test
    void processMockPayment_shouldRejectInvalidUserId() {
        assertThrows(IllegalArgumentException.class,
                () -> paymentService.processMockPayment(0L, "PAY-TEST-123", true));

        verifyNoInteractions(paymentRepository);
    }

    @Test
    void processMockPayment_shouldRejectPaymentNotFound() {
        when(paymentRepository.findByPaymentReferenceForUpdate("PAY-TEST-123"))
                .thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> paymentService.processMockPayment(1L, "PAY-TEST-123", true));
    }

    @Test
    void processMockPayment_shouldRejectAnotherUsersPayment() {
        user.setId(2L);

        when(paymentRepository.findByPaymentReferenceForUpdate("PAY-TEST-123"))
                .thenReturn(Optional.of(payment));

        assertThrows(IllegalArgumentException.class,
                () -> paymentService.processMockPayment(1L, "PAY-TEST-123", true));
    }

    @Test
    void processMockPayment_shouldReturnAlreadySuccessfulPayment() {
        payment.setStatus("SUCCESS");

        when(paymentRepository.findByPaymentReferenceForUpdate("PAY-TEST-123"))
                .thenReturn(Optional.of(payment));

        Payment result = paymentService.processMockPayment(
                1L, "PAY-TEST-123", true);

        assertSame(payment, result);
        verify(paymentRepository, never()).save(any(Payment.class));
        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void processMockPayment_shouldRejectChangingSuccessToFailed() {
        payment.setStatus("SUCCESS");

        when(paymentRepository.findByPaymentReferenceForUpdate("PAY-TEST-123"))
                .thenReturn(Optional.of(payment));

        assertThrows(IllegalArgumentException.class,
                () -> paymentService.processMockPayment(
                        1L, "PAY-TEST-123", false));
    }

    @Test
    void processMockPayment_shouldRejectReprocessingFailedPayment() {
        payment.setStatus("FAILED");

        when(paymentRepository.findByPaymentReferenceForUpdate("PAY-TEST-123"))
                .thenReturn(Optional.of(payment));

        assertThrows(IllegalArgumentException.class,
                () -> paymentService.processMockPayment(
                        1L, "PAY-TEST-123", true));
    }

    @Test
    void processMockPayment_shouldRejectUnknownPaymentStatus() {
        payment.setStatus("CREATED");

        when(paymentRepository.findByPaymentReferenceForUpdate("PAY-TEST-123"))
                .thenReturn(Optional.of(payment));

        assertThrows(IllegalArgumentException.class,
                () -> paymentService.processMockPayment(
                        1L, "PAY-TEST-123", true));
    }

    @Test
    void processMockPayment_shouldRejectNonPlacedOrder() {
        order.setStatus("CANCELLED");

        when(paymentRepository.findByPaymentReferenceForUpdate("PAY-TEST-123"))
                .thenReturn(Optional.of(payment));

        assertThrows(IllegalArgumentException.class,
                () -> paymentService.processMockPayment(
                        1L, "PAY-TEST-123", true));
    }

    @Test
    void processMockPayment_shouldMarkPaymentAndOrderSuccessful() {
        when(paymentRepository.findByPaymentReferenceForUpdate("PAY-TEST-123"))
                .thenReturn(Optional.of(payment));
        when(paymentRepository.save(any(Payment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Payment result = paymentService.processMockPayment(
                1L, "PAY-TEST-123", true);

        assertEquals("SUCCESS", result.getStatus());
        assertEquals("CONFIRMED", order.getStatus());

        verify(paymentRepository).save(payment);
        verify(orderRepository).save(order);
    }

    @Test
    void processMockPayment_shouldMarkPaymentFailed() {
        when(paymentRepository.findByPaymentReferenceForUpdate("PAY-TEST-123"))
                .thenReturn(Optional.of(payment));
        when(paymentRepository.save(any(Payment.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Payment result = paymentService.processMockPayment(
                1L, "PAY-TEST-123", false);

        assertEquals("FAILED", result.getStatus());
        assertEquals("PLACED", order.getStatus());

        verify(paymentRepository).save(payment);
        verify(orderRepository, never()).save(any(Order.class));
    }

    @Test
    void getPaymentByReference_shouldReturnPaymentForOwner() {
        when(paymentRepository.findByPaymentReference("PAY-TEST-123"))
                .thenReturn(Optional.of(payment));

        Payment result = paymentService.getPaymentByReference(
                1L, "PAY-TEST-123");

        assertSame(payment, result);
    }

    @Test
    void getPaymentByReference_shouldRejectBlankReference() {
        assertThrows(IllegalArgumentException.class,
                () -> paymentService.getPaymentByReference(1L, " "));
    }

    @Test
    void getPaymentByReference_shouldRejectAnotherUsersPayment() {
        user.setId(2L);

        when(paymentRepository.findByPaymentReference("PAY-TEST-123"))
                .thenReturn(Optional.of(payment));

        assertThrows(IllegalArgumentException.class,
                () -> paymentService.getPaymentByReference(
                        1L, "PAY-TEST-123"));
    }
}
