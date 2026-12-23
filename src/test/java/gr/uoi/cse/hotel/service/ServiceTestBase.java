package gr.uoi.cse.hotel.service;

import gr.uoi.cse.hotel.model.*;
import gr.uoi.cse.hotel.repository.*;
import org.junit.jupiter.api.BeforeEach;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.mockito.Mockito.*;

abstract class ServiceTestBase {

    RoomRepository rooms = mock(RoomRepository.class);
    GuestRepository guests = mock(GuestRepository.class);
    ReservationRepository reservations = mock(ReservationRepository.class);
    PaymentRepository payments = mock(PaymentRepository.class);
    EventRepository events = mock(EventRepository.class);

    NotificationService notifications = new NotificationService(events);
    ReservationSearchService reservationSearch = new ReservationSearchService(reservations);
    PaymentService paymentService = new PaymentService(payments, reservations, reservationSearch, notifications);
    RoomService roomService = new RoomService(rooms, notifications);
    GuestService guestService = new GuestService(guests, notifications);
    StayService stayService = new StayService(reservations, guests, rooms, reservationSearch, paymentService, notifications);
    ReportService reportService = new ReportService(reservations, notifications);
    ReservationService reservationService = new ReservationService(reservations, reservationSearch, roomService,
            guestService, new PricingService(), paymentService, notifications);

    Room room;
    Guest guest;

    @BeforeEach
    void setup() {
        room = new Room("102", RoomType.DOUBLE, 2, new BigDecimal("100"));
        guest = new Guest("Maria", "Doe", "maria@example.com", "6900000000", "Greece", "AA123");
        when(rooms.findById(1L)).thenReturn(Optional.of(room));
        when(guests.findById(1L)).thenReturn(Optional.of(guest));
        when(reservations.overlapping(anyLong(), any(), any())).thenReturn(List.of());
        when(reservations.save(any())).thenAnswer(x -> x.getArgument(0));
        when(guests.save(any())).thenAnswer(x -> x.getArgument(0));
        when(payments.save(any())).thenAnswer(x -> x.getArgument(0));
    }

    Reservation reservation(ReservationStatus status, BigDecimal total) {
        Reservation r = new Reservation();
        r.setGuest(guest);
        r.setRoom(room);
        r.setCode("RSV-X");
        r.setStatus(status);
        r.setPaymentStatus(PaymentStatus.UNPAID);
        r.setPaidAmount(BigDecimal.ZERO);
        r.setTotalAmount(total);
        r.setRoomAmount(total);
        r.setCheckInDate(LocalDate.now().plusDays(10));
        r.setCheckOutDate(LocalDate.now().plusDays(12));
        return r;
    }
}
