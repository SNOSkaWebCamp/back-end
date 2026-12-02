package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessagePreparator;

import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

class VerificationEmailServiceTests {

    @Test
    void verificationEmailUsesConfiguredPublicOrigin() throws Exception {
        var mailSender = mock(JavaMailSender.class);
        var service = new VerificationEmailService(mailSender, "sender@example.com",
                "https://beri-na-prazdnik.cloudpub.ru");

        service.sendVerificationEmail("recipient@example.com", "12345678");

        var preparator = ArgumentCaptor.forClass(MimeMessagePreparator.class);
        verify(mailSender).send(preparator.capture());
        var message = new MimeMessage(Session.getInstance(new Properties()));
        preparator.getValue().prepare(message);

        assertThat((String) message.getContent())
                .contains("12345678", "https://beri-na-prazdnik.cloudpub.ru/verify-email")
                .doesNotContain("localhost");
    }
}
