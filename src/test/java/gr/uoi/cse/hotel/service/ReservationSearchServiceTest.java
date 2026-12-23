package gr.uoi.cse.hotel.service;

import gr.uoi.cse.hotel.model.PaymentStatus;
import gr.uoi.cse.hotel.model.Reservation;
import gr.uoi.cse.hotel.model.ReservationStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

public class ReservationSearchServiceTest extends ServiceTestBase {

    @Test
    void searchAppliesEveryFilter() {
        LocalDate from = LocalDate.of(2027, 3, 1);
        LocalDate to = LocalDate.of(2027, 3, 31);
        Reservation match =
                searchable("RSV-1", from.plusDays(5), "PHONE", ReservationStatus.CONFIRMED, PaymentStatus.UNPAID);
        when(reservations.findAllByOrderByCheckInDateDesc())
                .thenReturn(List.of(match,
                        searchable("OTHER", from.plusDays(5), "PHONE", ReservationStatus.CONFIRMED, PaymentStatus.UNPAID),
                        searchable("RSV-2", from.minusDays(20), "PHONE", ReservationStatus.CONFIRMED, PaymentStatus.UNPAID),
                        searchable("RSV-3", to.plusDays(1), "PHONE", ReservationStatus.CONFIRMED, PaymentStatus.UNPAID),
                        searchable("RSV-4", from.plusDays(5), "DIRECT", ReservationStatus.CONFIRMED, PaymentStatus.UNPAID),
                        searchable("RSV-5", from.plusDays(5), "PHONE", ReservationStatus.PENDING, PaymentStatus.UNPAID),
                        searchable("RSV-6", from.plusDays(5), "PHONE", ReservationStatus.CONFIRMED, PaymentStatus.PAID)));
        assertEquals(List.of(match), reservationSearch.searchReservations("rsv", "CONFIRMED", from, to, "PHONE", true));
        assertEquals(7, reservationSearch.searchReservations(null, "ALL", null, null, "ALL", false).size());
    }

    private Reservation searchable(String code, LocalDate checkIn, String source, ReservationStatus status, PaymentStatus paymentStatus) {
        Reservation r = new Reservation();
        r.setCode(code);
        r.setGuest(guest);
        r.setRoom(room);
        r.setCheckInDate(checkIn);
        r.setCheckOutDate(checkIn.plusDays(2));
        r.setSource(source);
        r.setStatus(status);
        r.setPaymentStatus(paymentStatus);
        return r;
    }

}
