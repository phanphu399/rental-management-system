package com.rental.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import java.util.stream.Collectors;
import jakarta.servlet.http.Cookie;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import com.rental.AbstractIntegrationTest;
import com.rental.security.jwt.JwtService;
import com.rental.user.application.AuthService;
import com.rental.user.domain.Role;
import com.rental.user.domain.User;

/**
 * Guards the "no passwords / tokens / secrets in logs" requirement by capturing
 * all log output during sensitive operations and asserting nothing sensitive is
 * emitted.
 */
@AutoConfigureMockMvc
@Transactional
class LogSanitizationTest extends AbstractIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    AuthService authService;

    @Autowired
    JwtService jwtService;

    @Autowired
    ObjectMapper objectMapper;

    private ListAppender<ILoggingEvent> captureLogs() {
        Logger root = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
        ListAppender<ILoggingEvent> appender = new ListAppender<>();
        appender.start();
        root.addAppender(appender);
        return appender;
    }

    private String logs(ListAppender<ILoggingEvent> appender) {
        return appender.list.stream().map(ILoggingEvent::getFormattedMessage).collect(Collectors.joining("\n"));
    }

    @Test
    void sensitiveValuesNeverAppearInLogs() throws Exception {
        String password = "SuperSecretPass1";
        User landlord = authService.createUser("landlord@example.com", password, Role.LANDLORD, null);
        String accessToken = jwtService.issueAccessToken(landlord.getId(), landlord.getRole());

        ListAppender<ILoggingEvent> appender = captureLogs();
        String refreshToken = null;
        String csrf = null;
        try {
            mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"landlord@example.com\",\"password\":\"WrongPass1\"}"))
                    .andExpect(status().isUnauthorized());

            mockMvc.perform(post("/api/v1/tenants")
                            .header("Authorization", "Bearer " + accessToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"fullName\":\"Nguyen Van D\",\"createUser\":"
                                    + "{\"email\":\"tenant@example.com\",\"password\":\"" + password + "\"}}"))
                    .andExpect(status().isOk());

            MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"email\":\"landlord@example.com\",\"password\":\"" + password + "\"}"))
                    .andExpect(status().isOk())
                    .andReturn();
            Long uid = objectMapper.readTree(login.getResponse().getContentAsString()).get("user").get("id").asLong();
            String cookieName = "refresh_token_" + uid;
            refreshToken = login.getResponse().getCookie(cookieName).getValue();

            mockMvc.perform(get("/api/v1/auth/csrf"))
                    .andExpect(status().isOk());
            csrf = objectMapper.readTree(
                            mockMvc.perform(get("/api/v1/auth/csrf"))
                                    .andExpect(status().isOk())
                                    .andReturn().getResponse().getContentAsString())
                    .get("token").asText();

            mockMvc.perform(post("/api/v1/auth/logout")
                            .header("X-User-Id", String.valueOf(uid))
                            .cookie(new Cookie(cookieName, refreshToken), new Cookie("XSRF-TOKEN", csrf))
                            .header("X-XSRF-TOKEN", csrf))
                    .andExpect(status().isNoContent());
        } finally {
            ((Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME)).detachAppender(appender);
        }

        String captured = logs(appender);
        assertThat(captured).doesNotContain(password);
        assertThat(captured).doesNotContain("WrongPass1");
        assertThat(captured).doesNotContain(accessToken);
        assertThat(captured).doesNotContain(refreshToken);
        assertThat(captured).doesNotContain(csrf);
    }
}
