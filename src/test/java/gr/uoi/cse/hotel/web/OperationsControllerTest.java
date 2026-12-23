package gr.uoi.cse.hotel.web;


import gr.uoi.cse.hotel.model.*;
import gr.uoi.cse.hotel.service.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(OperationsController.class)
public class OperationsControllerTest {

    @Autowired
    MockMvc mvc;

    @MockBean
    ReservationSearchService reservationSearch;
    @MockBean
    RoomService roomService;
    @MockBean
    GuestService guestService;
    @MockBean
    NotificationService notifications;

    @Test
    void dashboardShowsReservationsRoomsAndGuests() throws Exception {
        Room room = new Room("102", RoomType.DOUBLE, 2, new BigDecimal("100"));
        Guest guest = new Guest("Nikos", "Papas", "nikos@example.com", null, "Greece", null);
        when(reservationSearch.allReservations()).thenReturn(List.of());
        when(roomService.allRooms()).thenReturn(List.of(room));
        when(guestService.allGuests()).thenReturn(List.of(guest));
        mvc.perform(get("/"))
                .andExpect(view().name("dashboard"))
                .andExpect(model().attribute("reservations", List.of()))
                .andExpect(model().attribute("rooms", List.of(room)))
                .andExpect(model().attribute("guests", List.of(guest)));
    }

    @Test
    void cleanPassesValuesAndDefaultsToService() throws Exception {
        mvc.perform(post("/rooms/4/clean")
                        .param("inspected", "true")
                        .param("employee", "eleni"))
                .andExpect(redirectedUrl("/"))
                .andExpect(flash().attribute("message", "Room marked clean"));
        verify(roomService).markRoomClean(4L, true, "eleni");
        mvc.perform(post("/rooms/4/clean"))
                .andExpect(redirectedUrl("/"));
        verify(roomService).markRoomClean(4L, false, "housekeeping");
    }

    @Test
    void eventsAndOutboxPagesShowTheirData() throws Exception {
        HotelEvent event = new HotelEvent("ROOM", 4L, "CLEANED", "eleni", "room=102",
                LocalDateTime.of(2027, 3, 1, 10, 0));
        when(notifications.events()).thenReturn(List.of(event));
        when(notifications.outbox()).thenReturn(List.of("TO=nikos@example.com"));
        mvc.perform(get("/events"))
                .andExpect(view().name("events"))
                .andExpect(model().attribute("events", List.of(event)));
        mvc.perform(get("/outbox"))
                .andExpect(view().name("outbox"))
                .andExpect(model().attribute("messages", List.of("TO=nikos@example.com")));
        mvc.perform(post("/outbox/clear"))
                .andExpect(redirectedUrl("/outbox"));
        verify(notifications).clearOutbox();
    }
}
