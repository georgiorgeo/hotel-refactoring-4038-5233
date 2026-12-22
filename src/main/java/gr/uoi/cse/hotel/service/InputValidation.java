package gr.uoi.cse.hotel.service;

import java.util.List;

final class InputValidation {

    private InputValidation() {
    }

    static void throwIfInvalid(List<String> errors) {
        if (!errors.isEmpty())
            throw new IllegalArgumentException(String.join("; ", errors));
    }

    static String clean(String s) {
        return s == null || s.isBlank() ? null : s.trim();

    }

}
