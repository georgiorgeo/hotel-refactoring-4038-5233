package gr.uoi.cse.hotel.service;

import gr.uoi.cse.hotel.model.HotelEvent;
import gr.uoi.cse.hotel.repository.EventRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

@Service
@Transactional
public class NotificationService {

    private final EventRepository events;
    private final List<String> outbox = new CopyOnWriteArrayList<>();

    public NotificationService(EventRepository events) {
        this.events = events;
    }

    public void logEvent(String entityType, Long entityId, String action, String actor, String details, LocalDateTime occurredAt) {
        events.save(new HotelEvent(entityType, entityId, action, actor, details, occurredAt));
    }

    public void sendEmail(String to, String subject, String body) {
        outbox.add("TO=" + to + "|SUBJECT=" + subject + "|BODY=" + body);
    }

    public List<HotelEvent> events() {
        return events.findTop100ByOrderByOccurredAtDesc();

    }

    public List<String> outbox() {
        return List.copyOf(outbox);

    }

    public void clearOutbox() {
        outbox.clear();

    }
}
