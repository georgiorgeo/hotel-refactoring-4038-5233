package gr.uoi.cse.hotel.service;

import gr.uoi.cse.hotel.model.*;
import gr.uoi.cse.hotel.repository.*;
import org.junit.jupiter.api.*;
import org.mockito.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;


class HotelManagerTest {

	RoomRepository rooms = mock(RoomRepository.class);
	GuestRepository guests = mock(GuestRepository.class);
	ReservationRepository reservations = mock(ReservationRepository.class);
	PaymentRepository payments = mock(PaymentRepository.class);
	EventRepository events = mock(EventRepository.class);
	NotificationService notifications = new NotificationService(events);
	HotelManager manager;

	Room room;
	Guest guest;

	@BeforeEach
	void setup() {
		ReservationSearchService reservationSearch = new ReservationSearchService(reservations);
		PaymentService paymentService = new PaymentService(payments, reservations, reservationSearch, notifications);
		RoomService roomService = new RoomService(rooms, notifications);
		GuestService guestService = new GuestService(guests, notifications);
		manager = new HotelManager(rooms, guests, reservations, notifications, new PricingService(),
				reservationSearch, new RoomService(rooms, notifications),
				new PaymentService(payments, reservations, reservationSearch, notifications), new GuestService(guests, notifications),
				new StayService(reservations, guests, rooms, reservationSearch, paymentService, notifications),
				new ReportService(reservations, notifications), new ReservationService(reservations, reservationSearch, roomService, guestService, new PricingService(), paymentService, notifications));
		room = new Room("102", RoomType.DOUBLE, 2, new BigDecimal("100"));
		guest = new Guest("Maria", "Doe", "maria@example.com", "6900000000", "Greece", "AA123");
		when(rooms.findById(1L)).thenReturn(Optional.of(room));
		when(guests.findById(1L)).thenReturn(Optional.of(guest));
		when(reservations.overlapping(anyLong(), any(), any())).thenReturn(List.of());
		when(reservations.save(any())).thenAnswer(x -> x.getArgument(0));
		when(guests.save(any())).thenAnswer(x -> x.getArgument(0));
		when(payments.save(any())).thenAnswer(x -> x.getArgument(0));

	}

