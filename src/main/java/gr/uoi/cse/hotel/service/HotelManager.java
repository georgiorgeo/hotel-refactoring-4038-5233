package gr.uoi.cse.hotel.service;

import gr.uoi.cse.hotel.model.*;
import gr.uoi.cse.hotel.repository.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.*;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CopyOnWriteArrayList;
//cs Large Class
/** Intentionally oversized application service for a refactoring exercise. */
@Service
@Transactional
public class HotelManager {

	private static final BigDecimal HIGH_SEASON_RATE = new BigDecimal("1.40");
	private static final BigDecimal SHOULDER_SEASON_RATE = new BigDecimal("1.20");
	private static final BigDecimal WEEKEND_RATE = new BigDecimal("1.15");
	private static final int BREAKFAST_PRICE_PER_PERSON_PER_NIGHT = 12;
	private static final int PARKING_PRICE_PER_NIGHT = 8;
	private static final BigDecimal AIRPORT_TRANSFER_PRICE = new BigDecimal("45");
	private static final BigDecimal VIP_DISCOUNT_RATE = new BigDecimal("0.10");
	private static final String PROMO_CODE = "SUMMER10";
	private static final BigDecimal PROMO_DISCOUNT_RATE = new BigDecimal("0.10");
	private static final int LONG_STAY_MIN_NIGHTS = 7;
	private static final BigDecimal LONG_STAY_DISCOUNT_RATE = new BigDecimal("0.07");

	private final RoomRepository rooms;
	private final GuestRepository guests;
	private final ReservationRepository reservations;

	private final PaymentRepository payments;
	private final EventRepository events;
	private final List<String> outbox = new CopyOnWriteArrayList<>();

	public HotelManager(RoomRepository r, GuestRepository g, ReservationRepository b, PaymentRepository p,
			EventRepository e) {
		rooms = r;
		guests = g;
		reservations = b;
		payments = p;
		events = e;

	}

	public List<Reservation> searchReservations(String query, String status, LocalDate from, LocalDate to,
			String source, boolean unpaidOnly) {

		List<Reservation> result = new ArrayList<>(reservations.findAllByOrderByCheckInDateDesc());

		if (query != null && !query.isBlank()) {
			String q = query.trim().toLowerCase();
			result = result.stream()
					.filter(x -> x.getCode().toLowerCase().contains(q)
							|| x.getGuest().getFullName().toLowerCase().contains(q)
							|| x.getGuest().getEmail().toLowerCase().contains(q)
							|| x.getRoom().getNumber().toLowerCase().contains(q))
					.toList();

		}

		if (status != null && !status.isBlank() && !status.equals("ALL")) {
			ReservationStatus s = ReservationStatus.valueOf(status);
			result = result.stream().filter(x -> x.getStatus() == s).toList();

		}

		if (from != null)
			result = result.stream().filter(x -> !x.getCheckOutDate().isBefore(from)).toList();

		if (to != null)
			result = result.stream().filter(x -> !x.getCheckInDate().isAfter(to)).toList();

		if (source != null && !source.isBlank() && !source.equals("ALL"))
			result = result.stream().filter(x -> source.equalsIgnoreCase(x.getSource())).toList();

		if (unpaidOnly)
			result = result.stream().filter(
					x -> x.getPaymentStatus() != PaymentStatus.PAID && x.getStatus() != ReservationStatus.CANCELLED)
					.toList();

		return result;

	}

	// cs: 1. long parameter list
	public BigDecimal quoteReservation(Long roomId, LocalDate checkIn, LocalDate checkOut, int adults, int children,
			boolean breakfast, boolean parking, boolean transfer, String promoCode, boolean vip) {

		if (roomId == null)
			throw new IllegalArgumentException("Room is required");

		if (checkIn == null || checkOut == null || !checkOut.isAfter(checkIn))
			throw new IllegalArgumentException("Check-out must be after check-in");

		Room room = getRoom(roomId);

		if (adults < 1 || adults + children > room.getCapacity())
			throw new IllegalArgumentException("Guest count exceeds room capacity");

		return calculatePrice(room, checkIn, checkOut, adults, children, breakfast, parking, transfer, promoCode, vip).totalAmount();

	}

