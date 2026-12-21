package gr.uoi.cse.hotel.service;

import java.time.LocalDate;

public record QuoteRequest(Long roomId, LocalDate checkIn, LocalDate checkOut, int adults,
                           int children, boolean breakfast, boolean parking, boolean airportTransfer,
                           String promoCode, boolean vip) {
}
