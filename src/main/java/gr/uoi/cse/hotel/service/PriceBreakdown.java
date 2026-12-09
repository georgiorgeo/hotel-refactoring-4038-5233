package gr.uoi.cse.hotel.service;

import java.math.BigDecimal;

record PriceBreakdown (BigDecimal roomAmount, BigDecimal extrasAmount,
                       BigDecimal discountAmount, BigDecimal totalAmount) {

}
