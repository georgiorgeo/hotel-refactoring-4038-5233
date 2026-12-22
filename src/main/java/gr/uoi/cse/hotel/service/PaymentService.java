package gr.uoi.cse.hotel.service;

import gr.uoi.cse.hotel.model.Payment;
import gr.uoi.cse.hotel.model.PaymentStatus;
import gr.uoi.cse.hotel.model.Reservation;
import gr.uoi.cse.hotel.model.ReservationStatus;
import gr.uoi.cse.hotel.repository.PaymentRepository;
import gr.uoi.cse.hotel.repository.ReservationRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional
public class PaymentService {

    private final PaymentRepository payments;
    private final ReservationRepository reservations;
    private final ReservationSearchService reservationSearch;
    private final NotificationService notifications;

    public PaymentService(PaymentRepository payments, ReservationRepository reservations,
                          ReservationSearchService reservationSearch, NotificationService notifications) {
        this.payments = payments;
        this.reservations = reservations;
        this.reservationSearch = reservationSearch;
        this.notifications = notifications;
    }

    public Payment recordPayment(Long id, BigDecimal amount, String method, String reference, String actor,
                                 boolean sendReceipt) {
        Reservation r = reservationSearch.getReservation(id);
        Payment p = receivePayment(r, amount, method, reference, actor);
        if (sendReceipt)
            notifications.sendEmail(r.getGuest().getEmail(), "Payment receipt", "Received EUR " + amount + " for " + r.getCode());
        return p;
    }

    public Payment receivePayment(Reservation r, BigDecimal amount, String method, String reference,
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
        notifications.logEvent("PAYMENT", p.getId(), "RECEIVED", actor,
                "reservation=" + r.getCode() + ", amount=" + amount, LocalDateTime.now());
        return p;
    }

    public void issueRefund(Reservation r, BigDecimal amount) {
        payments.save(new Payment(r, amount.negate(), "REFUND", "CANCEL-" + r.getCode(), LocalDateTime.now(), true));
        r.setPaidAmount(r.getPaidAmount().subtract(amount));
        r.setPaymentStatus(PaymentStatus.REFUNDED);
    }

    public List<Payment> payments(Long id) {
        return payments.findByReservationIdOrderByPaidAt(id);

    }
}
