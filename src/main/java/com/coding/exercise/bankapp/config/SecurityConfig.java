package com.coding.exercise.bankapp.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 *
 * Spring security denied access to h2-console.
 * This configuration will resolve 403 forbidden error when accessing h2-console.
 *
 * Migrated to the Spring Security 6 component-based model: {@code WebSecurityConfigurerAdapter}
 * was removed, so security is now expressed as a {@link SecurityFilterChain} bean using the
 * lambda DSL. Behavior is preserved from the previous configuration: {@code /} and
 * {@code /h2-console/**} are permitted, CSRF is disabled, and frame options are disabled so the
 * H2 console renders in its frame. No {@code anyRequest} rule is declared (matching the original
 * adapter), so all other paths — including the springdoc/swagger endpoints — remain accessible.
 *
 * @author sbathina
 *
 */
@Configuration
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity httpSecurity) throws Exception {
        httpSecurity
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers("/").permitAll()
                        .requestMatchers("/h2-console/**").permitAll())
                .csrf(csrf -> csrf.disable())
                .headers(headers -> headers.frameOptions(frameOptions -> frameOptions.disable()));

        return httpSecurity.build();
    }
}
