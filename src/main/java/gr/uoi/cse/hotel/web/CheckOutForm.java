package gr.uoi.cse.hotel.web;

import gr.uoi.cse.hotel.service.CheckOutRequest;
import java.math.BigDecimal;

public class CheckOutForm {

    private BigDecimal minibar;
    private BigDecimal damages;
    private BigDecimal lateFee;
    private String paymentMethod = "CARD";
    private String paymentReference;
    private String actor = "reception";
    private boolean emailInvoice = true;

    public CheckOutRequest toRequest() {
        return new CheckOutRequest(zeroIfEmpty(minibar), zeroIfEmpty(damages),
                zeroIfEmpty(lateFee), paymentMethod, paymentReference);
    }

    private BigDecimal zeroIfEmpty(BigDecimal amount) {
        return amount == null ? BigDecimal.ZERO : amount;
    }

    public BigDecimal getMinibar() {
        return minibar;
    }

    public void setMinibar(BigDecimal minibar) {
        this.minibar = minibar;
    }

    public BigDecimal getDamages() {
        return damages;
    }

    public void setDamages(BigDecimal damages) {
        this.damages = damages;
    }

    public BigDecimal getLateFee() {
        return lateFee;
    }

    public void setLateFee(BigDecimal lateFee) {
        this.lateFee = lateFee;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getPaymentReference() {
        return paymentReference;
    }

    public void setPaymentReference(String paymentReference) {
        this.paymentReference = paymentReference;
    }

    public String getActor() {
        return actor;
    }

    public void setActor(String actor) {
        this.actor = actor;
    }

    public boolean isEmailInvoice() {
        return emailInvoice;
    }

    public void setEmailInvoice(boolean emailInvoice) {
        this.emailInvoice = emailInvoice;
    }
}
