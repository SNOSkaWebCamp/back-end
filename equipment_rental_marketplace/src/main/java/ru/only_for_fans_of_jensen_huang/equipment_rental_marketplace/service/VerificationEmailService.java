package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
public class VerificationEmailService {

    private final JavaMailSender mailSender;
    private final String from;
    private final String verificationUrl;

    public VerificationEmailService(
            JavaMailSender mailSender,
            @Value("${app.mail.from}") String from,
            @Value("${app.cors.frontend-origin}") String frontendOrigin) {
        this.mailSender = mailSender;
        this.from = from;
        this.verificationUrl = frontendOrigin + "/verify-email";
    }

    public void sendVerificationEmail(String email, String code) {
        mailSender.send(message -> {
            MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
            helper.setFrom(from);
            helper.setTo(email);
            helper.setSubject("Подтвердите адрес почты");
            helper.setText("Код подтверждения почты: " + code + "\n\n"
                    + "Введите код на странице: " + verificationUrl + "\n\nКод действует 10 минут.");
        });
    }
}
