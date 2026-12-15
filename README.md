# Hotel Reservation System: Refactoring

Team project for the Software Development II course (Ανάπτυξη Λογισμικού ΙΙ), Department of Computer Science & Engineering, University of Ioannina.

**Team:** Georgios Georgiadis (4038), Lefteris Iosifidis (5233)

## Goal

Start from a working but messy legacy hotel-reservation application and improve its design **without changing its behaviour**. The work follows a test-first refactoring loop:

1. Write tests that pin down the current behaviour.
2. Apply one small refactoring.
3. Re-run the tests.

The commit history shows each step.

## What was refactored

The main target was `HotelManager.createReservation`, a long method that did everything. It was split into focused methods, each covered by tests first:

- `validateReservationInput`: input field validation
- `findReservableRoom`: guest and room checks, now reusing `getGuest`
- `ensureRoomAvailable`: availability check
- `calculatePrice` + `PriceBreakdown`: pricing logic in its own value object
- `buildReservation`: building the reservation (stored fields, deposit)
- `logEvent` / `sendEmail`: side effects (event log, confirmation email)

The first commit (*Baseline: legacy hotel reservation application*) keeps the original code for comparison.

## Tech

- Java 17, Spring Boot 3.3
- Spring Web, Thymeleaf, Spring Data JPA
- H2 in-memory database with demo data
- JUnit 5 (`HotelManagerTest`)

## Run

```bash
mvn spring-boot:run
```

Then open http://localhost:8080.

Run the tests:

```bash
mvn test
```
