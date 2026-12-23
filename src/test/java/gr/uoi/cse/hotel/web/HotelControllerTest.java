package gr.uoi.cse.hotel.web;

import gr.uoi.cse.hotel.model.*;
import gr.uoi.cse.hotel.service.*;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(HotelController.class)
public class HotelControllerTest {

    @Autowired
    MockMvc mvc;

    @MockBean
    HotelManager manager;

    LocalDate checkIn = LocalDate.of(2027, 3, 1);
    LocalDate checkOut = LocalDate.of(2027, 3, 4);

    @Test
    void createPassesEveryFormValueToService() throws Exception {
        Reservation created = mock(Reservation.class);
        when(created.getId()).thenReturn(9L);
        when(created.getCode()).thenReturn("RSV-9");
        when(manager.createReservation(1L,
                new ReservationRequest(2L, checkIn, checkOut, 2, 1, true, true, true, "quiet room", "PHONE", "SUMMER10"), new BigDecimal("50.00"), "CASH", "anna", false)).thenReturn(created);
        mvc.perform(post("/reservations")
                        .param("guestId", "1")
                        .param("roomId", "2")
                        .param("checkIn", "2027-03-01")
                        .param("checkOut", "2027-03-04")
                        .param("adults", "2")
                        .param("children", "1")
                        .param("parking", "on")
                        .param("breakfast", "on")
                        .param("airportTransfer", "on")
                        .param("specialRequests", "quiet room")
                        .param("source", "PHONE")
                        .param("promoCode", "SUMMER10")
                        .param("deposit", "50.00")
                        .param("paymentMethod", "CASH")
                        .param("actor", "anna")
                        .param("sendConfirmation", "false"))
                .andExpect(redirectedUrl("/reservations/9"))
                .andExpect(flash().attribute("message", "Reservation RSV-9 created"));
    }

    @Test
    void createUsesDefaultsForMissingOptionalValues() throws Exception {
        Reservation created = mock(Reservation.class);
        when(created.getId()).thenReturn(9L);
        when(created.getCode()).thenReturn("RSV-9");
        when(manager.createReservation(1L,
                new ReservationRequest(2L, checkIn, checkOut, 2, 0,
                        false, false, false, null, "DIRECT", null),
                new BigDecimal("0"), "CARD", "reception", true)).thenReturn(created);
        mvc.perform(post("/reservations")
                        .param("guestId", "1")
                        .param("roomId", "2")
                        .param("checkIn", "2027-03-01")
                        .param("checkOut", "2027-03-04")
                        .param("adults", "2")
                        .param("source", "DIRECT"))
                .andExpect(redirectedUrl("/reservations/9"));
    }

    @Test
    void updatePassesEveryFormValueToService() throws Exception {
        mvc.perform(post("/reservations/5")
                        .param("roomId", "2")
                        .param("checkIn", "2027-03-01")
                        .param("checkOut", "2027-03-04")
                        .param("adults", "2")
                        .param("children", "1")
                        .param("breakfast", "on")
                        .param("parking", "on")
                        .param("airportTransfer", "on")
                        .param("specialRequests", "quiet room")
                        .param("source", "PHONE")
                        .param("promoCode", "SUMMER10")
                        .param("actor", "anna")
                        .param("notifyGuest", "false"))
                .andExpect(redirectedUrl("/reservations/5"));
        verify(manager).updateReservation(5L,
                new ReservationRequest(2L, checkIn, checkOut, 2, 1, true, true, true, "quiet room", "PHONE", "SUMMER10"), "anna", false);
    }

    @Test
    void updateUsesDefaultsForMissingOptionalValues() throws Exception {
        mvc.perform(post("/reservations/5")
                        .param("roomId", "2")
                        .param("checkIn", "2027-03-01")
                        .param("checkOut", "2027-03-04")
                        .param("adults", "2")
                        .param("source", "DIRECT"))
                .andExpect(redirectedUrl("/reservations/5"));
        verify(manager).updateReservation(5L,
                new ReservationRequest(2L, checkIn, checkOut, 2, 0, false, false, false, null, "DIRECT", null), "reception", true);
    }

    @Test
    void quotePassesEveryFormValueToService() throws Exception {
        when(manager.quoteReservation(
                new QuoteRequest(2L, checkIn, checkOut, 2, 1, true, true, true, "SUMMER10", true)))
                .thenReturn(new BigDecimal("321.00"));
        mvc.perform(get("/quote")
                        .param("roomId", "2")
                        .param("checkIn", "2027-03-01")
                        .param("checkOut", "2027-03-04")
                        .param("adults", "2")
                        .param("children", "1")
                        .param("breakfast", "on")
                        .param("parking", "on")
                        .param("transfer", "on")
                        .param("promoCode", "SUMMER10")
                        .param("vip", "on"))
                .andExpect(view().name("quote"))
                .andExpect(model().attribute("quote", new BigDecimal("321.00")));
    }

    @Test
    void quoteTreatsEmptyFieldsAsDefaults() throws Exception {
        mvc.perform(get("/quote")
                        .param("roomId", "2")
                        .param("checkIn", "")
                        .param("checkOut", "")
                        .param("adults", "")
                        .param("children", "")
                        .param("promoCode", ""))
                .andExpect(view().name("quote"));
        verify(manager).quoteReservation(
                new QuoteRequest(2L, null, null, 1, 0, false, false, false, "", false));
    }