	// cs: 1. long parameter list
	public Reservation createReservation(Long guestId,
										 ReservationRequest reservationRequest, BigDecimal deposit, String paymentMethod, String actor,
										 boolean sendConfirmation) {

		validateReservationInput(guestId, reservationRequest.roomId(), reservationRequest.checkIn(), reservationRequest.checkOut(), reservationRequest.adults(), reservationRequest.children(), reservationRequest.specialRequests(), reservationRequest.source());
		Guest guest = getGuest(guestId);
		Room room = findReservableRoom(reservationRequest.roomId(), reservationRequest.adults(), reservationRequest.children());

		ensureRoomAvailable(reservationRequest.roomId(), reservationRequest.checkIn(), reservationRequest.checkOut(), null);

		PriceBreakdown price = calculatePrice(room, reservationRequest.checkIn(), reservationRequest.checkOut(), reservationRequest.adults(), reservationRequest.children(), reservationRequest.breakfast(), reservationRequest.parking(), reservationRequest.airportTransfer(), reservationRequest.promoCode(), guest.isVip());


		LocalDateTime now = LocalDateTime.now();
		boolean hasDeposit = deposit != null && deposit.compareTo(BigDecimal.ZERO) > 0;
		Reservation r = reservations.save(buildReservation(guest, room, reservationRequest.checkIn(), reservationRequest.checkOut(), reservationRequest.adults(), reservationRequest.children(), reservationRequest.breakfast(),
				reservationRequest.parking(), reservationRequest.airportTransfer(), reservationRequest.specialRequests(), reservationRequest.source(), price, hasDeposit, now));


		if (hasDeposit)
			recordPaymentInternal(r, deposit, paymentMethod, "DEPOSIT-" + r.getCode(), actor);

		logEvent("RESERVATION", r.getId(), "CREATED", actor, "room=" + room.getNumber() + ", total=" + price.totalAmount(), now);

		if (sendConfirmation)
			sendEmail(guest.getEmail(), "Reservation " + r.getCode(), "Stay " + reservationRequest.checkIn() + " to " + reservationRequest.checkOut() + ", total EUR " + price.totalAmount());

		return r;

	}

	private void validateReservationInput(Long guestId, Long roomId, LocalDate checkIn, LocalDate checkOut, int adults, int children, String specialRequests, String source) {

		List<String> errors = new ArrayList<>();
		if (guestId == null)
			errors.add("Guest is required");
		errors.addAll(stayInputErrors(roomId, checkIn, checkOut, adults, children, specialRequests, source));
		throwIfInvalid(errors);
	}

	private List<String> stayInputErrors(Long roomId, LocalDate checkIn, LocalDate checkOut,
										  int adults, int children, String specialRequests, String source)
	{
		List<String> errors = new ArrayList<>();

		if (roomId == null)
			errors.add("Room is required");

		if (checkIn == null)
			errors.add("Check-in date is required");
		if (checkOut == null)
			errors.add("Check-out date is required");

		if (checkIn != null && checkOut != null && !checkOut.isAfter(checkIn))
			errors.add("Check-out must be after check-in");

		if (checkIn != null && checkIn.isBefore(LocalDate.now()))
			errors.add("Check-in cannot be in the past");

		if (adults < 1)
			errors.add("At least one adult is required");
		if (children < 0)
			errors.add("Children cannot be negative");

		if (specialRequests != null && specialRequests.length() > 1000)
			errors.add("Special requests must not exceed 1000 characters");

		if (source == null || !List.of("DIRECT", "PHONE", "BOOKING_SITE", "AGENCY").contains(source))
			errors.add("A valid source is required");

		return errors;
	}

	private void throwIfInvalid(List<String> errors) {
		if (!errors.isEmpty())
			throw new IllegalArgumentException(String.join("; ", errors));
	}

