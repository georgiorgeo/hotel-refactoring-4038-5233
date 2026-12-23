package gr.uoi.cse.hotel.service;

import gr.uoi.cse.hotel.model.Guest;
import gr.uoi.cse.hotel.repository.GuestRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import static gr.uoi.cse.hotel.service.InputValidation.*;

@Service
@Transactional
public class GuestService {

    private final GuestRepository guests;
    private final NotificationService notifications;

    public GuestService(GuestRepository guests, NotificationService notifications) {
        this.guests = guests;
        this.notifications = notifications;
    }

    public Guest getGuest(Long id) {
        return guests.findById(id).orElseThrow(() -> new IllegalArgumentException("Guest not found"));

    }

    public Guest createGuest(GuestData guestData, String actor, boolean sendWelcome) {

        throwIfInvalid(guestInputErrors(guestData, null));

        Guest g = new Guest(guestData.firstName().trim(), guestData.lastName().trim(), guestData.email().trim().toLowerCase(), clean(guestData.phone()), guestData.country().trim(),
                clean(guestData.documentNumber()));
        g.setVip(guestData.vip());
        g = guests.save(g);
        notifications.logEvent("GUEST", g.getId(), "CREATED", actor, "email=" + g.getEmail() + ", vip=" +
                guestData.vip(), LocalDateTime.now());
        if (sendWelcome)
            notifications.sendEmail(g.getEmail(), "Welcome", "Welcome " + g.getFirstName());
        return g;

    }

    public Guest updateGuest(Long id,
                             GuestData guestData, String actor, boolean sendNotice) {
        Guest g = getGuest(id);

        throwIfInvalid(guestInputErrors(guestData, id));

        String changes = g.getEmail() + "->" + guestData.email();
        g.setFirstName(guestData.firstName().trim());
        g.setLastName(guestData.lastName().trim());
        g.setEmail(guestData.email().trim().toLowerCase());
        g.setPhone(clean(guestData.phone()));
        g.setCountry(guestData.country().trim());
        g.setDocumentNumber(clean(guestData.documentNumber()));
        g.setVip(guestData.vip());
        guests.save(g);
        notifications.logEvent("GUEST", id, "UPDATED", actor, changes, LocalDateTime.now());
        if (sendNotice)
            notifications.sendEmail(g.getEmail(), "Profile updated", "Your guest profile was updated");
        return g;

    }

    private List<String> guestInputErrors(GuestData data, Long excludeId) {
        List<String> errors = new ArrayList<>();
        if (data.firstName() == null || data.firstName().trim().length() < 2)
            errors.add("First name must contain at least 2 characters");
        if (data.lastName() == null || data.lastName().trim().length() < 2)
            errors.add("Last name must contain at least 2 characters");
        if (data.email() == null || !data.email().matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$"))
            errors.add("Valid email is required");
        if (data.email() != null && guests.findByEmailIgnoreCase(data.email().trim())
                .filter(x -> excludeId == null || !excludeId.equals(x.getId())).isPresent())
            errors.add("Email already registered");
        if (data.phone() != null && !data.phone().isBlank() && !data.phone().matches("[+0-9 ()-]{7,25}"))
            errors.add("Invalid phone");
        if (data.country() == null || data.country().isBlank())
            errors.add("Country is required");

        return errors;
    }

    public List<Guest> allGuests() {
        return guests.findAllByOrderByLastNameAscFirstNameAsc();
    }
}
