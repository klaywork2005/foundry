package com.foundry.backend.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@Profile("monitoring")
class MetricsSecurityConfig {

    @Bean
    @Order(1)
    SecurityFilterChain metrics(HttpSecurity http, PasswordEncoder encoder,
            @Value("${foundry.monitoring.password}") String password) throws Exception {
        if (password.isBlank()) {
            throw new IllegalStateException("FOUNDRY_METRICS_PASSWORD must be set");
        }
        // A separate manager keeps the scrape account out of Foundry's login flow.
        var scraper = User.withUsername("prometheus")
                .password(encoder.encode(password)).roles("METRICS").build();
        var provider = new DaoAuthenticationProvider(new InMemoryUserDetailsManager(scraper));
        provider.setPasswordEncoder(encoder);

        return http.securityMatcher("/actuator/prometheus")
                .authenticationManager(new ProviderManager(provider))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.anyRequest().hasRole("METRICS"))
                .httpBasic(Customizer.withDefaults())
                .build();
    }
}
