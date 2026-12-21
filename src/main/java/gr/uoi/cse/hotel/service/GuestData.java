package gr.uoi.cse.hotel.service;

public record GuestData(String firstName, String lastName, String email, String phone,
                        String country, String documentNumber, boolean vip) {
}
