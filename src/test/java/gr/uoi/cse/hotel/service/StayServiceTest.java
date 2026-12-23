package gr.uoi.cse.hotel.service;

import gr.uoi.cse.hotel.model.HotelEvent;
import gr.uoi.cse.hotel.model.PaymentStatus;
import gr.uoi.cse.hotel.model.Reservation;
import gr.uoi.cse.hotel.model.ReservationStatus;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class StayServiceTest extends ServiceTestBase {

    @Test
    void logsCheckInAndWelcomesGuest() {
        Reservation r = reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"));
        r.setCheckInDate(LocalDate.now());
        when(reservations.findById(5L)).thenReturn(Optional.of(r));
        stayService.checkIn(5L,
                new CheckInRequest(2, 0, "AB12345", true, " late arrival "), "anna", true);
        ArgumentCaptor<HotelEvent> event = ArgumentCaptor.forClass(HotelEvent.class);
        verify(events).save(event.capture());
        assertEquals("RESERVATION", event.getValue().getEntityType());
        assertEquals(5L, event.getValue().getEntityId());
        assertEquals("CHECKED_IN", event.getValue().getAction());
        assertEquals("anna", event.getValue().getActor());
        assertEquals("guests=2, notes=late arrival", event.getValue().getDetails());
        assertNotNull(event.getValue().getOccurredAt());
        assertEquals(List.of("TO=maria@example.com|SUBJECT=Welcome|BODY=Welcome to our hotel. Room 102"), notifications.outbox());
    }

    @Test
    void logsCheckOutAndEmailsInvoice() {
        Reservation r = reservation(ReservationStatus.CHECKED_IN, new BigDecimal("200"));
        r.setPaidAmount(new BigDecimal("215"));
        when(reservations.findById(5L)).thenReturn(Optional.of(r));
        stayService.checkOut(5L,
                new CheckOutRequest(new BigDecimal("10"), BigDecimal.ZERO, new BigDecimal("5"), "CARD", "REF-1"), "anna", true);
        ArgumentCaptor<HotelEvent> event = ArgumentCaptor.forClass(HotelEvent.class);
        verify(events).save(event.capture());
        assertEquals("RESERVATION", event.getValue().getEntityType());
        assertEquals(5L, event.getValue().getEntityId());
        assertEquals("CHECKED_OUT", event.getValue().getAction());
        assertEquals("anna", event.getValue().getActor());
        assertEquals("extra charges=15, total=215", event.getValue().getDetails());
        assertNotNull(event.getValue().getOccurredAt());
        assertEquals(List.of("TO=maria@example.com|SUBJECT=Invoice RSV-X|BODY=Total EUR 215, paid EUR 215"), notifications.outbox());
    }

    @Test
    void checkoutAddsChargesAndLoyaltyPoints() {
        Reservation r = reservation(ReservationStatus.CHECKED_IN, new BigDecimal("200"));
        r.setPaidAmount(new BigDecimal("200"));
        r.setPaymentStatus(PaymentStatus.PAID);
        when(reservations.findById(5L)).thenReturn(Optional.of(r));
        stayService.checkOut(5L, new CheckOutRequest(new BigDecimal("10"), BigDecimal.ZERO, new BigDecimal("5"), "CARD", "OUT-1"), "test",
                false);
        assertEquals(new BigDecimal("215"), r.getTotalAmount());
        assertEquals(ReservationStatus.CHECKED_OUT, r.getStatus());
        assertEquals(1, guest.getStays());
        assertEquals(21, guest.getLoyaltyPoints());

    }
}
