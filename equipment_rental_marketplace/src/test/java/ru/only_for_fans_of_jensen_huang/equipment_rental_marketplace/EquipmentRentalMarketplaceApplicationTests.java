package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service.JwtService;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service.VerificationEmailService;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.http.HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS;
import static org.springframework.http.HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN;
import static org.springframework.http.HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS;
import static org.springframework.http.HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpHeaders.ORIGIN;
import static org.springframework.http.HttpHeaders.RETRY_AFTER;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Import(TestcontainersConfiguration.class)
@AutoConfigureMockMvc
@SpringBootTest(properties = {
        "JWT_SECRET=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "spring.mail.host=localhost",
        "spring.mail.username=test",
        "spring.mail.password=test",
        "app.mail.from=no-reply@example.com",
        "app.cors.frontend-origin=https://equipment.example"
})
class EquipmentRentalMarketplaceApplicationTests {

    private static final String PASSWORD = "StrongPass1!";
    private static final AtomicInteger CLIENTS = new AtomicInteger();

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    JwtService jwtService;

    @Autowired
    JavaMailSender mailSender;

    @MockitoBean
    VerificationEmailService verificationEmailService;

    private String clientIp;

    @BeforeEach
    void assignSeparateClientIp() {
        clientIp = "192.0.2." + CLIENTS.incrementAndGet();
    }

