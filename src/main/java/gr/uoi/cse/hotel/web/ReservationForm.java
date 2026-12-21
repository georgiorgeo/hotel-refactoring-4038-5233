package gr.uoi.cse.hotel.web;

import gr.uoi.cse.hotel.service.ReservationRequest;
import org.springframework.format.annotation.DateTimeFormat;
import java.math.BigDecimal;
import java.time.LocalDate;

public class ReservationForm {

    private Long guestId;
    private Long roomId;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate checkIn;
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate checkOut;
    private int adults;
    private Integer children = 0;
    private boolean breakfast;
    private boolean parking;
    private boolean airportTransfer;
    private String specialRequests;
    private String source;
    private String promoCode;
    private BigDecimal deposit = BigDecimal.ZERO;
    private String paymentMethod = "CARD";
    private String actor = "reception";
    private boolean sendConfirmation = true;
    private boolean notifyGuest = true;

    public ReservationRequest toRequest() {
        return new ReservationRequest(roomId, checkIn, checkOut, adults, children == null ? 0 : children,
                breakfast, parking, airportTransfer, specialRequests, source, promoCode);
    }

    public Long getGuestId() {
        return guestId;
    }

    public void setGuestId(Long guestId) {
        this.guestId = guestId;
    }

    public Long getRoomId() {
        return roomId;
    }

    public void setRoomId(Long roomId) {
        this.roomId = roomId;
    }

    public LocalDate getCheckIn() {
        return checkIn;
    }

    public void setCheckIn(LocalDate checkIn) {
        this.checkIn = checkIn;
    }

    public LocalDate getCheckOut() {
        return checkOut;
    }

    public void setCheckOut(LocalDate checkOut) {
        this.checkOut = checkOut;
    }

    public int getAdults() {
        return adults;
    }

    public void setAdults(int adults) {
        this.adults = adults;
    }

    public Integer getChildren() {
        return children;
    }

    public void setChildren(Integer children) {
        this.children = children;
    }

    public boolean isBreakfast() {
        return breakfast;
    }

    public void setBreakfast(boolean breakfast) {
        this.breakfast = breakfast;
    }

    public boolean isParking() {
        return parking;
    }

    public void setParking(boolean parking) {
        this.parking = parking;
    }

    public boolean isAirportTransfer() {
        return airportTransfer;
    }

    public void setAirportTransfer(boolean airportTransfer) {
        this.airportTransfer = airportTransfer;
    }

    public String getSpecialRequests() {
        return specialRequests;
    }

    public void setSpecialRequests(String specialRequests) {
        this.specialRequests = specialRequests;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public String getPromoCode() {
        return promoCode;
    }

    public void setPromoCode(String promoCode) {
        this.promoCode = promoCode;
    }

    public BigDecimal getDeposit() {
        return deposit == null ? BigDecimal.ZERO : deposit;
    }

    public void setDeposit(BigDecimal deposit) {
        this.deposit = deposit;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getActor() {
        return actor;
    }

    public void setActor(String actor) {
        this.actor = actor;
    }

    public boolean isSendConfirmation() {
        return sendConfirmation;
    }

    public void setSendConfirmation(boolean sendConfirmation) {
        this.sendConfirmation = sendConfirmation;
    }

    public boolean isNotifyGuest() {
        return notifyGuest;
    }

    public void setNotifyGuest(boolean notifyGuest) {
        this.notifyGuest = notifyGuest;
    }
}
