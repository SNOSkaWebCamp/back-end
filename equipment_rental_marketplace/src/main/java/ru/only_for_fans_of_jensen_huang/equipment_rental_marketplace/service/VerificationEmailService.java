package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;
import org.springframework.web.util.UriComponentsBuilder;

@Service
public class VerificationEmailService {

    private final JavaMailSender mailSender;
    private final String from;
    private final String verificationUrl;

    public VerificationEmailService(
            JavaMailSender mailSender,
            @Value("${app.mail.from}") String from,
            @Value("${app.auth.verification-url}") String verificationUrl) {
        this.mailSender = mailSender;
        this.from = from;
        this.verificationUrl = verificationUrl;
    }

    public void sendVerificationEmail(String email, String token) {
        String link = UriComponentsBuilder.fromUriString(verificationUrl)
                .fragment("token={token}")
                .encode()
                .buildAndExpand(token)
                .toUriString();

        String html = """
                <!doctype html>
                <html lang="ru">
                <body style="font-family:Arial,sans-serif;color:#172033">
                  <p>Здравствуйте!</p>
                  <p>Подтвердите адрес почты для аккаунта на маркетплейсе аренды оборудования и задайте пароль для входа.</p>
                  <p><a href="%s" style="display:inline-block;padding:12px 18px;
                    background:#1d4ed8;color:#fff;border-radius:6px;text-decoration:none">
                    Подтвердить почту
                  </a></p>
                  <p>Ссылка действует 24 часа.</p>
                  <p>Если вы не регистрировались, просто проигнорируйте это письмо.</p>
                </body>
                </html>
                """.formatted(HtmlUtils.htmlEscape(link));

        mailSender.send(message -> {
            MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
            helper.setFrom(from);
            helper.setTo(email);
            helper.setSubject("Подтвердите адрес почты");
            helper.setText(html, true);
        });
    }
}