	private Room findReservableRoom(Long roomId, int adults, int children) {

		Room room = getRoom(roomId);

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

    private PriceBreakdown calculatePrice(Room room, LocalDate checkIn, LocalDate checkOut, int adults, int children,
                                          boolean breakfast, boolean parking, boolean airportTransfer, String promoCode, boolean vip) {

        long nights = daysBetween(checkIn, checkOut);
        BigDecimal roomAmount = BigDecimal.ZERO;

        for (int i = 0; i < nights; i++) {
            LocalDate day = checkIn.plusDays(i);
            BigDecimal rate = room.getBasePrice();
            Month month = day.getMonth();
            if (month == Month.JULY || month == Month.AUGUST)
                rate = rate.multiply(HIGH_SEASON_RATE);
            else if (month == Month.JUNE || month == Month.SEPTEMBER)
                rate = rate.multiply(SHOULDER_SEASON_RATE);
            if (day.getDayOfWeek() == DayOfWeek.FRIDAY || day.getDayOfWeek() == DayOfWeek.SATURDAY)
                rate = rate.multiply(WEEKEND_RATE);
            roomAmount = roomAmount.add(rate);
        }

        BigDecimal extras = BigDecimal.ZERO;
        if (breakfast)
            extras = extras.add(new BigDecimal(BREAKFAST_PRICE_PER_PERSON_PER_NIGHT * (adults + children) * nights));
        if (parking)
            extras = extras.add(new BigDecimal(PARKING_PRICE_PER_NIGHT * nights));
        if (airportTransfer)
            extras = extras.add(AIRPORT_TRANSFER_PRICE);

        BigDecimal subtotal = roomAmount.add(extras);
        BigDecimal discount = BigDecimal.ZERO;
        if (vip)
            discount = discount.add(subtotal.multiply(VIP_DISCOUNT_RATE));
        if ("SUMMER10".equalsIgnoreCase(promoCode))
            discount = discount.add(roomAmount.multiply(PROMO_DISCOUNT_RATE));
        if (nights >= 7)
            discount = discount.add(roomAmount.multiply(LONG_STAY_DISCOUNT_RATE));
        BigDecimal total = subtotal.subtract(discount).setScale(2, RoundingMode.HALF_UP);

        return new PriceBreakdown(roomAmount, extras, discount, total);
    }

	private Reservation buildReservation(Guest guest, Room room, LocalDate checkIn, LocalDate checkOut, int adults,
										 int children, boolean breakfast, boolean parking, boolean airportTransfer, String specialRequests,
										 String source, PriceBreakdown price, boolean hasDeposit, LocalDateTime now) {

		Reservation r = new Reservation();
		r.setCode("RSV-" + now.format(DateTimeFormatter.ofPattern("yyMMddHHmmss")) + "-" + (reservations.count() + 1));
		r.setGuest(guest);
		r.setRoom(room);
		r.setCheckInDate(checkIn);
		r.setCheckOutDate(checkOut);
		r.setAdults(adults);
		r.setChildren(children);
		r.setBreakfast(breakfast);
		r.setParking(parking);
		r.setAirportTransfer(airportTransfer);
		r.setSpecialRequests(clean(specialRequests));
		r.setSource(source);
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

	private String describeChanges(Reservation r, Room room, LocalDate checkIn, LocalDate checkOut, PriceBreakdown price) {
		return "room=" + r.getRoom().getNumber() + "->" + room.getNumber() + ", dates=" + r.getCheckInDate()
				+ "/" + r.getCheckOutDate() + "->" + checkIn + "/" + checkOut + ", total=" + r.getTotalAmount() + "->"
				+ price.totalAmount();
	}

	private void applyChanges(Reservation r, Room room, LocalDate checkIn, LocalDate checkOut,
							  int adults, int children, boolean breakfast, boolean parking, boolean airportTransfer, String specialRequests, String source, PriceBreakdown price) {
		r.setRoom(room);
		r.setCheckInDate(checkIn);
		r.setCheckOutDate(checkOut);
		r.setAdults(adults);
		r.setChildren(children);
		r.setBreakfast(breakfast);
		r.setParking(parking);
		r.setAirportTransfer(airportTransfer);
		r.setSpecialRequests(clean(specialRequests));
		r.setSource(source);
		r.setRoomAmount(price.roomAmount().setScale(2, RoundingMode.HALF_UP));
		r.setExtrasAmount(price.extrasAmount());
		r.setDiscountAmount(price.discountAmount().setScale(2, RoundingMode.HALF_UP));
		r.setTotalAmount(price.totalAmount());
		r.setUpdatedAt(LocalDateTime.now());
	}

	private void logEvent(String entityType, Long entityId, String action, String actor, String details, LocalDateTime occurredAt) {
		events.save(new HotelEvent(entityType, entityId, action, actor, details, occurredAt));
	}

	private void sendEmail(String to, String subject, String body) {
		outbox.add("TO=" + to + "|SUBJECT=" + subject + "|BODY=" + body);
	}

	// cs: 1. Long Parameter List 2. Long Method 3. Duplicate code (above method)
	public Reservation updateReservation(Long id,
										 ReservationRequest reservationRequest, String actor, boolean notifyGuest) {

		Reservation r = getReservation(id);

		throwIfInvalid(stayInputErrors(reservationRequest.roomId(), reservationRequest.checkIn(), reservationRequest.checkOut(), reservationRequest.adults(), reservationRequest.children(), reservationRequest.specialRequests(), reservationRequest.source()));

		if (r.getStatus() == ReservationStatus.CHECKED_OUT || r.getStatus() == ReservationStatus.CANCELLED)
			throw new IllegalStateException("Completed or cancelled reservation cannot be edited");

		Room room = findReservableRoom(reservationRequest.roomId(), reservationRequest.adults(), reservationRequest.children());
		ensureRoomAvailable(reservationRequest.roomId(), reservationRequest.checkIn(), reservationRequest.checkOut(), id);

		PriceBreakdown price = calculatePrice(room, reservationRequest.checkIn(), reservationRequest.checkOut(), reservationRequest.adults(), reservationRequest.children(), reservationRequest.breakfast(), reservationRequest.parking(), reservationRequest.airportTransfer(), reservationRequest.promoCode(), r.getGuest().isVip());

		String changes = describeChanges(r, room, reservationRequest.checkIn(), reservationRequest.checkOut(), price);
		applyChanges(r, room, reservationRequest.checkIn(), reservationRequest.checkOut(), reservationRequest.adults(), reservationRequest.children(), reservationRequest.breakfast(), reservationRequest.parking(), reservationRequest.airportTransfer(), reservationRequest.specialRequests(), reservationRequest.source(), price);

		reservations.save(r);
		logEvent("RESERVATION", id, "UPDATED", actor, changes, LocalDateTime.now());
		if (notifyGuest)
			sendEmail(r.getGuest().getEmail(), "Reservation updated", changes);
		return r;

	}

	public Reservation cancelReservation(Long id, String reason, boolean waiveFee, boolean refund, String actor,
			boolean notifyGuest) {

		Reservation r = getReservation(id);
		if (r.getStatus() == ReservationStatus.CHECKED_IN || r.getStatus() == ReservationStatus.CHECKED_OUT)
			throw new IllegalStateException("Checked-in or completed stay cannot be cancelled");
		if (r.getStatus() == ReservationStatus.CANCELLED)
			throw new IllegalStateException("Reservation is already cancelled");
		if (reason == null || reason.trim().length() < 5)
			throw new IllegalArgumentException("Cancellation reason must have at least 5 characters");

		BigDecimal fee = waiveFee ? BigDecimal.ZERO : calculateCancellationFee(r);

		BigDecimal refundAmount = r.getPaidAmount().subtract(fee).max(BigDecimal.ZERO);

		if (refund && refundAmount.compareTo(BigDecimal.ZERO) > 0)
			issueRefund(r, refundAmount);

		r.setStatus(ReservationStatus.CANCELLED);
		r.setUpdatedAt(LocalDateTime.now());
		reservations.save(r);
		logEvent("RESERVATION", id, "CANCELLED", actor, "reason=" + reason.trim()
			+ ", fee=" + fee + ", refund=" + refundAmount, LocalDateTime.now());
		if (notifyGuest)
			sendEmail(r.getGuest().getEmail(), "Reservation cancelled", "Cancellation fee EUR " + fee + ", refund EUR " + refundAmount);
		return r;

	}

	private BigDecimal calculateCancellationFee(Reservation r) {
		long daysUntilCheckIn = daysBetween(LocalDate.now(), r.getCheckInDate());
		if (daysUntilCheckIn < 1)
			return r.getTotalAmount();
		if (daysUntilCheckIn < 3)
			return r.getTotalAmount().multiply(new BigDecimal("0.50"));
		if (daysUntilCheckIn < 7)
			return oneNightPrice(r);
		return BigDecimal.ZERO;
	}

	private BigDecimal oneNightPrice(Reservation r) {
		long nights = Math.max(1, daysBetween(r.getCheckInDate(), r.getCheckOutDate()));
		return r.getRoomAmount().divide(new BigDecimal(nights), 2, RoundingMode.HALF_UP);
	}

	private void issueRefund(Reservation r, BigDecimal amount) {
		payments.save(new Payment(r, amount.negate(), "REFUND", "CANCEL-" + r.getCode(), LocalDateTime.now(), true));
		r.setPaidAmount(r.getPaidAmount().subtract(amount));
		r.setPaymentStatus(PaymentStatus.REFUNDED);
	}

	public Reservation checkIn(Long id, int actualAdults, int actualChildren, String documentNumber,
			boolean roomInspected, String notes, String actor, boolean sendWelcome) {

		Reservation r = getReservation(id);
		if (r.getStatus() != ReservationStatus.CONFIRMED)
			throw new IllegalStateException("Only confirmed reservations can check in");
		if (!LocalDate.now().equals(r.getCheckInDate()))
			throw new IllegalStateException("Check-in is allowed only on arrival date");
		if (actualAdults < 1 || actualAdults + actualChildren > r.getRoom().getCapacity())
			throw new IllegalArgumentException("Invalid guest count");
		if (documentNumber == null || documentNumber.trim().length() < 5)
			throw new IllegalArgumentException("Identity document is required");
		if (!roomInspected || !r.getRoom().isClean())
			throw new IllegalStateException("Room must be inspected and clean");

		r.setAdults(actualAdults);
		r.setChildren(actualChildren);
		r.getGuest().setDocumentNumber(documentNumber.trim());
		r.setStatus(ReservationStatus.CHECKED_IN);
		r.setActualCheckIn(LocalDateTime.now());
		r.setUpdatedAt(LocalDateTime.now());
		r.getRoom().setClean(false);
		reservations.save(r);
		guests.save(r.getGuest());
		rooms.save(r.getRoom());
		logEvent("RESERVATION", id, "CHECKED_IN", actor,
				"guests=" + (actualAdults + actualChildren) + ", notes=" + clean(notes), LocalDateTime.now());
		if (sendWelcome)
			sendEmail(r.getGuest().getEmail(), "Welcome", "Welcome to our hotel. Room " + r.getRoom().getNumber());
		return r;

	}

	public Reservation checkOut(Long id, BigDecimal minibar, BigDecimal damages, BigDecimal lateFee,
			String paymentMethod, String paymentReference, String actor, boolean emailInvoice) {

		Reservation r = getReservation(id);
		if (r.getStatus() != ReservationStatus.CHECKED_IN)
			throw new IllegalStateException("Only checked-in reservations can check out");
		if (minibar == null || minibar.signum() < 0 || damages == null || damages.signum() < 0 || lateFee == null
				|| lateFee.signum() < 0)
			throw new IllegalArgumentException("Charges cannot be negative");
		BigDecimal charges = minibar.add(damages).add(lateFee);
		r.setTotalAmount(r.getTotalAmount().add(charges));
		BigDecimal balance = r.getTotalAmount().subtract(r.getPaidAmount());
		if (balance.signum() > 0)
			recordPaymentInternal(r, balance, paymentMethod, paymentReference, actor);
		r.setStatus(ReservationStatus.CHECKED_OUT);
		r.setActualCheckOut(LocalDateTime.now());
		r.setUpdatedAt(LocalDateTime.now());
		r.getRoom().setClean(false);
		r.getGuest().setStays(r.getGuest().getStays() + 1);
		r.getGuest().setLoyaltyPoints(r.getGuest().getLoyaltyPoints() + r.getTotalAmount().intValue() / 10);
		reservations.save(r);
		rooms.save(r.getRoom());
		guests.save(r.getGuest());
		logEvent("RESERVATION", id, "CHECKED_OUT", actor,
				"extra charges=" + charges + ", total=" + r.getTotalAmount(), LocalDateTime.now());
		if (emailInvoice)
			sendEmail(r.getGuest().getEmail(),
					"Invoice " + r.getCode(), "Total EUR " + r.getTotalAmount() + ", paid EUR " + r.getPaidAmount());
		return r;

	}

	public Payment recordPayment(Long id, BigDecimal amount, String method, String reference, String actor,
			boolean sendReceipt) {
		Reservation r = getReservation(id);
		Payment p = recordPaymentInternal(r, amount, method, reference, actor);
		if (sendReceipt)
			sendEmail(r.getGuest().getEmail(), "Payment receipt", "Received EUR " + amount + " for " + r.getCode());
		return p;
	}

	private Payment recordPaymentInternal(Reservation r, BigDecimal amount, String method, String reference,
			String actor) {
		if (amount == null || amount.signum() <= 0)
			throw new IllegalArgumentException("Payment amount must be positive");
		if (method == null || !List.of("CASH", "CARD", "BANK_TRANSFER").contains(method))
			throw new IllegalArgumentException("Invalid payment method");
		if (reference == null || reference.isBlank())
			throw new IllegalArgumentException("Payment reference is required");
		Payment p = payments.save(new Payment(r, amount, method, reference.trim(), LocalDateTime.now(), false));
		r.setPaidAmount(r.getPaidAmount().add(amount));
		r.setPaymentStatus(r.getPaidAmount().compareTo(r.getTotalAmount()) >= 0 ? PaymentStatus.PAID
				: PaymentStatus.PARTIALLY_PAID);
		if (r.getStatus() == ReservationStatus.PENDING)
			r.setStatus(ReservationStatus.CONFIRMED);
		reservations.save(r);
		logEvent("PAYMENT", p.getId(), "RECEIVED", actor,
				"reservation=" + r.getCode() + ", amount=" + amount, LocalDateTime.now());
		return p;

	}

	public Guest createGuest(String firstName, String lastName, String email, String phone, String country,
			String documentNumber, boolean vip, String actor, boolean sendWelcome) {

		throwIfInvalid(guestInputErrors(firstName, lastName, email, phone, country, null));

		Guest g = new Guest(firstName.trim(), lastName.trim(), email.trim().toLowerCase(), clean(phone), country.trim(),
				clean(documentNumber));
		g.setVip(vip);
		g = guests.save(g);
		logEvent("GUEST", g.getId(), "CREATED", actor, "email=" + g.getEmail() + ", vip=" +
					vip, LocalDateTime.now());
		if (sendWelcome)
			sendEmail(g.getEmail(), "Welcome", "Welcome " + g.getFirstName());
		return g;

	}

	public Guest updateGuest(Long id, String firstName, String lastName, String email, String phone, String country,
			String documentNumber, boolean vip, String actor, boolean sendNotice) {
		Guest g = getGuest(id);

		throwIfInvalid(guestInputErrors(firstName, lastName, email, phone, country, id));

		String changes = g.getEmail() + "->" + email;
		g.setFirstName(firstName.trim());
		g.setLastName(lastName.trim());
		g.setEmail(email.trim().toLowerCase());
		g.setPhone(clean(phone));
		g.setCountry(country.trim());
		g.setDocumentNumber(clean(documentNumber));
		g.setVip(vip);
		guests.save(g);
		logEvent("GUEST", id, "UPDATED", actor, changes, LocalDateTime.now());
		if (sendNotice)
			sendEmail(g.getEmail(), "Profile updated", "Your guest profile was updated");
		return g;

	}

	private List<String> guestInputErrors(String firstName, String lastName,
										  String email, String phone, String country, Long excludeId) {
		List<String> errors = new ArrayList<>();
		if (firstName == null || firstName.trim().length() < 2)
			errors.add("First name must contain at least 2 characters");
		if (lastName == null || lastName.trim().length() < 2)
			errors.add("Last name must contain at least 2 characters");
		if (email == null || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))
			errors.add("Valid email is required");
		if (email != null && guests.findByEmailIgnoreCase(email.trim())
				.filter(x -> excludeId == null || !excludeId.equals(x.getId())).isPresent())
			errors.add("Email already registered");
		if (phone != null && !phone.isBlank() && !phone.matches("[+0-9 ()-]{7,25}"))
			errors.add("Invalid phone");
		if (country == null || country.isBlank())
			errors.add("Country is required");

		return errors;
	}

	public String managementReport(LocalDate from, LocalDate to, boolean includeCancelled, boolean details,
			String format) {
		if (from == null || to == null || to.isBefore(from))
			throw new IllegalArgumentException("Invalid report dates");
		List<Reservation> list = reservations.findAllByOrderByCheckInDateDesc().stream()
				.filter(r -> !r.getCheckInDate().isBefore(from) && !r.getCheckInDate().isAfter(to))
				.filter(r -> includeCancelled || r.getStatus() != ReservationStatus.CANCELLED).toList();
		BigDecimal revenue = list.stream().filter(r -> r.getStatus() != ReservationStatus.CANCELLED)
				.map(Reservation::getTotalAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
		long nights = list.stream().mapToLong(
				r -> daysBetween(r.getCheckInDate(), r.getCheckOutDate())).sum();
		StringBuilder b = new StringBuilder();
		if ("CSV".equalsIgnoreCase(format)) {
			b.append("code,guest,room,arrival,status,total\n");
			for (Reservation r : list)
				b.append(r.getCode()).append(',').append(r.getGuest().getFullName()).append(',')
						.append(r.getRoom().getNumber()).append(',').append(r.getCheckInDate()).append(',')
						.append(r.getStatus()).append(',').append(r.getTotalAmount()).append('\n');

		} else {
			b.append("HOTEL MANAGEMENT REPORT\nPeriod: ").append(from).append(" - ").append(to)
					.append("\nReservations: ").append(list.size()).append("\nRoom nights: ").append(nights)
					.append("\nRevenue: EUR ").append(revenue).append('\n');
			if (details)
				for (Reservation r : list)
					b.append(r.getCode()).append(" | ").append(r.getGuest().getFullName()).append(" | room ")
							.append(r.getRoom().getNumber()).append(" | ").append(r.getStatus()).append(" | EUR ")
							.append(r.getTotalAmount()).append('\n');

		}
		logEvent("REPORT", null, "GENERATED", "manager",
				"period=" + from + "/" + to + ", rows=" + list.size(), LocalDateTime.now());
		return b.toString();

	}

	public void markRoomClean(Long id, boolean inspected, String employee) {

		Room r = getRoom(id);

		if (!inspected)
			throw new IllegalArgumentException("Room inspection is required");
		r.setClean(true);
		rooms.save(r);
		logEvent("ROOM", id, "CLEANED", employee, "room=" + r.getNumber(), LocalDateTime.now());
	}

	public Reservation getReservation(Long id) {
		return reservations.findById(id).orElseThrow(() -> new IllegalArgumentException("Reservation not found"));

	}

	public Guest getGuest(Long id) {
		return guests.findById(id).orElseThrow(() -> new IllegalArgumentException("Guest not found"));

	}

	private Room getRoom(Long id) {
		return rooms.findById(id).orElseThrow(() -> new IllegalArgumentException("Room not found"));
	}

	private long daysBetween(LocalDate from, LocalDate to) {
		return Duration.between(from.atStartOfDay(), to.atStartOfDay()).toDays();
	}

	public List<Room> allRooms() {
		return rooms.findAll();

	}

	public List<Room> activeRooms() {
		return rooms.findByActiveTrueOrderByNumber();

	}

	public List<Guest> allGuests() {
		return guests.findAllByOrderByLastNameAscFirstNameAsc();

	}

	public List<Reservation> allReservations() {
		return reservations.findAllByOrderByCheckInDateDesc();

	}

	public List<Payment> payments(Long id) {
		return payments.findByReservationIdOrderByPaidAt(id);

	}

	public List<HotelEvent> events() {
		return events.findTop100ByOrderByOccurredAtDesc();

	}

	public List<String> outbox() {
		return List.copyOf(outbox);

	}

	public void clearOutbox() {
		outbox.clear();

	}

	private String clean(String s) {
		return s == null || s.isBlank() ? null : s.trim();

	}

}
