package gr.uoi.cse.hotel.web;

import gr.uoi.cse.hotel.model.Guest;
import gr.uoi.cse.hotel.service.GuestData;
import gr.uoi.cse.hotel.service.GuestService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import java.util.List;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(GuestController.class)
public class GuestControllerTest {

    @Autowired
    MockMvc mvc;

    @MockBean
    GuestService guestService;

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
        verify(guestService).createGuest(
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
        verify(guestService).createGuest(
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
        verify(guestService).updateGuest(3L,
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
        verify(guestService).updateGuest(3L,
                new GuestData("Nikos", "Papas", "nikos@example.com", null, "Greece", null, false), "reception", true);
    }

    @Test void guestPagesShowGuests() throws Exception {
        Guest guest = new Guest("Nikos", "Papas", "nikos@example.com", null, "Greece", null);
        when(guestService.allGuests()).thenReturn(List.of(guest));
        when(guestService.getGuest(3L)).thenReturn(guest);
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
