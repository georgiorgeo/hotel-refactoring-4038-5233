package gr.uoi.cse.hotel.service;

import gr.uoi.cse.hotel.model.Room;
import gr.uoi.cse.hotel.repository.RoomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;

@Service
@Transactional
public class RoomService {

    private final RoomRepository rooms;
    private final NotificationService notifications;

    public RoomService(RoomRepository rooms, NotificationService notifications) {
        this.rooms = rooms;
        this.notifications = notifications;
    }

    public void markRoomClean(Long id, boolean inspected, String employee) {

        Room r = getRoom(id);

        if (!inspected)
            throw new IllegalArgumentException("Room inspection is required");
        r.setClean(true);
        rooms.save(r);
        notifications.logEvent("ROOM", id, "CLEANED", employee, "room=" + r.getNumber(), LocalDateTime.now());
    }

    public Room getRoom(Long id) {
        return rooms.findById(id).orElseThrow(() -> new IllegalArgumentException("Room not found"));
    }

    public List<Room> allRooms() {
        return rooms.findAll();

    }

    public List<Room> activeRooms() {
        return rooms.findByActiveTrueOrderByNumber();

    }
}
