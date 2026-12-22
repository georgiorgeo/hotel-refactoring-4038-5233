package gr.uoi.cse.hotel.service;

import gr.uoi.cse.hotel.model.Guest;
import gr.uoi.cse.hotel.model.PaymentStatus;
import gr.uoi.cse.hotel.model.Reservation;
import gr.uoi.cse.hotel.model.ReservationStatus;
import gr.uoi.cse.hotel.model.Room;
import gr.uoi.cse.hotel.repository.ReservationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import static gr.uoi.cse.hotel.service.InputValidation.clean;
import static gr.uoi.cse.hotel.service.InputValidation.throwIfInvalid;

@Service
@Transactional
public class ReservationService {

    private final PricingService pricing;
    private final ReservationSearchService reservationSearch;
    private final RoomService roomService;
    private final GuestService guestService;
    private final ReservationRepository reservations;
    private final PaymentService paymentService;
    private final NotificationService notifications;

    public ReservationService(ReservationRepository reservations, ReservationSearchService reservationSearch,
                              RoomService roomService, GuestService guestService, PricingService pricing,
                              PaymentService paymentService, NotificationService notifications) {
        this.reservations = reservations;
        this.reservationSearch = reservationSearch;
        this.roomService = roomService;
        this.guestService = guestService;
        this.pricing = pricing;
        this.paymentService = paymentService;
        this.notifications = notifications;
    }

    public BigDecimal quoteReservation(QuoteRequest request) {

        if (request.roomId() == null)
            throw new IllegalArgumentException("Room is required");

        if (request.checkIn() == null || request.checkOut() == null || !request.checkOut().isAfter(request.checkIn()))
            throw new IllegalArgumentException("Check-out must be after check-in");

        Room room = roomService.getRoom(request.roomId());

        if (request.adults() < 1 || request.adults() + request.children() > room.getCapacity())
            throw new IllegalArgumentException("Guest count exceeds room capacity");

        return pricing.calculatePrice(room, request).totalAmount();

    }

    public Reservation createReservation(Long guestId, ReservationRequest request, BigDecimal deposit, String paymentMethod,
                                         String actor, boolean sendConfirmation) {

        validateReservationInput(guestId, request);
        Guest guest = guestService.getGuest(guestId);
        Room room = findReservableRoom(request.roomId(), request.adults(), request.children());

        ensureRoomAvailable(request.roomId(), request.checkIn(), request.checkOut(), null);

        PriceBreakdown price = pricing.calculatePrice(room,request.toQuote(guest.isVip()));


        LocalDateTime now = LocalDateTime.now();
        boolean hasDeposit = deposit != null && deposit.compareTo(BigDecimal.ZERO) > 0;
        Reservation r = reservations.save(buildReservation(guest, room, request, price, hasDeposit, now));


        if (hasDeposit)
            paymentService.receivePayment(r, deposit, paymentMethod, "DEPOSIT-" + r.getCode(), actor);

        notifications.logEvent("RESERVATION", r.getId(), "CREATED", actor, "room=" + room.getNumber() + ", total=" + price.totalAmount(), now);

        if (sendConfirmation)
            notifications.sendEmail(guest.getEmail(), "Reservation " + r.getCode(), "Stay " + request.checkIn() + " to " + request.checkOut() + ", total EUR " + price.totalAmount());

        return r;

    }

    public Reservation updateReservation(Long id,
                                         ReservationRequest request, String actor, boolean notifyGuest) {

        Reservation r = reservationSearch.getReservation(id);

        throwIfInvalid(stayInputErrors(request));

        if (r.getStatus() == ReservationStatus.CHECKED_OUT || r.getStatus() == ReservationStatus.CANCELLED)
            throw new IllegalStateException("Completed or cancelled reservation cannot be edited");

        Room room = findReservableRoom(request.roomId(), request.adults(), request.children());
        ensureRoomAvailable(request.roomId(), request.checkIn(), request.checkOut(), id);

        PriceBreakdown price = pricing.calculatePrice(room, request.toQuote(r.getGuest().isVip()));

        String changes = describeChanges(r, room, request.checkIn(), request.checkOut(), price);
        applyChanges(r, room, request, price);

        reservations.save(r);
        notifications.logEvent("RESERVATION", id, "UPDATED", actor, changes, LocalDateTime.now());
        if (notifyGuest)
            notifications.sendEmail(r.getGuest().getEmail(), "Reservation updated", changes);
        return r;

    }

    public Reservation cancelReservation(Long id, String reason, boolean waiveFee, boolean refund, String actor,
                                         boolean notifyGuest) {

        Reservation r = reservationSearch.getReservation(id);
        if (r.getStatus() == ReservationStatus.CHECKED_IN || r.getStatus() == ReservationStatus.CHECKED_OUT)
            throw new IllegalStateException("Checked-in or completed stay cannot be cancelled");
        if (r.getStatus() == ReservationStatus.CANCELLED)
            throw new IllegalStateException("Reservation is already cancelled");
        if (reason == null || reason.trim().length() < 5)
            throw new IllegalArgumentException("Cancellation reason must have at least 5 characters");

        BigDecimal fee = waiveFee ? BigDecimal.ZERO : pricing.calculateCancellationFee(r);

        BigDecimal refundAmount = r.getPaidAmount().subtract(fee).max(BigDecimal.ZERO);

        if (refund && refundAmount.compareTo(BigDecimal.ZERO) > 0)
            paymentService.issueRefund(r, refundAmount);

        r.setStatus(ReservationStatus.CANCELLED);
        r.setUpdatedAt(LocalDateTime.now());
        reservations.save(r);
        notifications.logEvent("RESERVATION", id, "CANCELLED", actor, "reason=" + reason.trim()
                + ", fee=" + fee + ", refund=" + refundAmount, LocalDateTime.now());
        if (notifyGuest)
            notifications.sendEmail(r.getGuest().getEmail(), "Reservation cancelled", "Cancellation fee EUR " + fee + ", refund EUR " + refundAmount);
        return r;

    }

