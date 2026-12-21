package gr.uoi.cse.hotel.service;

public record CheckInRequest(int actualAdults, int actualChildren, String documentNumber,
                             boolean roomInspected, String notes) {
}
