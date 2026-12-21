package gr.uoi.cse.hotel.service;

import java.time.LocalDate;

public record ReservationRequest(Long roomId, LocalDate checkIn, LocalDate checkOut, int adults,
                                 int children, boolean breakfast, boolean parking, boolean airportTransfer,
                                 String specialRequests, String source, String promoCode) {

    public QuoteRequest toQuote(boolean vip){
        return new QuoteRequest(roomId, checkIn, checkOut, adults, children,
                            breakfast, parking, airportTransfer, promoCode, vip);
    }
}

