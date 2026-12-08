package com.vidzai.procurement.config;

import com.vidzai.procurement.security.JwtAuthFilter;
import com.vidzai.procurement.security.JwtService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Role-based access control (Module 5). Rules are checked top to bottom, the first match wins.
 * Only /api/** is protected. The web pages (html/css/js) and Swagger are open.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();   // one-way hashing for passwords
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtService jwtService) throws Exception {
        http
            .csrf(csrf -> csrf.disable())   // we use tokens, not cookies
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/api/auth/login").permitAll()

                // suppliers: only Manager / Admin can approve or block
                .requestMatchers(HttpMethod.PUT, "/api/suppliers/*/status").hasAnyRole("MANAGER", "ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/suppliers/*/rating").hasAnyRole("MANAGER", "ADMIN", "FINANCE")

                // master data: only Admin can add
                .requestMatchers(HttpMethod.POST, "/api/departments", "/api/categories").hasRole("ADMIN")

                // purchase orders: everybody can look, only Finance / Admin can change
                .requestMatchers(HttpMethod.GET, "/api/purchase-orders/ready").hasAnyRole("FINANCE", "ADMIN")
                .requestMatchers(HttpMethod.GET, "/api/purchase-orders", "/api/purchase-orders/*").authenticated()
                .requestMatchers("/api/purchase-orders/**").hasAnyRole("FINANCE", "ADMIN")

                // reports and audit trail
                .requestMatchers("/api/reports/**").hasAnyRole("MANAGER", "FINANCE", "ADMIN")
                .requestMatchers("/api/audit-logs").hasRole("ADMIN")

                // everything else under /api just needs a valid login
                .requestMatchers("/api/**").authenticated()

                // static pages, swagger
                .anyRequest().permitAll())
            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, e) -> {
                    response.setStatus(401);
                    response.setContentType("application/json");
                    response.getWriter().write("{\"message\":\"Please sign in\"}");
                })
                .accessDeniedHandler((request, response, e) -> {
                    response.setStatus(403);
                    response.setContentType("application/json");
                    response.getWriter().write("{\"message\":\"You are not allowed to do this\"}");
                }))
            .addFilterBefore(new JwtAuthFilter(jwtService), UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}
