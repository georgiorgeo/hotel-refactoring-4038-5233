package gr.uoi.cse.hotel.service;

import gr.uoi.cse.hotel.model.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.*;

public class PaymentServiceTest extends ServiceTestBase {

    @Test
    void logsPaymentAndSendsReceipt() {
        Reservation r = reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"));
        when(reservations.findById(5L)).thenReturn(Optional.of(r));
        Payment saved = mock(Payment.class);
        when(saved.getId()).thenReturn(7L);
        when(payments.save(any())).thenReturn(saved);
        paymentService.recordPayment(5L, new BigDecimal("50"), "CARD", "TX-1", "anna", true);
        ArgumentCaptor<HotelEvent> event = ArgumentCaptor.forClass(HotelEvent.class);
        verify(events).save(event.capture());
        assertEquals("PAYMENT", event.getValue().getEntityType());
        assertEquals(7L, event.getValue().getEntityId());
        assertEquals("RECEIVED", event.getValue().getAction());
        assertEquals("anna", event.getValue().getActor());
        assertEquals("reservation=RSV-X, amount=50", event.getValue().getDetails());
        assertNotNull(event.getValue().getOccurredAt());
        assertEquals(List.of("TO=maria@example.com|SUBJECT=Payment receipt|BODY=Received EUR 50 for RSV-X"), notifications.outbox());
    }

    @Test
    void fullPaymentMarksReservationPaid() {
        Reservation r = reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"));
        r.setPaidAmount(new BigDecimal("50"));
        when(reservations.findById(5L)).thenReturn(Optional.of(r));
        paymentService.recordPayment(5L, new BigDecimal("150"), "CASH", "RCPT-1", "test", false);
        assertEquals(PaymentStatus.PAID, r.getPaymentStatus());

    }

    @Test
    void paymentConfirmsPendingReservation() {
        Reservation r = reservation(ReservationStatus.PENDING, new BigDecimal("200"));
        when(reservations.findById(5L)).thenReturn(Optional.of(r));
        paymentService.recordPayment(5L, new BigDecimal("50"), "CARD", "TX-1", "test", false);
        assertEquals(ReservationStatus.CONFIRMED, r.getStatus());
        assertEquals(PaymentStatus.PARTIALLY_PAID, r.getPaymentStatus());
        assertEquals(new BigDecimal("50"), r.getPaidAmount());

    }
}
