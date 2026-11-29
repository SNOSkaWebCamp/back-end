package ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import ru.only_for_fans_of_jensen_huang.equipment_rental_marketplace.service.VerificationEmailService;

import java.util.concurrent.atomic.AtomicInteger;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.HttpHeaders.RETRY_AFTER;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
        "app.mail.from=no-reply@example.com"
})
class EquipmentRentalMarketplaceApplicationTests {

    private static final String PASSWORD = "StrongPass1!";
    private static final AtomicInteger CLIENTS = new AtomicInteger();

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    @MockitoBean
    VerificationEmailService verificationEmailService;

    private String clientIp;

    @BeforeEach
    void assignSeparateClientIp() {
        clientIp = "192.0.2." + CLIENTS.incrementAndGet();
    }

    @Test
    void confirmedUserCanLogInAndReadProfile() throws Exception {
        String email = "auth-flow@example.com";
        register("Auth-Flow@Example.com", "RENTER").andExpect(status().isCreated());
        String token = sentToken(email);

        login(email, "WrongPass1!").andExpect(status().isUnauthorized());
        login(email, PASSWORD).andExpect(status().isForbidden());
        confirm(token).andExpect(status().isNoContent());
        confirm(token).andExpect(status().isBadRequest());

        String response = login("AUTH-FLOW@example.com", PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isString())
                .andReturn().getResponse().getContentAsString();
        String accessToken = JsonPath.read(response, "$.accessToken");

        mvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/me").header(AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.role").value("renter"))
                .andExpect(jsonPath("$.emailVerified").value(true));
    }

    @Test
    void duplicateEmailWithDifferentCaseReturnsConflict() throws Exception {
        String email = "auth-duplicate@example.com";
        register(email, "OWNER").andExpect(status().isCreated());
        register("Auth-Duplicate@Example.com", "OWNER").andExpect(status().isConflict());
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
        register(email, "RENTER").andExpect(status().isCreated());
        jdbc.update("UPDATE users SET verification_token_expires_at = now() - interval '1 hour' WHERE email = ?",
                email);

        confirm(sentToken(email)).andExpect(status().isBadRequest());
        login(email, PASSWORD).andExpect(status().isForbidden());
    }

    @Test
    void failedRegistrationCanBeRetried() throws Exception {
        String email = "auth-mail-retry@example.com";
        doThrow(new MailSendException("SMTP unavailable")).doNothing()
                .when(verificationEmailService).sendVerificationEmail(eq(email), anyString());

        register(email, "RENTER").andExpect(status().isServiceUnavailable());
        register(email, "RENTER").andExpect(status().isCreated());
    }

    @Test
    void failedResendPreservesPreviousConfirmationLink() throws Exception {
        String email = "auth-resend@example.com";
        register(email, "RENTER").andExpect(status().isCreated());
        String originalToken = sentToken(email);
        doThrow(new MailSendException("SMTP unavailable"))
                .when(verificationEmailService).sendVerificationEmail(eq(email), anyString());

        mvc.perform(post("/api/auth/resend-verification")
                        .contentType(APPLICATION_JSON)
                        .content("""
                                {"email":"Auth-Resend@Example.com"}
                                """))
                .andExpect(status().isServiceUnavailable());
        confirm(originalToken).andExpect(status().isNoContent());
    }

    @Test
    void sixthRegistrationFromSameIpReturnsRetryAfter() throws Exception {
        String email = "auth-rate@example.com";
        register(email, "RENTER").andExpect(status().isCreated());
        for (int attempt = 0; attempt < 4; attempt++) {
            register(email, "RENTER").andExpect(status().isConflict());
        }
        register("auth-rate-next@example.com", "RENTER")
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists(RETRY_AFTER));
        verify(verificationEmailService).sendVerificationEmail(eq(email), anyString());
    }

    private ResultActions register(String email, String role) throws Exception {
        return mvc.perform(post("/api/auth/register")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(APPLICATION_JSON)
                .content("""
                        {"name":"Test User","email":"%s","password":"%s","role":"%s"}
                        """.formatted(email, PASSWORD, role)));
    }

    private ResultActions login(String email, String password) throws Exception {
        return mvc.perform(post("/api/auth/login")
                .contentType(APPLICATION_JSON)
                .content("""
                        {"email":"%s","password":"%s"}
                        """.formatted(email, password)));
    }

    private ResultActions confirm(String token) throws Exception {
        return mvc.perform(get("/api/auth/verify-email").param("token", token));
    }

    private String sentToken(String email) {
        var token = ArgumentCaptor.forClass(String.class);
        verify(verificationEmailService).sendVerificationEmail(eq(email), token.capture());
        return token.getValue();
    }

}
