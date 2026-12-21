package gr.uoi.cse.hotel.web;

import gr.uoi.cse.hotel.service.CheckInRequest;

public class CheckInForm {

    private int actualAdults;
    private Integer actualChildren = 0;
    private String documentNumber;
    private boolean roomInspected;
    private String notes;
    private String actor = "reception";
    private boolean sendWelcome = true;

    public CheckInRequest toRequest() {
        return new CheckInRequest(actualAdults, actualChildren == null ? 0 : actualChildren,
                documentNumber, roomInspected, notes);
    }

    public int getActualAdults() {
        return actualAdults;
    }

    public void setActualAdults(int actualAdults) {
        this.actualAdults = actualAdults;
    }

    public Integer getActualChildren() {
        return actualChildren;
    }

    public void setActualChildren(Integer actualChildren) {
        this.actualChildren = actualChildren;
    }

    public String getDocumentNumber() {
        return documentNumber;
    }

    public void setDocumentNumber(String documentNumber) {
        this.documentNumber = documentNumber;
    }

    public boolean isRoomInspected() {
        return roomInspected;
    }

    public void setRoomInspected(boolean roomInspected) {
        this.roomInspected = roomInspected;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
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
}
