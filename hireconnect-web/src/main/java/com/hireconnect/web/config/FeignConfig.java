package com.hireconnect.web.config;

import com.hireconnect.web.security.WebUserPrincipal;
import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;

@Configuration
public class FeignConfig {

    @Bean
    public RequestInterceptor authTokenRelayInterceptor() {
        return template -> {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

            if (authentication == null || !(authentication.getPrincipal() instanceof WebUserPrincipal principal)) {
                return;
            }

            if (StringUtils.hasText(principal.getAccessToken())) {
                template.header("Authorization", "Bearer " + principal.getAccessToken());
            }
        };
    }
}
