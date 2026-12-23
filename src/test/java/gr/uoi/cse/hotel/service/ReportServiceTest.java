package gr.uoi.cse.hotel.service;

import gr.uoi.cse.hotel.model.HotelEvent;
import gr.uoi.cse.hotel.model.Reservation;
import gr.uoi.cse.hotel.model.ReservationStatus;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

public class ReportServiceTest extends ServiceTestBase {

    @Test
    void reportsCsvRowsAndTextDetails() {
        Reservation confirmed = reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"));
        confirmed.setCheckInDate(LocalDate.of(2027, 2, 1));
        confirmed.setCheckOutDate(LocalDate.of(2027, 2, 4));
        Reservation cancelled = reservation(ReservationStatus.CANCELLED, new BigDecimal("90"));
        cancelled.setCheckInDate(LocalDate.of(2027, 2, 10));
        cancelled.setCheckOutDate(LocalDate.of(2027, 2, 12));
        when(reservations.findAllByOrderByCheckInDateDesc()).thenReturn(List.of(cancelled, confirmed));
        LocalDate from = LocalDate.of(2027, 2, 1);
        LocalDate to = LocalDate.of(2027, 2, 28);

        assertEquals("code,guest,room,arrival,status,total\n" + "RSV-X,Maria Doe,102,2027-02-01,CONFIRMED,200\n",
                reportService.managementReport(from, to, false, false, "CSV"));
        assertEquals("HOTEL MANAGEMENT REPORT\nPeriod: 2027-02-01 - 2027-02-28\nReservations: 2\nRoom nights: 5\n"
                + "Revenue: EUR 200\n" + "RSV-X | Maria Doe | room 102 | CANCELLED | EUR 90\n"
                + "RSV-X | Maria Doe | room 102 | CONFIRMED | EUR 200\n", reportService.managementReport(from, to, true, true, "TEXT"));
    }

    @Test
    void reportsPeriodSummaryAndLogsReport() {
        Reservation r = reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"));
        r.setCheckInDate(LocalDate.of(2027, 2, 1));
        r.setCheckOutDate(LocalDate.of(2027, 2, 4));
        when(reservations.findAllByOrderByCheckInDateDesc()).thenReturn(List.of(r));
        String report = reportService.managementReport(LocalDate.of(2027, 2, 1),
                LocalDate.of(2027, 2, 28), false, false, "TEXT");
        assertEquals("HOTEL MANAGEMENT REPORT\nPeriod: 2027-02-01 - 2027-02-28\nReservations: 1\nRoom nights: 3\n"
                + "Revenue: EUR 200\n", report);
        ArgumentCaptor<HotelEvent> event = ArgumentCaptor.forClass(HotelEvent.class);
        verify(events).save(event.capture());
        assertEquals("REPORT", event.getValue().getEntityType());
        assertNull(event.getValue().getEntityId());
        assertEquals("GENERATED", event.getValue().getAction());
        assertEquals("manager", event.getValue().getActor());
        assertEquals("period=2027-02-01/2027-02-28, rows=1",
                event.getValue().getDetails());
        assertNotNull(event.getValue().getOccurredAt());
    }

    @Test
    void reportRejectsReversedPeriod() {
        assertThrows(IllegalArgumentException.class, () -> reportService.managementReport(LocalDate.of(2027, 2, 2),
                LocalDate.of(2027, 2, 1), false, true, "TEXT"));

    }

}