    private void validateReservationInput(Long guestId, ReservationRequest request) {

        List<String> errors = new ArrayList<>();
        if (guestId == null)
            errors.add("Guest is required");
        errors.addAll(stayInputErrors(request));
        throwIfInvalid(errors);
    }

    private List<String> stayInputErrors(ReservationRequest request)
    {
        List<String> errors = new ArrayList<>();
        LocalDate checkIn = request.checkIn();
        LocalDate checkOut = request.checkOut();

        if (request.roomId() == null)
            errors.add("Room is required");

        if (checkIn == null)
            errors.add("Check-in date is required");
        if (checkOut == null)
            errors.add("Check-out date is required");

        if (checkIn != null && checkOut != null && !checkOut.isAfter(checkIn))
            errors.add("Check-out must be after check-in");

        if (checkIn != null && checkIn.isBefore(LocalDate.now()))
            errors.add("Check-in cannot be in the past");

        if (request.adults() < 1)
            errors.add("At least one adult is required");
        if (request.children() < 0)
            errors.add("Children cannot be negative");

        if (request.specialRequests() != null && request.specialRequests().length() > 1000)
            errors.add("Special requests must not exceed 1000 characters");

        if (request.source() == null || !List.of("DIRECT", "PHONE", "BOOKING_SITE", "AGENCY").contains(request.source()))
            errors.add("A valid source is required");

        return errors;
    }

    private Room findReservableRoom(Long roomId, int adults, int children) {

        Room room = roomService.getRoom(roomId);

        if (!room.isActive())
            throw new IllegalStateException("Inactive room cannot be reserved");
        if (adults + children > room.getCapacity())
            throw new IllegalArgumentException("Guest count exceeds room capacity");

        return room;
    }

    private void ensureRoomAvailable(Long roomId, LocalDate checkIn, LocalDate checkOut, Long excludeId) {
        if(reservations.overlapping(roomId, checkIn, checkOut).stream().anyMatch(x -> excludeId == null || !excludeId.equals(x.getId())))
            throw new IllegalStateException("Room is not available for these dates");
    }

    private Reservation buildReservation(Guest guest, Room room, ReservationRequest request, PriceBreakdown price,
                                         boolean hasDeposit, LocalDateTime now) {

        Reservation r = new Reservation();
        r.setCode("RSV-" + now.format(DateTimeFormatter.ofPattern("yyMMddHHmmss")) + "-" + (reservations.count() + 1));
        r.setGuest(guest);
        r.setRoom(room);
        r.setCheckInDate(request.checkIn());
        r.setCheckOutDate(request.checkOut());
        r.setAdults(request.adults());
        r.setChildren(request.children());
        r.setBreakfast(request.breakfast());
        r.setParking(request.parking());
        r.setAirportTransfer(request.airportTransfer());
        r.setSpecialRequests(clean(request.specialRequests()));
        r.setSource(request.source());
        r.setRoomAmount(price.roomAmount().setScale(2, RoundingMode.HALF_UP));
        r.setExtrasAmount(price.extrasAmount());
        r.setDiscountAmount(price.discountAmount().setScale(2, RoundingMode.HALF_UP));
        r.setTotalAmount(price.totalAmount());
        r.setPaidAmount(BigDecimal.ZERO);
        r.setPaymentStatus(PaymentStatus.UNPAID);
        r.setStatus(hasDeposit ? ReservationStatus.CONFIRMED : ReservationStatus.PENDING);
        r.setCreatedAt(now);
        r.setUpdatedAt(now);
        return r;
    }

    private void applyChanges(Reservation r, Room room, ReservationRequest request, PriceBreakdown price) {
        r.setRoom(room);
        r.setCheckInDate(request.checkIn());
        r.setCheckOutDate(request.checkOut());
        r.setAdults(request.adults());
        r.setChildren(request.children());
        r.setBreakfast(request.breakfast());
        r.setParking(request.parking());
        r.setAirportTransfer(request.airportTransfer());
        r.setSpecialRequests(clean(request.specialRequests()));
        r.setSource(request.source());
        r.setRoomAmount(price.roomAmount().setScale(2, RoundingMode.HALF_UP));
        r.setExtrasAmount(price.extrasAmount());
        r.setDiscountAmount(price.discountAmount().setScale(2, RoundingMode.HALF_UP));
        r.setTotalAmount(price.totalAmount());
        r.setUpdatedAt(LocalDateTime.now());
    }

    private String describeChanges(Reservation r, Room room, LocalDate checkIn, LocalDate checkOut, PriceBreakdown price) {
        return "room=" + r.getRoom().getNumber() + "->" + room.getNumber() + ", dates=" + r.getCheckInDate()
                + "/" + r.getCheckOutDate() + "->" + checkIn + "/" + checkOut + ", total=" + r.getTotalAmount() + "->"
                + price.totalAmount();
    }
}
