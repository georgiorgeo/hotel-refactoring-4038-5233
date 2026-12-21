package gr.uoi.cse.hotel.web;

import gr.uoi.cse.hotel.service.GuestData;

public class GuestForm {

    private String firstName;
    private String lastName;
    private String email;
    private String phone;
    private String country;
    private String documentNumber;
    private boolean vip;
    private String actor = "reception";
    private boolean sendWelcome = true;
    private boolean sendNotice = true;

    public GuestData toData() {
        return new GuestData(firstName, lastName, email, phone, country, documentNumber, vip);
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getCountry() {
        return country;
    }

    public void setCountry(String country) {
        this.country = country;
    }

    public String getDocumentNumber() {
        return documentNumber;
    }

    public void setDocumentNumber(String documentNumber) {
        this.documentNumber = documentNumber;
    }

    public boolean isVip() {
        return vip;
    }

    public void setVip(boolean vip) {
        this.vip = vip;
    }

    public String getActor() {
        return actor;
    }

    public void setActor(String actor) {
        this.actor = actor;
    }

    public boolean isSendWelcome() {
        return sendWelcome;
    }

    public void setSendWelcome(boolean sendWelcome) {
        this.sendWelcome = sendWelcome;
    }

    public boolean isSendNotice() {
        return sendNotice;
    }

    public void setSendNotice(boolean sendNotice) {
        this.sendNotice = sendNotice;
    }
}
