package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class VerificationEmailService {
    private static final Logger log =
            LoggerFactory.getLogger(VerificationEmailService.class);

    public void sendVerificationEmail(String email, String verificationUrl) {
        log.info("Заглушка: вызвана отправка письма подтверждения");
    }
}