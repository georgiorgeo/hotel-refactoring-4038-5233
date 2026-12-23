package gr.uoi.cse.hotel.web;

import gr.uoi.cse.hotel.service.GuestService;
import gr.uoi.cse.hotel.service.NotificationService;
import gr.uoi.cse.hotel.service.ReservationSearchService;
import gr.uoi.cse.hotel.service.RoomService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class OperationsController {

    private final ReservationSearchService reservationSearch;
    private final RoomService roomService;
    private final GuestService guestService;
    private final NotificationService notifications;

    public OperationsController(ReservationSearchService reservationSearch, RoomService roomService,
                               GuestService guestService, NotificationService notifications) {

        this.reservationSearch = reservationSearch;
        this.roomService = roomService;
        this.guestService = guestService;
        this.notifications = notifications;
    }

    @GetMapping("/")
    public String dashboard(Model m) {
        m.addAttribute("reservations", reservationSearch.allReservations());
        m.addAttribute("rooms", roomService.allRooms());
        m.addAttribute("guests", guestService.allGuests());
        return "dashboard";

    }

    @PostMapping("/rooms/{id}/clean")
    public String clean(@PathVariable Long id, @RequestParam(defaultValue = "false") boolean inspected,
                        @RequestParam(defaultValue = "housekeeping") String employee, RedirectAttributes f) {
        try {
            roomService.markRoomClean(id, inspected, employee);
            f.addFlashAttribute("message", "Room marked clean");

        } catch (RuntimeException e) {
            f.addFlashAttribute("error", e.getMessage());

        }
        return "redirect:/";

    }

    @GetMapping("/events")
    public String events(Model m) {
        m.addAttribute("events", notifications.events());
        return "events";

    }

    @GetMapping("/outbox")
    public String outbox(Model m) {
        m.addAttribute("messages", notifications.outbox());
        return "outbox";

    }

    @PostMapping("/outbox/clear")
    public String clear() {
        notifications.clearOutbox();
        return "redirect:/outbox";

    }
}
