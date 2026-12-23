package gr.uoi.cse.hotel.service;

import gr.uoi.cse.hotel.model.Guest;
import gr.uoi.cse.hotel.model.HotelEvent;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

public class GuestServiceTest extends ServiceTestBase {

    @Test
    void reportsAllInvalidGuestFieldsInOrderOnCreate() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> guestService.createGuest(new GuestData(" A ", null, null, "abc", " ", null, false), "anna", false));
        assertEquals("First name must contain at least 2 characters; Last name must contain at least 2 characters; "
                + "Valid email is required; Invalid phone; Country is required", e.getMessage());
    }

    @Test
    void createsGuestWithoutPhone() {
        assertDoesNotThrow(() -> guestService.createGuest(
                new GuestData("Nikos", "Papas", "nikos@example.com", null, "Greece", null, false), "anna", false));
    }

    @Test
    void rejectsEmailAlreadyRegisteredOnCreate() {
        when(guests.findByEmailIgnoreCase("maria@example.com")).thenReturn(Optional.of(guest));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> guestService.createGuest(
                        new GuestData("Nikos", "Papas", "maria@example.com", null, "Greece", null, false), "anna", false));
        assertEquals("Email already registered", e.getMessage());
    }

    @Test
    void allowsGuestToKeepOwnEmailOnUpdate() {
        Guest same = mock(Guest.class);
        when(same.getId()).thenReturn(1L);
        when(guests.findByEmailIgnoreCase("maria@example.com")).thenReturn(Optional.of(same));
        assertDoesNotThrow(() -> guestService.updateGuest(1L,
                new GuestData("Maria", "Doe", "maria@example.com", "", "Greece", null, false), "anna", false));
    }

    @Test
    void rejectsEmailOfAnotherGuestOnUpdate() {
        Guest other = mock(Guest.class);
        when(other.getId()).thenReturn(7L);
        when(guests.findByEmailIgnoreCase("maria@example.com")).thenReturn(Optional.of(other));
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> guestService.updateGuest(1L,
                        new GuestData("Maria", "Doe", "maria@example.com", null, "Greece", null, false), "anna", false));
        assertEquals("Email already registered", e.getMessage());
    }

    @Test
    void logsGuestCreationAndSendsWelcome() {
        Guest saved = mock(Guest.class);
        when(saved.getId()).thenReturn(9L);
        when(saved.getEmail()).thenReturn("nikos@example.com");
        when(saved.getFirstName()).thenReturn("Nikos");
        when(guests.save(any())).thenReturn(saved);
        guestService.createGuest(
                new GuestData("Nikos", "Papas", "nikos@example.com", null, "Greece", null, true), "anna", true);
        ArgumentCaptor<HotelEvent> event = ArgumentCaptor.forClass(HotelEvent.class);
        verify(events).save(event.capture());
        assertEquals("GUEST", event.getValue().getEntityType());
        assertEquals(9L, event.getValue().getEntityId());
        assertEquals("CREATED", event.getValue().getAction());
        assertEquals("anna", event.getValue().getActor());
        assertEquals("email=nikos@example.com, vip=true", event.getValue().getDetails());
        assertNotNull(event.getValue().getOccurredAt());
        assertEquals(List.of("TO=nikos@example.com|SUBJECT=Welcome|BODY=Welcome Nikos"), notifications.outbox());
    }

    @Test
    void logsGuestUpdateAndSendsNotice() {
        guestService.updateGuest(1L,
                new GuestData("Maria", "Doe", "Maria.New@Example.com", null, "Greece", null, false), "anna", true);
        ArgumentCaptor<HotelEvent> event = ArgumentCaptor.forClass(HotelEvent.class);
        verify(events).save(event.capture());
        assertEquals("GUEST", event.getValue().getEntityType());
        assertEquals(1L, event.getValue().getEntityId());
        assertEquals("UPDATED", event.getValue().getAction());
        assertEquals("anna", event.getValue().getActor());
        assertEquals("maria@example.com->Maria.New@Example.com", event.getValue().getDetails());
        assertNotNull(event.getValue().getOccurredAt());
        assertEquals(List.of("TO=maria.new@example.com|SUBJECT=Profile updated|BODY=Your guest profile was updated"), notifications.outbox());
    }
}
