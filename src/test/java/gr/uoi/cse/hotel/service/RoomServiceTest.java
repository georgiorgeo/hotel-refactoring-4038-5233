package gr.uoi.cse.hotel.service;

import gr.uoi.cse.hotel.model.HotelEvent;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;

public class RoomServiceTest extends ServiceTestBase {

    @Test
    void marksRoomCleanAndLogsIt() {
        room.setClean(false);
        roomService.markRoomClean(1L, true, "eleni");
        assertTrue(room.isClean());
        ArgumentCaptor<HotelEvent> event = ArgumentCaptor.forClass(HotelEvent.class);
        verify(events).save(event.capture());
        assertEquals("ROOM", event.getValue().getEntityType());
        assertEquals(1L, event.getValue().getEntityId());
        assertEquals("CLEANED", event.getValue().getAction());
        assertEquals("eleni", event.getValue().getActor());
        assertEquals("room=102", event.getValue().getDetails());
        assertNotNull(event.getValue().getOccurredAt());
    }
}
