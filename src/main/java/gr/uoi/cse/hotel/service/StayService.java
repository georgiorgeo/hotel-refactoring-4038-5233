package gr.uoi.cse.hotel.service;

import gr.uoi.cse.hotel.model.Reservation;
import gr.uoi.cse.hotel.model.ReservationStatus;
import gr.uoi.cse.hotel.repository.GuestRepository;
import gr.uoi.cse.hotel.repository.ReservationRepository;
import gr.uoi.cse.hotel.repository.RoomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import static gr.uoi.cse.hotel.service.InputValidation.clean;

@Service
@Transactional
public class StayService {

    private final ReservationRepository reservations;
    private final RoomRepository rooms;
    private final GuestRepository guests;
    private final ReservationSearchService reservationSearch;
    private final PaymentService paymentService;
    private final NotificationService notifications;

    public StayService(ReservationRepository reservations, GuestRepository guests,
                       RoomRepository rooms, ReservationSearchService reservationSearch,
                       PaymentService paymentService, NotificationService notifications) {
        this.reservations = reservations;
        this.guests = guests;
        this.rooms = rooms;
        this.reservationSearch = reservationSearch;
        this.paymentService = paymentService;
        this.notifications = notifications;
    }

    public Reservation checkIn(Long id,
                               CheckInRequest checkInRequest, String actor, boolean sendWelcome) {

        Reservation r = reservationSearch.getReservation(id);
        if (r.getStatus() != ReservationStatus.CONFIRMED)
            throw new IllegalStateException("Only confirmed reservations can check in");
        if (!LocalDate.now().equals(r.getCheckInDate()))
            throw new IllegalStateException("Check-in is allowed only on arrival date");
        if (checkInRequest.actualAdults() < 1 || checkInRequest.actualAdults() + checkInRequest.actualChildren() > r.getRoom().getCapacity())
            throw new IllegalArgumentException("Invalid guest count");
        if (checkInRequest.documentNumber() == null || checkInRequest.documentNumber().trim().length() < 5)
            throw new IllegalArgumentException("Identity document is required");
        if (!checkInRequest.roomInspected() || !r.getRoom().isClean())
            throw new IllegalStateException("Room must be inspected and clean");

        r.setAdults(checkInRequest.actualAdults());
        r.setChildren(checkInRequest.actualChildren());
        r.getGuest().setDocumentNumber(checkInRequest.documentNumber().trim());
        r.setStatus(ReservationStatus.CHECKED_IN);
        r.setActualCheckIn(LocalDateTime.now());
        r.setUpdatedAt(LocalDateTime.now());
        r.getRoom().setClean(false);
        reservations.save(r);
        guests.save(r.getGuest());
        rooms.save(r.getRoom());
        notifications.logEvent("RESERVATION", id, "CHECKED_IN", actor,
                "guests=" + (checkInRequest.actualAdults() + checkInRequest.actualChildren()) + ", notes=" + clean(checkInRequest.notes()), LocalDateTime.now());
        if (sendWelcome)
            notifications.sendEmail(r.getGuest().getEmail(), "Welcome", "Welcome to our hotel. Room " + r.getRoom().getNumber());
        return r;

    }

    public Reservation checkOut(Long id,
                                CheckOutRequest checkOutRequest, String actor, boolean emailInvoice) {

        Reservation r = reservationSearch.getReservation(id);
        if (r.getStatus() != ReservationStatus.CHECKED_IN)
            throw new IllegalStateException("Only checked-in reservations can check out");
        if (checkOutRequest.minibar() == null || checkOutRequest.minibar().signum() < 0 || checkOutRequest.damages() == null || checkOutRequest.damages().signum() < 0 || checkOutRequest.lateFee() == null
                || checkOutRequest.lateFee().signum() < 0)
            throw new IllegalArgumentException("Charges cannot be negative");
        BigDecimal charges = checkOutRequest.minibar().add(checkOutRequest.damages()).add(checkOutRequest.lateFee());
        r.setTotalAmount(r.getTotalAmount().add(charges));
        BigDecimal balance = r.getTotalAmount().subtract(r.getPaidAmount());
        if (balance.signum() > 0)
            paymentService.receivePayment(r, balance, checkOutRequest.paymentMethod(), checkOutRequest.paymentReference(), actor);
        r.setStatus(ReservationStatus.CHECKED_OUT);
        r.setActualCheckOut(LocalDateTime.now());
        r.setUpdatedAt(LocalDateTime.now());
        r.getRoom().setClean(false);
        r.getGuest().setStays(r.getGuest().getStays() + 1);
        r.getGuest().setLoyaltyPoints(r.getGuest().getLoyaltyPoints() + r.getTotalAmount().intValue() / 10);
        reservations.save(r);
        rooms.save(r.getRoom());
        guests.save(r.getGuest());
        notifications.logEvent("RESERVATION", id, "CHECKED_OUT", actor,
                "extra charges=" + charges + ", total=" + r.getTotalAmount(), LocalDateTime.now());
        if (emailInvoice)
            notifications.sendEmail(r.getGuest().getEmail(),
                    "Invoice " + r.getCode(), "Total EUR " + r.getTotalAmount() + ", paid EUR " + r.getPaidAmount());
        return r;

    }
}