    @Test
    void createGuestPassesEveryFormValueToService() throws Exception {
        mvc.perform(post("/guests")
                        .param("firstName", "Nikos")
                        .param("lastName", "Papas")
                        .param("email", "nikos@example.com")
                        .param("phone", "6900000000")
                        .param("country", "Greece")
                        .param("documentNumber", "AB123")
                        .param("vip", "on")
                        .param("actor", "anna")
                        .param("sendWelcome", "false"))
                .andExpect(redirectedUrl("/guests"));
        verify(manager).createGuest(
                new GuestData("Nikos", "Papas", "nikos@example.com", "6900000000", "Greece", "AB123", true), "anna", false);
    }

    @Test
    void createGuestUsesDefaultsForMissingOptionalValues() throws Exception {
        mvc.perform(post("/guests")
                        .param("firstName", "Nikos")
                        .param("lastName", "Papas")
                        .param("email", "nikos@example.com")
                        .param("country", "Greece"))
                .andExpect(redirectedUrl("/guests"));
        verify(manager).createGuest(
                new GuestData("Nikos", "Papas", "nikos@example.com", null, "Greece", null, false), "reception", true);
    }

    @Test
    void updateGuestPassesEveryFormValueToService() throws Exception {
        mvc.perform(post("/guests/3")
                        .param("firstName", "Nikos")
                        .param("lastName", "Papas")
                        .param("email", "nikos@example.com")
                        .param("phone", "6900000000")
                        .param("country", "Greece")
                        .param("documentNumber", "AB123")
                        .param("vip", "on")
                        .param("actor", "anna")
                        .param("sendNotice", "false"))
                .andExpect(redirectedUrl("/guests"));
        verify(manager).updateGuest(3L,
                new GuestData("Nikos", "Papas", "nikos@example.com", "6900000000", "Greece", "AB123", true), "anna", false);
    }

    @Test
    void updateGuestUsesDefaultsForMissingOptionalValues() throws Exception {
        mvc.perform(post("/guests/3")
                        .param("firstName", "Nikos")
                        .param("lastName", "Papas")
                        .param("email", "nikos@example.com")
                        .param("country", "Greece"))
                .andExpect(redirectedUrl("/guests"));
        verify(manager).updateGuest(3L,
                new GuestData("Nikos", "Papas", "nikos@example.com", null, "Greece", null, false), "reception", true);
    }

    @Test
    void checkInPassesEveryFormValueToService() throws Exception {
        mvc.perform(post("/reservations/5/check-in")
                        .param("actualAdults", "2")
                        .param("actualChildren", "1")
                        .param("documentNumber", "AB12345")
                        .param("roomInspected", "on")
                        .param("notes", "late arrival")
                        .param("actor", "anna")
                        .param("sendWelcome", "false"))
                        .andExpect(redirectedUrl("/reservations/5"));
        verify(manager).checkIn(5L,
                new CheckInRequest(2, 1, "AB12345", true, "late arrival"), "anna", false);
    }

    @Test
    void checkInTreatsEmptyFieldsAsDefaults() throws Exception {
        mvc.perform(post("/reservations/5/check-in")
                        .param("actualAdults", "2")
                        .param("actualChildren", "")
                        .param("documentNumber", "AB12345")
                        .param("notes", ""))
                .andExpect(redirectedUrl("/reservations/5"));
        verify(manager).checkIn(5L,
                new CheckInRequest(2, 0, "AB12345", false, ""), "reception", true);
    }

    @Test
    void checkOutPassesEveryFormValueToService() throws Exception {
        mvc.perform(post("/reservations/5/check-out")
                        .param("minibar", "12.50")
                        .param("damages", "30.00")
                        .param("lateFee", "20.00")
                        .param("paymentMethod", "CASH")
                        .param("paymentReference", "REF-1")
                        .param("actor", "anna")
                        .param("emailInvoice", "false"))
                .andExpect(redirectedUrl("/reservations/5"));
        verify(manager).checkOut(5L,
                new CheckOutRequest(new BigDecimal("12.50"), new BigDecimal("30.00"), new BigDecimal("20.00"), "CASH", "REF-1"), "anna", false);
    }

    @Test
    void checkOutTreatsEmptyFieldsAsDefaults() throws Exception {
        mvc.perform(post("/reservations/5/check-out")
                        .param("minibar", "")
                        .param("damages", "")
                        .param("lateFee", "")
                        .param("paymentReference", "CHECKOUT"))
                .andExpect(redirectedUrl("/reservations/5"));
        verify(manager).checkOut(5L,
                new CheckOutRequest(new BigDecimal("0"), new BigDecimal("0"), new BigDecimal("0"), "CARD", "CHECKOUT"), "reception", true);
    }

    @Test
    void guestPagesShowGuests() throws Exception {
        Guest guest = new Guest("Nikos", "Papas", "nikos@example.com", null, "Greece", null);
        when(manager.allGuests()).thenReturn(List.of(guest));
        when(manager.getGuest(3L)).thenReturn(guest);
        mvc.perform(get("/guests"))
                .andExpect(view().name("guests"))
                .andExpect(model().attribute("guests", List.of(guest)));
        mvc.perform(get("/guests/new"))
                .andExpect(view().name("guest-form"));
        mvc.perform(get("/guests/3/edit"))
                .andExpect(view().name("guest-form"))
                .andExpect(model().attribute("guest", guest));
    }
}