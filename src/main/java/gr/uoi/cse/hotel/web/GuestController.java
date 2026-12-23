package gr.uoi.cse.hotel.web;

import gr.uoi.cse.hotel.service.GuestService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class GuestController {

    private final GuestService guestService;

   public GuestController(GuestService guestService) {
       this.guestService = guestService;
   }

    @GetMapping("/guests")
    public String guests(Model m) {
        m.addAttribute("guests", guestService.allGuests());
        return "guests";

    }

    @GetMapping("/guests/new")
    public String newGuest() {
        return "guest-form";

    }

    @GetMapping("/guests/{id}/edit")
    public String editGuest(@PathVariable Long id, Model m) {
        m.addAttribute("guest", guestService.getGuest(id));
        return "guest-form";

    }

    @PostMapping("/guests")
    public String createGuest(GuestForm form, RedirectAttributes f) {
        try {
            guestService.createGuest(form.toData(), form.getActor(), form.isSendWelcome());
            f.addFlashAttribute("message", "Guest created");
            return "redirect:/guests";

        } catch (RuntimeException e) {
            f.addFlashAttribute("error", e.getMessage());
            return "redirect:/guests/new";

        }

    }

    @PostMapping("/guests/{id}")
    public String updateGuest(@PathVariable Long id, GuestForm form, RedirectAttributes f) {
        try {
            guestService.updateGuest(id, form.toData(), form.getActor(), form.isSendNotice());
            f.addFlashAttribute("message", "Guest updated");
            return "redirect:/guests";

        } catch (RuntimeException e) {
            f.addFlashAttribute("error", e.getMessage());
            return "redirect:/guests/" + id + "/edit";

        }
    }
}