    @Test
    void allowsStatusUpdatesFromConfiguredFrontend() throws Exception {
        mvc.perform(options("/api/orders/{id}/status", UUID.randomUUID())
                        .header(ORIGIN, "https://equipment.example")
                        .header(ACCESS_CONTROL_REQUEST_METHOD, "PATCH")
                        .header(ACCESS_CONTROL_REQUEST_HEADERS, "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string(ACCESS_CONTROL_ALLOW_ORIGIN, "https://equipment.example"))
                .andExpect(header().string(ACCESS_CONTROL_ALLOW_METHODS, containsString("PATCH")));
    }

    @Test
    void ownerCanApproveOrderFromConfiguredFrontend() throws Exception {
        Long owner = jdbc.queryForObject("""
                INSERT INTO users (name, email, password_hash, role, is_email_verified)
                VALUES ('Owner', 'approve-owner@example.com', 'unused', 'owner', true)
                RETURNING id
                """, Long.class);
        Long renter = jdbc.queryForObject("""
                INSERT INTO users (name, email, password_hash, role, is_email_verified)
                VALUES ('Renter', 'approve-renter@example.com', 'unused', 'renter', true)
                RETURNING id
                """, Long.class);
        UUID equipmentId = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO equipment (id, user_id, title, description, price_per_day,
                                       category, image_url, status, created_at)
                VALUES (?, ?, 'Projector', 'Example', 100, 'STAGE_PROJECTION', '', 'ACTIVE', now())
                """, equipmentId, owner);

        LocalDate start = LocalDate.now().plusDays(1);
        String order = mvc.perform(post("/api/orders")
                        .header(AUTHORIZATION, "Bearer " + jwtService.issueToken(renter.toString()))
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"equipmentId":"%s","startDate":"%s","endDate":"%s"}
                                """.formatted(equipmentId, start, start.plusDays(2))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String orderId = JsonPath.read(order, "$.id");
        String ownerToken = jwtService.issueToken(owner.toString());

        mvc.perform(patch("/api/orders/{id}/status", orderId)
                        .header(ORIGIN, "https://equipment.example")
                        .header(AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"status":"AWAITING_DEPOSIT"}
                                """))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/orders/my").header(AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("AWAITING_DEPOSIT"));
    }

    @Test
    void smtpSettingsBindToDottedMailPropertyKeys() {
        assertThat(mailSender).isInstanceOfSatisfying(JavaMailSenderImpl.class, sender ->
                assertThat(sender.getJavaMailProperties())
                        .containsEntry("mail.smtp.auth", "true")
                        .containsEntry("mail.smtp.starttls.enable", "true")
                        .containsEntry("mail.smtp.starttls.required", "true")
                        .containsEntry("mail.smtp.connectiontimeout", "5000")
                        .containsEntry("mail.smtp.timeout", "5000")
                        .containsEntry("mail.smtp.writetimeout", "5000"));
    }

    @Test
    void confirmedUserCanLogInAndReadProfile() throws Exception {
        String email = "auth-flow@example.com";
        String verificationToken = verificationToken(register("Auth-Flow@Example.com", "RENTER")
                .andExpect(status().isAccepted()));
        String code = sentCode(email);
        assertThat(code).matches("[0-9]{8}");

        login(email, "WrongPass1!").andExpect(status().isUnauthorized());
        assertThat(verificationToken(login(email, PASSWORD).andExpect(status().isForbidden())))
                .isEqualTo(verificationToken);
        mvc.perform(get("/api/auth/verify-email").param("code", code))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/verify-email").contentType(APPLICATION_JSON)
                        .content("""
                                {"code":"%s"}
                                """.formatted(code)))
                .andExpect(status().isBadRequest());
        confirm("other-address@example.com", code, verificationToken).andExpect(status().isBadRequest());
        String response = confirm("AUTH-FLOW@example.com", code, verificationToken)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString())
                .andReturn().getResponse().getContentAsString();
        String accessToken = JsonPath.read(response, "$.accessToken");
        confirm(email, code, verificationToken).andExpect(status().isBadRequest());
        login(email, PASSWORD).andExpect(status().isOk());

        mvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").header(AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("renter"))
                .andExpect(jsonPath("$.emailVerified").value(true));
    }

    @Test
    void duplicateEmailWithDifferentCaseReturnsSameResponse() throws Exception {
        String email = "auth-duplicate@example.com";
        String first = verificationToken(register(email, "OWNER").andExpect(status().isAccepted()));
        String duplicate = verificationToken(register("Auth-Duplicate@Example.com", "RENTER")
                .andExpect(status().isAccepted()));
        assertThat(duplicate).matches("[0-9a-f]{64}").isNotEqualTo(first);
        confirm(email, sentCode(email), duplicate).andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("SELECT role::text FROM users WHERE email = ?", String.class, email))
                .isEqualTo("owner");
        verify(verificationEmailService).sendVerificationEmail(eq(email), anyString());
    }

    @Test
    void registrationRejectsUnknownRole() throws Exception {
        register("auth-role@example.com", "UNKNOWN").andExpect(status().isBadRequest());
        verifyNoInteractions(verificationEmailService);
    }

    @Test
    void expiredConfirmationIsRejected() throws Exception {
        String email = "auth-expired@example.com";
        String verificationToken = verificationToken(register(email, "RENTER").andExpect(status().isAccepted()));
        jdbc.update("UPDATE users SET verification_token_expires_at = now() - interval '1 hour' WHERE email = ?",
                email);

        confirm(email, sentCode(email), verificationToken).andExpect(status().isBadRequest());
        login(email, PASSWORD).andExpect(status().isForbidden());
    }

    @Test
    void expiredRegistrationCanBeRestartedAndVerifiedWithNewCredentials() throws Exception {
        String email = "auth-restart@example.com";
        String previousSession = verificationToken(register(email, "OWNER").andExpect(status().isAccepted()));
        jdbc.update("UPDATE users SET verification_token_expires_at = now() - interval '1 hour' WHERE email = ?",
                email);

        resend(email, previousSession).andExpect(status().isAccepted());
        verify(verificationEmailService).sendVerificationEmail(eq(email), anyString());

        String newPassword = "FreshPass2!";
        String session = verificationToken(register(email, "RENTER", newPassword).andExpect(status().isAccepted()));
        var codes = ArgumentCaptor.forClass(String.class);
        verify(verificationEmailService, times(2)).sendVerificationEmail(eq(email), codes.capture());

        assertThat(session).isNotEqualTo(previousSession);
        confirm(email, codes.getValue(), session).andExpect(status().isOk());
        login(email, newPassword).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT role::text FROM users WHERE email = ?", String.class, email))
                .isEqualTo("renter");
    }

    @Test
    void resendingDuringRegistrationPreservesItsDeadline() throws Exception {
        String email = "auth-resend-deadline@example.com";
        String session = verificationToken(register(email, "RENTER").andExpect(status().isAccepted()));
        String deadlineQuery = "SELECT verification_token_expires_at FROM users WHERE email = ?";
        OffsetDateTime deadline = jdbc.queryForObject(deadlineQuery, OffsetDateTime.class, email);

        resend(email, session).andExpect(status().isAccepted());

        assertThat(jdbc.queryForObject(deadlineQuery, OffsetDateTime.class, email)).isEqualTo(deadline);
        var codes = ArgumentCaptor.forClass(String.class);
        verify(verificationEmailService, times(2)).sendVerificationEmail(eq(email), codes.capture());
        confirm(email, codes.getValue(), session).andExpect(status().isOk());
    }

    @Test
    void failedRegistrationCanBeRetried() throws Exception {
        String email = "auth-mail-retry@example.com";
        doThrow(new MailSendException("SMTP unavailable")).doNothing()
                .when(verificationEmailService).sendVerificationEmail(eq(email), anyString());

        register(email, "RENTER").andExpect(status().isServiceUnavailable());
        register(email, "RENTER").andExpect(status().isAccepted());
    }

    @Test
    void failedResendPreservesPreviousConfirmationCode() throws Exception {
        String email = "auth-resend@example.com";
        String verificationToken = verificationToken(register(email, "RENTER").andExpect(status().isAccepted()));
        String originalCode = sentCode(email);
        doThrow(new MailSendException("SMTP unavailable"))
                .when(verificationEmailService).sendVerificationEmail(eq(email), anyString());

        resend("Auth-Resend@Example.com", verificationToken).andExpect(status().isServiceUnavailable());
        confirm(email, originalCode, verificationToken).andExpect(status().isOk());
    }

    @Test
    void sixthRegistrationFromSameIpReturnsRetryAfter() throws Exception {
        String email = "auth-rate@example.com";
        register(email, "RENTER").andExpect(status().isAccepted());
        for (int attempt = 0; attempt < 4; attempt++) {
            register(email, "RENTER").andExpect(status().isAccepted());
        }
        register("auth-rate-next@example.com", "RENTER")
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(RETRY_AFTER));
        verify(verificationEmailService).sendVerificationEmail(eq(email), anyString());
    }

    @Test
    void ownerCanUpdateAndDeactivateEquipment() throws Exception {
        String email = "equipment-owner@example.com";
        String verificationToken = verificationToken(register(email, "OWNER").andExpect(status().isAccepted()));
        String response = confirm(email, sentCode(email), verificationToken).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String accessToken = JsonPath.read(response, "$.accessToken");

        UUID id = UUID.randomUUID();
        String path = "/api/equipment/" + id;
        String imageUrl = "/uploads/equipment/example.png";
        jdbc.update("""
                INSERT INTO equipment (id, user_id, title, description, price_per_day,
                                       category, image_url, status, created_at)
                SELECT ?, id, 'Old title', 'Old description', 20,
                       'LIGHTING', ?, 'ACTIVE', now()
                FROM users WHERE email = ?
                """, id, imageUrl, email);

        mvc.perform(multipart(HttpMethod.PUT, path)
                        .header(AUTHORIZATION, "Bearer " + accessToken)
                        .param("title", "New title")
                        .param("description", "New description")
                        .param("pricePerDay", "50.25")
                        .param("category", "STAGE_PROJECTION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.imageUrl").value(imageUrl));
        mvc.perform(get(path))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("New title"))
                .andExpect(jsonPath("$.pricePerDay").value(50.25));

        mvc.perform(delete(path).header(AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isNoContent());
        mvc.perform(get(path)).andExpect(status().isNotFound());
        mvc.perform(get("/api/equipment/my").header(AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    private ResultActions register(String email, String role) throws Exception {
        return register(email, role, PASSWORD);
    }

    private ResultActions register(String email, String role, String password) throws Exception {
        return mvc.perform(post("/api/auth/register")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(APPLICATION_JSON)
                .content("""
                        {"name":"Test User","email":"%s","password":"%s","role":"%s"}
                        """.formatted(email, password, role)));
    }

    private ResultActions resend(String email, String verificationToken) throws Exception {
        return mvc.perform(post("/api/auth/resend-verification")
                .contentType(APPLICATION_JSON)
                .content("""
                        {"email":"%s","verificationToken":"%s"}
                        """.formatted(email, verificationToken)));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login")
                .contentType(APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"%s"}
                        """.formatted(email, password)));
    }

    private String verificationToken(ResultActions result) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.verificationToken");
    }

    private ResultActions confirm(String email, String code, String verificationToken) throws Exception {
        return mvc.perform(post("/api/auth/verify-email")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(APPLICATION_JSON)
                .content("""
                        {"email":"%s","code":"%s","verificationToken":"%s"}
                        """.formatted(email, code, verificationToken)));
    }

    private String sentCode(String email) {
        var code = ArgumentCaptor.forClass(String.class);
        verify(verificationEmailService).sendVerificationEmail(eq(email), code.capture());
        return code.getValue();
    }

}