	@Test
	void rejectsDepartureBeforeArrival() {
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> manager.quoteReservation(
				new QuoteRequest(1L, LocalDate.of(2027, 1, 4), LocalDate.of(2027, 1, 3), 1, 0, false, false, false, null, false)));
		assertTrue(e.getMessage().contains("Check-out"));

	}

	@Test
	void rejectsCapacityOverflow() {
		assertThrows(IllegalArgumentException.class, () -> manager.quoteReservation(
				new QuoteRequest(1L, LocalDate.of(2027, 1, 4), LocalDate.of(2027, 1, 6), 2, 1, false, false, false, null, false)));

	}

	@Test
	void calculatesTwoOrdinaryWeekNights() {
		BigDecimal result = manager.quoteReservation(
				new QuoteRequest(1L, LocalDate.of(2027, 2, 1), LocalDate.of(2027, 2, 3), 1, 0, false, false, false, null, false));
		assertEquals(new BigDecimal("200.00"), result);

	}

	@Test
	void addsBreakfastPerPersonPerNight() {
		BigDecimal result = manager.quoteReservation(
				new QuoteRequest(1L, LocalDate.of(2027, 2, 1), LocalDate.of(2027, 2, 3), 2, 0, true, false, false, null, false));
		assertEquals(new BigDecimal("248.00"), result);

	}

	@Test
	void appliesVipDiscountToRoomAndExtras() {
		BigDecimal result = manager.quoteReservation(
				new QuoteRequest(1L, LocalDate.of(2027, 2, 1), LocalDate.of(2027, 2, 3), 1, 0, true, false, false, null, true));
		assertEquals(new BigDecimal("201.60"), result);

	}

	@Test
	void includesFridayWeekendSurcharge() {
		BigDecimal result = manager.quoteReservation(
				new QuoteRequest(1L, LocalDate.of(2027, 2, 5), LocalDate.of(2027, 2, 6), 1, 0, false, false, false, null, false));
		assertEquals(new BigDecimal("115.00"), result);

	}

	@Test
	void detectsOverlappingReservation() {
		when(reservations.overlapping(anyLong(), any(), any())).thenReturn(List.of(new Reservation()));
		assertThrows(IllegalStateException.class,
				() -> manager.createReservation(1L,
						new ReservationRequest(1L, LocalDate.now().plusDays(5), LocalDate.now().plusDays(7), 1, 0, false, false, false, null, "DIRECT", null), BigDecimal.ZERO, "CARD", "test", false));

	}

	@Test
	void createsPendingReservationWithoutDeposit() {
		Reservation result = manager.createReservation(1L,
				new ReservationRequest(1L, LocalDate.now().plusDays(30), LocalDate.now().plusDays(32), 1, 0, false, false, false, "quiet", "DIRECT", null), BigDecimal.ZERO,
				"CARD", "test", true);
		assertEquals(ReservationStatus.PENDING, result.getStatus());
		assertEquals(PaymentStatus.UNPAID, result.getPaymentStatus());
		assertEquals(BigDecimal.ZERO, result.getPaidAmount());
		assertEquals(1, manager.outbox().size());
		verify(events).save(any(HotelEvent.class));

	}

	@Test
	void paymentConfirmsPendingReservation() {
		Reservation r = reservation(ReservationStatus.PENDING, new BigDecimal("200"));
		when(reservations.findById(5L)).thenReturn(Optional.of(r));
		manager.recordPayment(5L, new BigDecimal("50"), "CARD", "TX-1", "test", false);
		assertEquals(ReservationStatus.CONFIRMED, r.getStatus());
		assertEquals(PaymentStatus.PARTIALLY_PAID, r.getPaymentStatus());
		assertEquals(new BigDecimal("50"), r.getPaidAmount());

	}

	@Test
	void fullPaymentMarksReservationPaid() {
		Reservation r = reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"));
		r.setPaidAmount(new BigDecimal("50"));
		when(reservations.findById(5L)).thenReturn(Optional.of(r));
		manager.recordPayment(5L, new BigDecimal("150"), "CASH", "RCPT-1", "test", false);
		assertEquals(PaymentStatus.PAID, r.getPaymentStatus());

	}

	@Test
	void cannotCancelCheckedInStay() {
		Reservation r = reservation(ReservationStatus.CHECKED_IN, new BigDecimal("200"));
		when(reservations.findById(5L)).thenReturn(Optional.of(r));
		assertThrows(IllegalStateException.class,
				() -> manager.cancelReservation(5L, "changed plans", false, true, "test", false));

	}

	@Test
	void cancellationRequiresMeaningfulReason() {
		Reservation r = reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"));
		when(reservations.findById(5L)).thenReturn(Optional.of(r));
		assertThrows(IllegalArgumentException.class,
				() -> manager.cancelReservation(5L, "no", false, true, "test", false));

	}

	@Test
	void checkoutAddsChargesAndLoyaltyPoints() {
		Reservation r = reservation(ReservationStatus.CHECKED_IN, new BigDecimal("200"));
		r.setPaidAmount(new BigDecimal("200"));
		r.setPaymentStatus(PaymentStatus.PAID);
		when(reservations.findById(5L)).thenReturn(Optional.of(r));
		manager.checkOut(5L, new CheckOutRequest(new BigDecimal("10"), BigDecimal.ZERO, new BigDecimal("5"), "CARD", "OUT-1"), "test",
				false);
		assertEquals(new BigDecimal("215"), r.getTotalAmount());
		assertEquals(ReservationStatus.CHECKED_OUT, r.getStatus());
		assertEquals(1, guest.getStays());
		assertEquals(21, guest.getLoyaltyPoints());

	}

	@Test
	void reportRejectsReversedPeriod() {
		assertThrows(IllegalArgumentException.class, () -> manager.managementReport(LocalDate.of(2027, 2, 2),
				LocalDate.of(2027, 2, 1), false, true, "TEXT"));

	}

	@Test
	void reportsAllMissingAndInvalidFieldsInOrder() {
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
				() -> manager.createReservation(null,
						new ReservationRequest(null, null, null, 0, -1, false, false, false, "x".repeat(1001), null, null), BigDecimal.ZERO, "CARD", "test", false));
		assertEquals("Guest is required; Room is required; Check-in date is required; "
			+ "Check-out date is required; At least one adult is required; Children cannot be negative; "
			+ "Special requests must not exceed 1000 characters; A valid source is required", e.getMessage());
		verify(guests, never()).findById(any());
		verify(reservations, never()).save(any());

	}

	@Test
	void reportsDateOrderAndPastArrivalTogether() {
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
				() -> manager.createReservation(1L,
						new ReservationRequest(1L, LocalDate.now().minusDays(2), LocalDate.now().minusDays(3), 1, 0, false, false, false, null, "DIRECT", null), BigDecimal.ZERO, "CARD", "test", false));
		assertEquals("Check-out must be after check-in; Check-in cannot be in the past", e.getMessage());
		verify(reservations, never()).save(any());
	}

	@Test
	void reportsUnknownGuestBeforeUnknownRoom() {
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
				() -> manager.createReservation(99L,
						new ReservationRequest(99L, LocalDate.now().plusDays(5), LocalDate.now().plusDays(7), 1, 0, false, false, false, null, "DIRECT", null), BigDecimal.ZERO, "CARD", "test", false));
		assertEquals("Guest not found", e.getMessage());
	}

	@Test
	void reportsUnknownRoom() {
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
				() -> manager.createReservation(1L,
						new ReservationRequest(99L, LocalDate.now().plusDays(5), LocalDate.now().plusDays(7), 1, 0, false, false, false, null, "DIRECT", null), BigDecimal.ZERO, "CARD", "test", false));
		assertEquals("Room not found", e.getMessage());
	}

	@Test
	void rejectsInactiveRoomBeforeCheckingCapacity() {
		room.setActive(false);
		IllegalStateException e = assertThrows(IllegalStateException.class,
				() -> manager.createReservation(1L,
						new ReservationRequest(1L, LocalDate.now().plusDays(5), LocalDate.now().plusDays(7), 2, 1, false, false, false, null, "DIRECT", null), BigDecimal.ZERO, "CARD", "test", false));
		assertEquals("Inactive room cannot be reserved", e.getMessage());
	}

	@Test
	void rejectsReservationOverRoomCapacity() {
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
				() -> manager.createReservation(1L,
						new ReservationRequest(1L, LocalDate.now().plusDays(5), LocalDate.now().plusDays(7), 2, 1, false, false, false, null, "DIRECT", null), BigDecimal.ZERO, "CARD", "test", false));
		assertEquals("Guest count exceeds room capacity", e.getMessage());
		verify(reservations, never()).save(any());
	}

	@Test
	void reportsRoomNotAvailableForOverlappingDates() {
		LocalDate checkIn = LocalDate.now().plusDays(5);
		LocalDate checkOut = LocalDate.now().plusDays(7);
		when(reservations.overlapping(1L, checkIn, checkOut)).thenReturn(List.of(new Reservation()));
		IllegalStateException e = assertThrows(IllegalStateException.class, () -> manager.createReservation(1L,
				new ReservationRequest(1L, checkIn, checkOut, 1, 0, false, false, false, null, "DIRECT", null), BigDecimal.ZERO, "CARD", "test", false));
		assertEquals("Room is not available for these dates", e.getMessage());
		verify(reservations, never()).save(any());
	}

	@Test
	void calculatePricesSummerWeekWithAllExtrasAndDiscounts() {
		guest.setVip(true);
		Reservation r = manager.createReservation(1L,
				new ReservationRequest(1L, LocalDate.of(2030, 7, 1), LocalDate.of(2030, 7, 8), 2, 0, true, true, true, null, "DIRECT", "summer10"), BigDecimal.ZERO, "CARD", "test", false);
		assertEquals(new BigDecimal("1022.00"), r.getRoomAmount());
		assertEquals(new BigDecimal("269"), r.getExtrasAmount());
		assertEquals(new BigDecimal("302.84"), r.getDiscountAmount());
		assertEquals(new BigDecimal("988.16"), r.getTotalAmount());
	}

	@Test
	void calculatePricesShoulderSeasonWithoutExtrasOrDiscounts() {
		Reservation r = manager.createReservation(1L,
				new ReservationRequest(1L, LocalDate.of(2030, 6, 3), LocalDate.of(2030, 6, 5), 1, 0, false, false, false, null, "DIRECT", null), BigDecimal.ZERO, "CARD", "test", false);
		assertEquals(new BigDecimal("240.00"), r.getRoomAmount());
		assertEquals(new BigDecimal("0"), r.getExtrasAmount());
		assertEquals(new BigDecimal("0.00"), r.getDiscountAmount());
		assertEquals(new BigDecimal("240.00"), r.getTotalAmount());

	}

	@Test
	void storesReservationDetailsWithoutDeposit() {
		when(reservations.count()).thenReturn(41L);
		Reservation r = manager.createReservation(1L,
				new ReservationRequest(1L, LocalDate.of(2030, 3, 4), LocalDate.of(2030, 3, 6), 1, 1, true, false, true, " late arrival ", "PHONE", null), BigDecimal.ZERO, "CARD", "test", false);
		assertEquals("RSV-" + r.getCreatedAt().format(DateTimeFormatter.ofPattern("yyMMddHHmmss")) + "-42", r.getCode());
		assertSame(guest, r.getGuest());
		assertSame(room, r.getRoom());
		assertEquals(LocalDate.of(2030, 3, 4), r.getCheckInDate());
		assertEquals(LocalDate.of(2030, 3, 6), r.getCheckOutDate());
		assertEquals(1, r.getAdults());
		assertEquals(1, r.getChildren());
		assertTrue(r.isBreakfast());
		assertFalse(r.isParking());
		assertTrue(r.isAirportTransfer());
		assertEquals("late arrival", r.getSpecialRequests());
		assertEquals("PHONE", r.getSource());
		assertEquals(BigDecimal.ZERO, r.getPaidAmount());
		assertEquals(PaymentStatus.UNPAID, r.getPaymentStatus());
		assertEquals(ReservationStatus.PENDING, r.getStatus());
		assertEquals(r.getCreatedAt(), r.getUpdatedAt());
		verify(payments, never()).save(any());
	}

	@Test
	void confirmsReservationWhenDepositIsPaid() {
		Reservation r = manager.createReservation(1L,
				new ReservationRequest(1L, LocalDate.of(2030, 3, 4), LocalDate.of(2030, 3, 6), 1, 0, false, false, false, "   ", "DIRECT", null), new BigDecimal("50"), "CARD", "test", false);
		assertEquals(ReservationStatus.CONFIRMED, r.getStatus());
		assertEquals(new BigDecimal("50"), r.getPaidAmount());
		assertEquals(PaymentStatus.PARTIALLY_PAID, r.getPaymentStatus());
		assertNull(r.getSpecialRequests());
		verify(payments).save(any());
	}

	@Test
	void logsCreationEventAndSendsConfirmation() {
		Reservation r = manager.createReservation(1L,
				new ReservationRequest(1L, LocalDate.of(2030, 3, 4), LocalDate.of(2030, 3, 6), 1, 0, false, false, false, null, "DIRECT", null), BigDecimal.ZERO, "CARD", "anna", true);
		ArgumentCaptor<HotelEvent> event = ArgumentCaptor.forClass(HotelEvent.class);
		verify(events).save(event.capture());
		assertEquals("RESERVATION", event.getValue().getEntityType());
		assertEquals("CREATED", event.getValue().getAction());
		assertEquals("anna", event.getValue().getActor());
		assertEquals("room=102, total=200.00", event.getValue().getDetails());
		assertEquals(r.getCreatedAt(), event.getValue().getOccurredAt());
		assertEquals(List.of("TO=maria@example.com|SUBJECT=Reservation " + r.getCode() + "|BODY=Stay 2030-03-04 to 2030-03-06, total EUR 200.00"), manager.outbox());
	}

	@Test
	void sendsNoConfirmationWhenNotRequest() {
		manager.createReservation(1L,
				new ReservationRequest(1L, LocalDate.of(2030, 3, 4), LocalDate.of(2030, 3, 6), 1, 0, false, false, false, null, "DIRECT", null), BigDecimal.ZERO, "CARD", "anna", false);
		assertTrue(manager.outbox().isEmpty());
	}

	@Test
	void reportsUnknownReservationBeforeValidatingUpdateFields() {
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
				() -> manager.updateReservation(99L,
                        new ReservationRequest(null, null, null, 0, -1, false, false, false, null, null, null), "test", false));
		assertEquals("Reservation not found", e.getMessage());
	}

	@Test
	void reportsAllMissingAndInvalidUpdateFieldsInOrder() {
		when(reservations.findById(5L)).thenReturn(Optional.of(reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"))));
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
				() -> manager.updateReservation(5L,
                        new ReservationRequest(null, null, null, 0, -1, false, false, false, "x".repeat(1001), "WEB", null), "test", false));
		assertEquals("Room is required; Check-in date is required; Check-out date is required; "
				+ "At least one adult is required; Children cannot be negative; "
				+ "Special requests must not exceed 1000 characters; A valid source is required", e.getMessage());
		verify(reservations, never()).save(any());
	}

	@Test
	void reportsUpdateDateOrderAndPastArrivalTogether() {
		when(reservations.findById(5L)).thenReturn(Optional.of(reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"))));
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
				() -> manager.updateReservation(5L,
                        new ReservationRequest(1L, LocalDate.now().minusDays(1), LocalDate.now().minusDays(2), 1, 0, false, false, false, null, "DIRECT", null), "test", false));
		assertEquals("Check-out must be after check-in; Check-in cannot be in the past", e.getMessage());
	}

	@Test
	void validatesUpdateFieldsBeforeCheckingStatus() {
		when(reservations.findById(5L)).thenReturn(Optional.of(reservation(ReservationStatus.CANCELLED, new BigDecimal("200"))));
		assertThrows(IllegalArgumentException.class,
				() -> manager.updateReservation(5L,
                        new ReservationRequest(null, LocalDate.now().plusDays(5), LocalDate.now().plusDays(7), 1, 0, false, false, false, null, "DIRECT", null), "test", false));
	}

	@Test
	void rejectsEditingCheckedOutOrCancelledReservation() {
		for (ReservationStatus status : List.of(ReservationStatus.CHECKED_OUT, ReservationStatus.CANCELLED)) {
			when(reservations.findById(5L)).thenReturn(Optional.of(reservation(status, new BigDecimal("200"))));
			IllegalStateException e = assertThrows(IllegalStateException.class,
					() -> manager.updateReservation(5L,
                            new ReservationRequest(1L, LocalDate.now().plusDays(5), LocalDate.now().plusDays(7), 1, 0, false, false, false, null, "DIRECT", null), "test", false));
			assertEquals("Completed or cancelled reservation cannot be edited", e.getMessage());
		}
		verify(reservations, never()).save(any());
	}

	@Test
	void rejectsUpdateToUnknownRoom() {
		when(reservations.findById(5L)).thenReturn(Optional.of(reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"))));
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
				() -> manager.updateReservation(5L,
                        new ReservationRequest(99L, LocalDate.now().plusDays(5), LocalDate.now().plusDays(7), 1, 0, false, false, false, null, "DIRECT", null), "test", false));
		assertEquals("Room not found", e.getMessage());
	}

	@Test
	void rejectsUpdateToInactiveRoomBeforeCheckingCapacity() {
		when(reservations.findById(5L)).thenReturn(Optional.of(reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"))));
		room.setActive(false);
		IllegalStateException e = assertThrows(IllegalStateException.class,
				() -> manager.updateReservation(5L,
                        new ReservationRequest(1L, LocalDate.now().plusDays(5), LocalDate.now().plusDays(7), 2, 1, false, false, false, null, "DIRECT", null), "test", false));
		assertEquals("Inactive room cannot be reserved", e.getMessage());
	}

	@Test
	void rejectsUpdateOverRoomCapacity() {
		when(reservations.findById(5L)).thenReturn(Optional.of(reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"))));
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
				() -> manager.updateReservation(5L,
                        new ReservationRequest(1L, LocalDate.now().plusDays(5), LocalDate.now().plusDays(7), 2, 1, false, false, false, null, "DIRECT", null), "test", false));
		assertEquals("Guest count exceeds room capacity", e.getMessage());
		verify(reservations, never()).save(any());
	}

	@Test
	void rejectsUpdateOverlappingAnotherReservation() {
		when(reservations.findById(5L)).thenReturn(Optional.of(reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"))));
		LocalDate checkIn = LocalDate.now().plusDays(5);
		LocalDate checkOut = LocalDate.now().plusDays(7);
		Reservation other = mock(Reservation.class);
		when(other.getId()).thenReturn(7L);
		when(reservations.overlapping(1L, checkIn, checkOut)).thenReturn(List.of(other));
		IllegalStateException e = assertThrows(IllegalStateException.class,
				() -> manager.updateReservation(5L,
                        new ReservationRequest(1L, checkIn, checkOut, 1, 0, false, false, false, null, "DIRECT", null), "test", false));
		assertEquals("Room is not available for these dates", e.getMessage());
		verify(reservations, never()).save(any());
	}

	@Test
	void allowsUpdateOverlappingOnlyItself() {
		Reservation r = reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"));
		when(reservations.findById(5L)).thenReturn(Optional.of(r));
		LocalDate checkIn = LocalDate.now().plusDays(5);
		LocalDate checkOut = LocalDate.now().plusDays(7);
		Reservation itself = mock(Reservation.class);
		when(itself.getId()).thenReturn(5L);
		when(reservations.overlapping(1L, checkIn, checkOut)).thenReturn(List.of(itself));
		assertDoesNotThrow(() -> manager.updateReservation(5L,
                new ReservationRequest(1L, checkIn, checkOut, 1, 0, false, false, false, null, "DIRECT", null), "test", false));
		verify(reservations).save(r);
	}

	@Test
	void repricesUpdatedSummerWeekWithAllExtrasAndDiscounts() {
		guest.setVip(true);
		when(reservations.findById(5L)).thenReturn(Optional.of(reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"))));
		Reservation r = manager.updateReservation(5L,
                new ReservationRequest(1L, LocalDate.of(2030, 7, 1), LocalDate.of(2030, 7, 8), 2, 0, true, true, true, null, "DIRECT", "summer10"), "test", false);
		assertEquals(new BigDecimal("1022.00"), r.getRoomAmount());
		assertEquals(new BigDecimal("269"), r.getExtrasAmount());
		assertEquals(new BigDecimal("302.84"), r.getDiscountAmount());
		assertEquals(new BigDecimal("988.16"), r.getTotalAmount());
	}

	@Test
	void repricesUpdatedJuneStayWithoutExtrasOrDiscounts() {
		when(reservations.findById(5L)).thenReturn(Optional.of(reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"))));
		Reservation r = manager.updateReservation(5L,
                new ReservationRequest(1L, LocalDate.of(2030, 6, 3), LocalDate.of(2030, 6, 5), 1, 0, false, false, false, null, "DIRECT", null), "test", false);
		assertEquals(new BigDecimal("240.00"), r.getRoomAmount());
		assertEquals(new BigDecimal("0"), r.getExtrasAmount());
		assertEquals(new BigDecimal("0.00"), r.getDiscountAmount());
		assertEquals(new BigDecimal("240.00"), r.getTotalAmount());
	}

	@Test
	void describesOldAndNewValuesOfUpdate() {
		Reservation r = reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"));
		LocalDate oldCheckIn = r.getCheckInDate();
		LocalDate oldCheckOut = r.getCheckOutDate();
		when(reservations.findById(5L)).thenReturn(Optional.of(r));
		when(rooms.findById(2L)).thenReturn(Optional.of(new Room("201", RoomType.DOUBLE, 3, new BigDecimal("150"))));
		manager.updateReservation(5L,
                new ReservationRequest(2L, LocalDate.of(2030, 3, 4), LocalDate.of(2030, 3, 6), 1, 0, false, false, false, null, "DIRECT", null), "test", false);
		ArgumentCaptor<HotelEvent> event = ArgumentCaptor.forClass(HotelEvent.class);
		verify(events).save(event.capture());
		assertEquals("room=102->201, dates=" + oldCheckIn + "/" + oldCheckOut
				+ "->2030-03-04/2030-03-06, total=200->300.00", event.getValue().getDetails());
	}

	@Test
	void appliesNewValuesAndKeepsTheRest() {
		Reservation r = reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"));
		Room newRoom = new Room("201", RoomType.DOUBLE, 3, new BigDecimal("150"));
		when(reservations.findById(5L)).thenReturn(Optional.of(r));
		when(rooms.findById(2L)).thenReturn(Optional.of(newRoom));
		manager.updateReservation(5L,
                new ReservationRequest(2L, LocalDate.of(2030, 3, 4), LocalDate.of(2030, 3, 6), 2, 1, true, false, true, "  quiet room  ", "AGENCY", null), "test", false);
		assertSame(newRoom, r.getRoom());
		assertEquals(LocalDate.of(2030, 3, 4), r.getCheckInDate());
		assertEquals(LocalDate.of(2030, 3, 6), r.getCheckOutDate());
		assertEquals(2, r.getAdults());
		assertEquals(1, r.getChildren());
		assertTrue(r.isBreakfast());
		assertFalse(r.isParking());
		assertTrue(r.isAirportTransfer());
		assertEquals("quiet room", r.getSpecialRequests());
		assertEquals("AGENCY", r.getSource());
		assertNotNull(r.getUpdatedAt());
		assertSame(guest, r.getGuest());
		assertEquals("RSV-X", r.getCode());
		assertEquals(ReservationStatus.CONFIRMED, r.getStatus());
		assertEquals(BigDecimal.ZERO, r.getPaidAmount());
		verify(reservations).save(r);
	}

	@Test
	void logsUpdateEventAndNotifiesGuest() {
		when(reservations.findById(5L)).thenReturn(Optional.of(reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"))));
		manager.updateReservation(5L,
                new ReservationRequest(1L, LocalDate.of(2030, 3, 4), LocalDate.of(2030, 3, 6), 1, 0, false, false, false, null, "DIRECT", null), "anna", true);
		ArgumentCaptor<HotelEvent> event = ArgumentCaptor.forClass(HotelEvent.class);
		verify(events).save(event.capture());
		assertEquals("RESERVATION", event.getValue().getEntityType());
		assertEquals(5L, event.getValue().getEntityId());
		assertEquals("UPDATED", event.getValue().getAction());
		assertEquals("anna", event.getValue().getActor());
		assertNotNull(event.getValue().getOccurredAt());
		assertEquals(List.of("TO=maria@example.com|SUBJECT=Reservation updated|BODY=" + event.getValue().getDetails()),
				manager.outbox());
	}

	@Test
	void doesNotNotifyGuestWhenNotRequested() {
		when(reservations.findById(5L)).thenReturn(Optional.of(reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"))));
		manager.updateReservation(5L,
                new ReservationRequest(1L, LocalDate.of(2030, 3, 4), LocalDate.of(2030, 3, 6), 1, 0, false, false, false, null, "DIRECT", null), "anna", false);
		assertTrue(manager.outbox().isEmpty());
	}

	@Test
	void rejectsCancellingCompletedStay() {
		when(reservations.findById(5L)).thenReturn(Optional.of(reservation(ReservationStatus.CHECKED_OUT, new BigDecimal("200"))));
		IllegalStateException e = assertThrows(IllegalStateException.class,
				() -> manager.cancelReservation(5L, "changed plans", false, true, "test", false));
		assertEquals("Checked-in or completed stay cannot be cancelled", e.getMessage());
	}

	@Test
	void rejectsCancellingTwiceBeforeCheckingReason() {
		when(reservations.findById(5L)).thenReturn(Optional.of(reservation(ReservationStatus.CANCELLED, new BigDecimal("200"))));
		IllegalStateException e = assertThrows(IllegalStateException.class,
				() -> manager.cancelReservation(5L, "no", false, true, "test", false));
		assertEquals("Reservation is already cancelled", e.getMessage());
		verify(reservations, never()).save(any());
	}

	@Test
	void chargesFullTotalOnArrivalDay() {
		assertEquals("200", cancellationFee(0, 4, false));
	}

	@Test
	void chargesHalfTotalOneOrTwoDaysBefore() {
		assertEquals("100.00", cancellationFee(1, 4, false));
		assertEquals("100.00", cancellationFee(2, 4, false));
	}

	@Test
	void chargesOneNightThreeToSixDaysBefore() {
		assertEquals("50.00", cancellationFee(3, 4, false));
		assertEquals("50.00", cancellationFee(6, 4, false));
	}

	@Test
	void chargesNothingFromSevenDaysBefore() {
		assertEquals("0", cancellationFee(7, 4, false));
		assertEquals("0", cancellationFee(30, 4, false));
	}

	@Test
	void waivedFeeIsZeroEvenOnArrivalDay() {
		assertEquals("0", cancellationFee(0, 4, true));
	}

	@Test
	void refundsWhatWasPaidAboveTheFee() {
		Reservation r = reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"));
		r.setCheckInDate(LocalDate.now().plusDays(2));
		r.setPaidAmount(new BigDecimal("150"));
		r.setPaymentStatus(PaymentStatus.PARTIALLY_PAID);
		when(reservations.findById(5L)).thenReturn(Optional.of(r));
		manager.cancelReservation(5L, "changed plans", false, true, "test", true);
		ArgumentCaptor<Payment> payment = ArgumentCaptor.forClass(Payment.class);
		verify(payments).save(payment.capture());
		assertSame(r, payment.getValue().getReservation());
		assertEquals(new BigDecimal("-50.00"), payment.getValue().getAmount());
		assertEquals("REFUND", payment.getValue().getMethod());
		assertEquals("CANCEL-RSV-X", payment.getValue().getReference());
		assertTrue(payment.getValue().isRefund());
		assertEquals(new BigDecimal("100.00"), r.getPaidAmount());
		assertEquals(PaymentStatus.REFUNDED, r.getPaymentStatus());
		assertEquals(ReservationStatus.CANCELLED, r.getStatus());
		assertTrue(manager.outbox().get(0).endsWith("Cancellation fee EUR 100.00, refund EUR 50.00"));
		verify(reservations).save(r);
	}

	@Test
	void keepsPaymentWhenRefundIsNotRequested() {
		Reservation r = reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"));
		r.setCheckInDate(LocalDate.now().plusDays(2));
		r.setPaidAmount(new BigDecimal("150"));
		r.setPaymentStatus(PaymentStatus.PARTIALLY_PAID);
		when(reservations.findById(5L)).thenReturn(Optional.of(r));
		manager.cancelReservation(5L, "changed plans", false, false, "test", true);
		verify(payments, never()).save(any());
		assertEquals(new BigDecimal("150"), r.getPaidAmount());
		assertEquals(PaymentStatus.PARTIALLY_PAID, r.getPaymentStatus());
		assertEquals(ReservationStatus.CANCELLED, r.getStatus());
		assertTrue(manager.outbox().get(0).endsWith("refund EUR 50.00"));
	}

	@Test
	void refundsNothingWhenFeeCoversPayment() {
		Reservation r = reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"));
		r.setCheckInDate(LocalDate.now().plusDays(2));
		r.setPaidAmount(new BigDecimal("50"));
		when(reservations.findById(5L)).thenReturn(Optional.of(r));
		manager.cancelReservation(5L, "changed plans", false, true, "test", true);
		verify(payments, never()).save(any());
		assertEquals(new BigDecimal("50"), r.getPaidAmount());
		assertEquals(PaymentStatus.UNPAID, r.getPaymentStatus());
		assertTrue(manager.outbox().get(0).endsWith("refund EUR 0"));
	}

	@Test
	void logsCancellationEventAndNotifiesGuest() {
		Reservation r = reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"));
		r.setCheckInDate(LocalDate.now().plusDays(2));
		r.setPaidAmount(new BigDecimal("150"));
		when(reservations.findById(5L)).thenReturn(Optional.of(r));
		manager.cancelReservation(5L, " changed plans ", false, true, "anna", true);
		ArgumentCaptor<HotelEvent> event = ArgumentCaptor.forClass(HotelEvent.class);
		verify(events).save(event.capture());
		assertEquals("RESERVATION", event.getValue().getEntityType());
		assertEquals(5L, event.getValue().getEntityId());
		assertEquals("CANCELLED", event.getValue().getAction());
		assertEquals("anna", event.getValue().getActor());
		assertEquals("reason=changed plans, fee=100.00, refund=50.00", event.getValue().getDetails());
		assertNotNull(event.getValue().getOccurredAt());
		assertEquals(List.of("TO=maria@example.com|SUBJECT=Reservation cancelled|BODY=Cancellation fee EUR 100.00, refund EUR 50.00"), manager.outbox());
	}

	@Test
	void doesNotNotifyGuestOfCancellationWhenNotRequested() {
		when(reservations.findById(5L)).thenReturn(Optional.of(reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"))));
		manager.cancelReservation(5L, "changed plans", false, true, "anna", false);
		assertTrue(manager.outbox().isEmpty());
	}

	@Test
	void addsParkingPerNightToQuote() {
		BigDecimal result = manager.quoteReservation(
				new QuoteRequest(1L, LocalDate.of(2027, 2, 1), LocalDate.of(2027, 2, 3), 1, 0, false, true, false, null, false));
		assertEquals(new BigDecimal("216.00"), result);
	}

	@Test
	void appliesPromoCodeToQuote() {
		BigDecimal result = manager.quoteReservation(
				new QuoteRequest(1L, LocalDate.of(2027, 2, 1), LocalDate.of(2027, 2, 3), 1, 0, false, false, false, "summer10", false));
		assertEquals(new BigDecimal("180.00"), result);
	}

	@Test
	void reportsAllInvalidGuestFieldsInOrderOnCreate() {
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
				() -> manager.createGuest(new GuestData(" A ", null, null, "abc", " ", null, false), "anna", false));
		assertEquals("First name must contain at least 2 characters; Last name must contain at least 2 characters; "
				+ "Valid email is required; Invalid phone; Country is required", e.getMessage());
	}

	@Test
	void createsGuestWithoutPhone() {
		assertDoesNotThrow(() -> manager.createGuest(
				new GuestData("Nikos", "Papas", "nikos@example.com", null, "Greece", null, false), "anna", false));
	}

	@Test
	void rejectsEmailAlreadyRegisteredOnCreate() {
		when(guests.findByEmailIgnoreCase("maria@example.com")).thenReturn(Optional.of(guest));
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
				() -> manager.createGuest(
						new GuestData("Nikos", "Papas", "maria@example.com", null, "Greece", null, false), "anna", false));
		assertEquals("Email already registered", e.getMessage());
	}

	@Test
	void allowsGuestToKeepOwnEmailOnUpdate() {
		Guest same = mock(Guest.class);
		when(same.getId()).thenReturn(1L);
		when(guests.findByEmailIgnoreCase("maria@example.com")).thenReturn(Optional.of(same));
		assertDoesNotThrow(() -> manager.updateGuest(1L,
				new GuestData("Maria", "Doe", "maria@example.com", "", "Greece", null, false), "anna", false));
	}

	@Test
	void rejectsEmailOfAnotherGuestOnUpdate() {
		Guest other = mock(Guest.class);
		when(other.getId()).thenReturn(7L);
		when(guests.findByEmailIgnoreCase("maria@example.com")).thenReturn(Optional.of(other));
		IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
				() -> manager.updateGuest(1L,
						new GuestData("Maria", "Doe", "maria@example.com", null, "Greece", null, false), "anna", false));
		assertEquals("Email already registered", e.getMessage());
	}

	@Test
	void logsGuestCreationAndSendsWelcome() {
		Guest saved = mock(Guest.class);
		when(saved.getId()).thenReturn(9L);
		when(saved.getEmail()).thenReturn("nikos@example.com");
		when(saved.getFirstName()).thenReturn("Nikos");
		when(guests.save(any())).thenReturn(saved);
		manager.createGuest(
				new GuestData("Nikos", "Papas", "nikos@example.com", null, "Greece", null, true), "anna", true);
		ArgumentCaptor<HotelEvent> event = ArgumentCaptor.forClass(HotelEvent.class);
		verify(events).save(event.capture());
		assertEquals("GUEST", event.getValue().getEntityType());
		assertEquals(9L, event.getValue().getEntityId());
		assertEquals("CREATED", event.getValue().getAction());
		assertEquals("anna", event.getValue().getActor());
		assertEquals("email=nikos@example.com, vip=true", event.getValue().getDetails());
		assertNotNull(event.getValue().getOccurredAt());
		assertEquals(List.of("TO=nikos@example.com|SUBJECT=Welcome|BODY=Welcome Nikos"), manager.outbox());
	}

	@Test
	void logsGuestUpdateAndSendsNotice() {
		manager.updateGuest(1L,
				new GuestData("Maria", "Doe", "Maria.New@Example.com", null, "Greece", null, false), "anna", true);
		ArgumentCaptor<HotelEvent> event = ArgumentCaptor.forClass(HotelEvent.class);
		verify(events).save(event.capture());
		assertEquals("GUEST", event.getValue().getEntityType());
		assertEquals(1L, event.getValue().getEntityId());
		assertEquals("UPDATED", event.getValue().getAction());
		assertEquals("anna", event.getValue().getActor());
		assertEquals("maria@example.com->Maria.New@Example.com", event.getValue().getDetails());
		assertNotNull(event.getValue().getOccurredAt());
		assertEquals(List.of("TO=maria.new@example.com|SUBJECT=Profile updated|BODY=Your guest profile was updated"), manager.outbox());
	}

	@Test
	void logsCheckInAndWelcomesGuest() {
		Reservation r = reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"));
		r.setCheckInDate(LocalDate.now());
		when(reservations.findById(5L)).thenReturn(Optional.of(r));
		manager.checkIn(5L,
				new CheckInRequest(2, 0, "AB12345", true, " late arrival "), "anna", true);
		ArgumentCaptor<HotelEvent> event = ArgumentCaptor.forClass(HotelEvent.class);
		verify(events).save(event.capture());
		assertEquals("RESERVATION", event.getValue().getEntityType());
		assertEquals(5L, event.getValue().getEntityId());
		assertEquals("CHECKED_IN", event.getValue().getAction());
		assertEquals("anna", event.getValue().getActor());
		assertEquals("guests=2, notes=late arrival", event.getValue().getDetails());
		assertNotNull(event.getValue().getOccurredAt());
		assertEquals(List.of("TO=maria@example.com|SUBJECT=Welcome|BODY=Welcome to our hotel. Room 102"), manager.outbox());
	}

	@Test
	void logsCheckOutAndEmailsInvoice() {
		Reservation r = reservation(ReservationStatus.CHECKED_IN, new BigDecimal("200"));
		r.setPaidAmount(new BigDecimal("215"));
		when(reservations.findById(5L)).thenReturn(Optional.of(r));
		manager.checkOut(5L,
				new CheckOutRequest(new BigDecimal("10"), BigDecimal.ZERO, new BigDecimal("5"), "CARD", "REF-1"), "anna", true);
		ArgumentCaptor<HotelEvent> event = ArgumentCaptor.forClass(HotelEvent.class);
		verify(events).save(event.capture());
		assertEquals("RESERVATION", event.getValue().getEntityType());
		assertEquals(5L, event.getValue().getEntityId());
		assertEquals("CHECKED_OUT", event.getValue().getAction());
		assertEquals("anna", event.getValue().getActor());
		assertEquals("extra charges=15, total=215", event.getValue().getDetails());
		assertNotNull(event.getValue().getOccurredAt());
		assertEquals(List.of("TO=maria@example.com|SUBJECT=Invoice RSV-X|BODY=Total EUR 215, paid EUR 215"), manager.outbox());
	}

	@Test
	void logsPaymentAndSendsReceipt() {
		Reservation r = reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"));
		when(reservations.findById(5L)).thenReturn(Optional.of(r));
		Payment saved = mock(Payment.class);
		when(saved.getId()).thenReturn(7L);
		when(payments.save(any())).thenReturn(saved);
		manager.recordPayment(5L, new BigDecimal("50"), "CARD", "TX-1", "anna", true);
		ArgumentCaptor<HotelEvent> event = ArgumentCaptor.forClass(HotelEvent.class);
		verify(events).save(event.capture());
		assertEquals("PAYMENT", event.getValue().getEntityType());
		assertEquals(7L, event.getValue().getEntityId());
		assertEquals("RECEIVED", event.getValue().getAction());
		assertEquals("anna", event.getValue().getActor());
		assertEquals("reservation=RSV-X, amount=50", event.getValue().getDetails());
		assertNotNull(event.getValue().getOccurredAt());
		assertEquals(List.of("TO=maria@example.com|SUBJECT=Payment receipt|BODY=Received EUR 50 for RSV-X"), manager.outbox());
	}

	@Test
	void reportsPeriodSummaryAndLogsReport() {
		Reservation r = reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"));
		r.setCheckInDate(LocalDate.of(2027, 2, 1));
		r.setCheckOutDate(LocalDate.of(2027, 2, 4));
		when(reservations.findAllByOrderByCheckInDateDesc()).thenReturn(List.of(r));
		String report = manager.managementReport(LocalDate.of(2027, 2, 1),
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
	void marksRoomCleanAndLogsIt() {
		room.setClean(false);
		manager.markRoomClean(1L, true, "eleni");
		assertTrue(room.isClean());
		ArgumentCaptor<HotelEvent> event = ArgumentCaptor.forClass(HotelEvent.class);
		verify(events).save(event.capture());
		assertEquals("ROOM", event.getValue().getEntityType());
		assertEquals(1L, event.getValue().getEntityId());
		assertEquals("CLEANED", event.getValue().getAction());
		assertEquals("eleni", event.getValue().getActor());
		assertEquals("room=102", event.getValue().getDetails());
		assertNotNull(event.getValue().getOccurredAt());
	}

	private Reservation reservation(ReservationStatus status, BigDecimal total) {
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

	private String cancellationFee(int daysUntilCheckIn, int nights, boolean waiveFee) {
		Reservation r = reservation(ReservationStatus.CONFIRMED, new BigDecimal("200"));
		r.setCheckInDate(LocalDate.now().plusDays(daysUntilCheckIn));
		r.setCheckOutDate(LocalDate.now().plusDays(daysUntilCheckIn + nights));
		when(reservations.findById(5L)).thenReturn(Optional.of(r));
		manager.cancelReservation(5L, "changed plans", waiveFee, false, "test", true);
		String email = manager.outbox().get(manager.outbox().size() - 1);
		return email.substring(email.indexOf("fee EUR ") + 8, email.indexOf(", refund"));
	}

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
		assertEquals(List.of(match), manager.searchReservations("rsv", "CONFIRMED", from, to, "PHONE", true));
		assertEquals(7, manager.searchReservations(null, "ALL", null, null, "ALL", false).size());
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
				manager.managementReport(from, to, false, false, "CSV"));
		assertEquals("HOTEL MANAGEMENT REPORT\nPeriod: 2027-02-01 - 2027-02-28\nReservations: 2\nRoom nights: 5\n"
					+ "Revenue: EUR 200\n" + "RSV-X | Maria Doe | room 102 | CANCELLED | EUR 90\n"
					+ "RSV-X | Maria Doe | room 102 | CONFIRMED | EUR 200\n", manager.managementReport(from, to, true, true, "TEXT"));
	}
}

