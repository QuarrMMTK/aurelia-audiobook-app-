package com.yourapp.audiobook.config;

import com.yourapp.audiobook.auth.JwtAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final boolean h2ConsoleEnabled;

    public SecurityConfig(
            JwtAuthenticationFilter jwtAuthenticationFilter,
            @Value("${spring.h2.console.enabled:false}") boolean h2ConsoleEnabled
    ) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.h2ConsoleEnabled = h2ConsoleEnabled;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, authException) ->
                                writeError(response, HttpServletResponse.SC_UNAUTHORIZED, "Authentication required"))
                        .accessDeniedHandler((request, response, accessDeniedException) ->
                                writeError(response, HttpServletResponse.SC_FORBIDDEN, "Access denied"))
                )
                .authorizeHttpRequests(auth -> {
                    auth.requestMatchers("/api/v1/auth/login", "/api/v1/auth/register").permitAll();
                    auth.requestMatchers("/actuator/health", "/actuator/info").permitAll();
                    auth.requestMatchers(HttpMethod.GET, "/api/v1/books", "/api/v1/books/**").permitAll();
                    auth.requestMatchers(HttpMethod.GET, "/api/v1/series", "/api/v1/series/**").permitAll();
                    auth.requestMatchers(HttpMethod.GET, "/api/v1/covers/**").permitAll();
                    auth.requestMatchers(HttpMethod.GET, "/api/v1/avatars/**").permitAll();
                    auth.requestMatchers(HttpMethod.GET, "/api/v1/subscriptions/packages").permitAll();
                    if (h2ConsoleEnabled) {
                        auth.requestMatchers("/h2-console/**").permitAll();
                        auth.requestMatchers("/api/v1/storage/dev-upload/**").permitAll();
                    }
                    auth.requestMatchers("/api/v1/studio/**").hasAnyRole("UPLOADER", "SUPER_ADMIN");
                    auth.requestMatchers("/api/v1/storage/presign-upload").hasAnyRole("UPLOADER", "SUPER_ADMIN");
                    auth.requestMatchers(HttpMethod.POST, "/api/v1/storage/books/*/cover").hasAnyRole("UPLOADER", "SUPER_ADMIN");
                    auth.requestMatchers(HttpMethod.POST, "/api/v1/moderation/reports").authenticated();
                    auth.requestMatchers("/api/v1/moderation/**").hasAnyRole("MODERATOR", "SUPER_ADMIN");
                    auth.requestMatchers("/api/v1/audit/**").hasRole("SUPER_ADMIN");
                    auth.requestMatchers("/api/v1/subscriptions/grants/**", "/api/v1/subscriptions/reports/**")
                            .hasRole("SUPER_ADMIN");
                    auth.anyRequest().authenticated();
                })
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        if (h2ConsoleEnabled) {
            http.headers(headers -> headers.frameOptions(HeadersConfigurer.FrameOptionsConfig::sameOrigin));
        }

        return http.build();
    }

    private void writeError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        String body = "{\"success\":false,\"message\":\"" + escapeJson(message)
                + "\",\"data\":null,\"timestamp\":\"" + Instant.now() + "\"}";
        response.getWriter().write(body);
    }

    private String escapeJson(String input) {
        return input.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
