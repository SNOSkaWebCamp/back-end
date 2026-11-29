package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service;

import java.util.Locale;

final class EmailAddress {

    private EmailAddress() {
    }

    static String normalize(String email) {
        return email.toLowerCase(Locale.ROOT);
    }
}
