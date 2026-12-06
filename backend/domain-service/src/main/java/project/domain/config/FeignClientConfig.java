package project.domain.config;

import feign.Logger;
import feign.RequestInterceptor;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import project.domain.filter.RequestLoggingFilter;

import java.util.Locale;

@Configuration
@EnableFeignClients(basePackages = "project.domain.client")
public class FeignClientConfig {

    @Bean
    public Logger.Level feignLoggerLevel(@Value("${feign.logging-level:BASIC}") String level) {
        return Logger.Level.valueOf(level.trim().toUpperCase(Locale.ROOT));
    }

    @Bean
    public RequestInterceptor requestContextInterceptor() {
        return template -> {
            ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder
                    .getRequestAttributes();
            if (attributes != null) {
                HttpServletRequest request = attributes.getRequest();
                copyHeader(request, HttpHeaders.AUTHORIZATION, template);
                copyHeader(request, RequestLoggingFilter.REQUEST_ID_HEADER, template);
            } else {
                String requestId = MDC.get(RequestLoggingFilter.REQUEST_ID_MDC_KEY);
                if (requestId != null) {
                    template.header(RequestLoggingFilter.REQUEST_ID_HEADER, requestId);
                }
            }
        };
    }

    private void copyHeader(HttpServletRequest request, String name, feign.RequestTemplate template) {
        String value = request.getHeader(name);
        if (value != null && !value.isBlank()) {
            template.header(name, value);
        }
    }
}
