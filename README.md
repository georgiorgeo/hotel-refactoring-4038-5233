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

The original application had almost all of its code in two classes, `HotelManager` (669 lines) and `HotelController` (332 lines). We found ten code smells and fixed them in this order:

- **Long Method** (CS-01 to CS-03): `createReservation`, `updateReservation` and `cancelReservation` were split into small methods
- **Duplicate Code** (CS-04 to CS-06): pricing, validation, events and emails are each written once
- **Long Parameter List** (CS-07, CS-08): request records for the services and form objects for the controllers
- **Large Class** (CS-09, CS-10): `HotelManager` was split into services and `HotelController` into controllers

### Services

- `ReservationService`: creates, updates, cancels and quotes reservations
- `ReservationSearchService`: finds and filters reservations
- `PricingService`: prices and cancellation fees
- `PaymentService`: payments and refunds
- `StayService`: check-in and check-out
- `GuestService`: guest profiles
- `RoomService`: rooms and cleaning
- `ReportService`: management report
- `NotificationService`: event log and email outbox

### Controllers

- `ReservationController`: reservations, quotes, check-in, check-out and payments
- `GuestController`: guests
- `ReportController`: report page and export
- `OperationsController`: dashboard, room cleaning, events and outbox

The first commit (*Baseline: legacy hotel reservation application*) keeps the original code for comparison.
## Tech

- Java 17, Spring Boot 3.3
- Spring Web, Thymeleaf, Spring Data JPA
- H2 in-memory database with demo data
- JUnit 5, Mockito and MockMvc (95 tests)

## Run

```bash
mvn spring-boot:run
```

Then open http://localhost:8080.

Run the tests:

```bash
mvn test
```
