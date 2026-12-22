package gr.uoi.cse.hotel.service;

import gr.uoi.cse.hotel.model.Reservation;
import gr.uoi.cse.hotel.model.Room;
import org.springframework.stereotype.Service;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.Month;
import java.time.temporal.ChronoUnit;

@Service
public class PricingService {

    private static final BigDecimal HIGH_SEASON_RATE = new BigDecimal("1.40");
    private static final BigDecimal SHOULDER_SEASON_RATE = new BigDecimal("1.20");
    private static final BigDecimal WEEKEND_RATE = new BigDecimal("1.15");
    private static final int BREAKFAST_PRICE_PER_PERSON_PER_NIGHT = 12;
    private static final int PARKING_PRICE_PER_NIGHT = 8;
    private static final BigDecimal AIRPORT_TRANSFER_PRICE = new BigDecimal("45");
    private static final BigDecimal VIP_DISCOUNT_RATE = new BigDecimal("0.10");
    private static final String PROMO_CODE = "SUMMER10";
    private static final BigDecimal PROMO_DISCOUNT_RATE = new BigDecimal("0.10");
    private static final int LONG_STAY_MIN_NIGHTS = 7;
    private static final BigDecimal LONG_STAY_DISCOUNT_RATE = new BigDecimal("0.07");

    public PriceBreakdown calculatePrice(Room room, QuoteRequest quote) {

        long nights = ChronoUnit.DAYS.between(quote.checkIn(), quote.checkOut());
        BigDecimal roomAmount = BigDecimal.ZERO;

        for (int i = 0; i < nights; i++) {
            LocalDate day = quote.checkIn().plusDays(i);
            BigDecimal rate = room.getBasePrice();
            Month month = day.getMonth();
            if (month == Month.JULY || month == Month.AUGUST)
                rate = rate.multiply(HIGH_SEASON_RATE);
            else if (month == Month.JUNE || month == Month.SEPTEMBER)
                rate = rate.multiply(SHOULDER_SEASON_RATE);
            if (day.getDayOfWeek() == DayOfWeek.FRIDAY || day.getDayOfWeek() == DayOfWeek.SATURDAY)
                rate = rate.multiply(WEEKEND_RATE);
            roomAmount = roomAmount.add(rate);
        }

        BigDecimal extras = BigDecimal.ZERO;
        if (quote.breakfast())
            extras = extras.add(new BigDecimal(BREAKFAST_PRICE_PER_PERSON_PER_NIGHT * (quote.adults() + quote.children()) * nights));
        if (quote.parking())
            extras = extras.add(new BigDecimal(PARKING_PRICE_PER_NIGHT * nights));
        if (quote.airportTransfer())
            extras = extras.add(AIRPORT_TRANSFER_PRICE);

        BigDecimal subtotal = roomAmount.add(extras);
        BigDecimal discount = BigDecimal.ZERO;
        if (quote.vip())
            discount = discount.add(subtotal.multiply(VIP_DISCOUNT_RATE));
        if (PROMO_CODE.equalsIgnoreCase(quote.promoCode()))
            discount = discount.add(roomAmount.multiply(PROMO_DISCOUNT_RATE));
        if (nights >= LONG_STAY_MIN_NIGHTS)
            discount = discount.add(roomAmount.multiply(LONG_STAY_DISCOUNT_RATE));
        BigDecimal total = subtotal.subtract(discount).setScale(2, RoundingMode.HALF_UP);

        return new PriceBreakdown(roomAmount, extras, discount, total);
    }

    public BigDecimal calculateCancellationFee(Reservation r) {
        long daysUntilCheckIn = ChronoUnit.DAYS.between(LocalDate.now(), r.getCheckInDate());
        if (daysUntilCheckIn < 1)
            return r.getTotalAmount();
        if (daysUntilCheckIn < 3)
            return r.getTotalAmount().multiply(new BigDecimal("0.50"));
        if (daysUntilCheckIn < 7)
            return oneNightPrice(r);
        return BigDecimal.ZERO;
    }

    private BigDecimal oneNightPrice(Reservation r) {
        long nights = Math.max(1, ChronoUnit.DAYS.between(r.getCheckInDate(), r.getCheckOutDate()));
        return r.getRoomAmount().divide(new BigDecimal(nights), 2, RoundingMode.HALF_UP);
    }
}
