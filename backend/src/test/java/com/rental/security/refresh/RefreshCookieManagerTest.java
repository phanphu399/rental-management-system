package com.rental.security.refresh;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import java.time.Duration;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import com.rental.security.config.RefreshCookieProperties;

class RefreshCookieManagerTest {

    private RefreshCookieManager manager(String name, boolean secure) {
        RefreshCookieProperties props = new RefreshCookieProperties();
        props.setName(name);
        props.setSecure(secure);
        props.setPath("/api/v1/auth");
        props.setMaxAge(Duration.ofDays(30));
        props.validate();
        return new RefreshCookieManager(props);
    }

    @Test
    void productionCookieUsesSecureHttpOnlySameSiteStrictFlags() {
        String cookie = manager("__Secure-refresh_token", true).createCookie("raw-token", 1L).toString();

        assertThat(cookie)
                .startsWith("__Secure-refresh_token_1=raw-token")
                .contains("HttpOnly")
                .contains("Secure")
                .contains("SameSite=Strict")
                .contains("Path=/api/v1/auth")
                .contains("Max-Age=2592000");
    }

    @Test
    void securePrefixRequiresSecureFlag() {
        assertThatThrownBy(() -> manager("__Secure-refresh_token", false))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void clearCookieExpiresImmediately() {
        String cookie = manager("refresh_token", false).clearCookie(1L).toString();

        assertThat(cookie).contains("Max-Age=0").contains("HttpOnly").contains("SameSite=Strict");
    }

    @Test
    void readCookieExtractsRefreshToken() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("other", "x"), new Cookie("refresh_token_1", "raw"));

        assertThat(manager("refresh_token", false).readCookie(request, 1L)).isEqualTo("raw");
    }

    @Test
    void readCookieReturnsNullWhenAbsent() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setCookies(new Cookie("other", "x"));

        assertThat(manager("refresh_token", false).readCookie(request, 1L)).isNull();
    }
}
