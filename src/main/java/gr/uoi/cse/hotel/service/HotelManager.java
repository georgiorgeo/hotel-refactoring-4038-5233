package gr.uoi.cse.hotel.service;

import gr.uoi.cse.hotel.model.*;
import gr.uoi.cse.hotel.repository.GuestRepository;
import gr.uoi.cse.hotel.repository.ReservationRepository;
import gr.uoi.cse.hotel.repository.RoomRepository;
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
//cs Large Class
/** Intentionally oversized application service for a refactoring exercise. */
@Service
@Transactional
public class HotelManager {

	private final PricingService pricing;
	private final ReservationSearchService reservationSearch;
	private final RoomService roomService;
	private final GuestService guestService;
	private final StayService stayService;
	private final ReservationRepository reservations;
	private final PaymentService paymentService;
	private final NotificationService notifications;
	private final ReportService reportService;
	private final ReservationService reservationService;

	public HotelManager(RoomRepository r, GuestRepository g, ReservationRepository b,
			NotificationService n, PricingService pr, ReservationSearchService rs,
						RoomService ro, PaymentService ps, GuestService gs, StayService ss,
						ReportService rp, ReservationService res) {
		reservationSearch = rs;
		reservations = b;
		paymentService = ps;
		roomService = ro;
		stayService = ss;
		reportService = rp;
		guestService = gs;
		notifications = n;
		pricing = pr;
		reservationService = res;
	}


	public List<Reservation> searchReservations(String query, String status, LocalDate from, LocalDate to,
												String source, boolean unpaidOnly) {
		return reservationSearch.searchReservations(query, status, from, to, source, unpaidOnly);
	}

	// cs: 1. long parameter list
	public BigDecimal quoteReservation(QuoteRequest request) {
		return reservationService.quoteReservation(request);
	}

	// cs: 1. long parameter list
	public Reservation createReservation(Long guestId, ReservationRequest request, BigDecimal deposit, String paymentMethod,
										 String actor, boolean sendConfirmation) {

		return reservationService.createReservation(guestId, request, deposit, paymentMethod, actor, sendConfirmation);
	}

	public Reservation checkIn(Long id, CheckInRequest checkInRequest, String actor, boolean sendWelcome) {
		return stayService.checkIn(id, checkInRequest, actor, sendWelcome);
	}

	public Reservation checkOut(Long id, CheckOutRequest checkOutRequest, String actor, boolean emailInvoice) {
		return stayService.checkOut(id, checkOutRequest, actor, emailInvoice);
	}

	public Reservation updateReservation(Long id,
										 ReservationRequest request, String actor, boolean notifyGuest) {

		return reservationService.updateReservation(id, request, actor, notifyGuest);
	}

	public Reservation cancelReservation(Long id, String reason, boolean waiveFee, boolean refund, String actor,
			boolean notifyGuest) {

		return reservationService.cancelReservation(id, reason, waiveFee, refund, actor, notifyGuest);
	}

	public String managementReport(LocalDate from,  LocalDate to, boolean includeCancelled, boolean details, String format) {
		return reportService.managementReport(from, to, includeCancelled, details, format);
	}

	public Guest createGuest(GuestData guestData, String actor, boolean sendWelcome) {
		return guestService.createGuest(guestData, actor, sendWelcome);
	}

	public Guest updateGuest(Long id, GuestData guestData, String actor, boolean sendNotice) {
		return guestService.updateGuest(id, guestData, actor, sendNotice);
	}

	public Guest getGuest(Long id) {
		return guestService.getGuest(id);
	}

	public List<Guest> allGuests() {
		return guestService.allGuests();
	}

	public Payment recordPayment(Long id, BigDecimal amount, String method, String reference, String actor,
			boolean sendReceipt) {
		return paymentService.recordPayment(id, amount, method, reference, actor, sendReceipt);
	}

	public void markRoomClean(Long id, boolean inspected, String employee) {

		roomService.markRoomClean(id, inspected, employee);
	}

	public List<HotelEvent> events() {
		return notifications.events();
	}

	public List<String> outbox() {
		return notifications.outbox();
	}

	public void clearOutbox() {
		notifications.clearOutbox();
	}

	public Reservation getReservation(Long id) {
		return reservationSearch.getReservation(id);

	}

	public List<Room> allRooms() {
		return roomService.allRooms();
	}

	public List<Room> activeRooms() {
		return roomService.activeRooms();
	}

	public List<Reservation> allReservations() {
		return reservationSearch.allReservations();

	}

	public List<Payment> payments(Long id) {
		return paymentService.payments(id);

	}

}
