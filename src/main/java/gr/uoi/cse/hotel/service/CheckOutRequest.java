package gr.uoi.cse.hotel.service;

import java.math.BigDecimal;

public record CheckOutRequest(BigDecimal minibar, BigDecimal damages, BigDecimal lateFee,
                              String paymentMethod, String paymentReference) {
}
