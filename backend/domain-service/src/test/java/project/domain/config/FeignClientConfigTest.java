package project.domain.config;

import feign.RequestTemplate;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import project.domain.filter.RequestLoggingFilter;

import static org.assertj.core.api.Assertions.assertThat;

class FeignClientConfigTest {

    @AfterEach
    void clearRequestContext() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void forwardsAuthorizationAndRequestIdWithoutForwardingCookies() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer access-token");
        request.addHeader(RequestLoggingFilter.REQUEST_ID_HEADER, "request-123");
        request.addHeader(HttpHeaders.COOKIE, "domain_refresh=must-not-leak");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        RequestTemplate template = new RequestTemplate();

        new FeignClientConfig().requestContextInterceptor().apply(template);

        assertThat(template.headers().get(HttpHeaders.AUTHORIZATION))
                .containsExactly("Bearer access-token");
        assertThat(template.headers().get(RequestLoggingFilter.REQUEST_ID_HEADER))
                .containsExactly("request-123");
        assertThat(template.headers()).doesNotContainKey(HttpHeaders.COOKIE);
    }
}
