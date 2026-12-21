package tn.fixigo.apigateway.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;

import java.util.*;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .csrf(csrf -> csrf.disable())
            .cors(Customizer.withDefaults())
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers("/actuator/**", "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**", "/*/v3/api-docs").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/offers/**", "/api/categories/**", "/api/professionals/**", "/api/reviews/**").permitAll()
                // Admin-only endpoints
                .requestMatchers(HttpMethod.GET, "/api/payments/stats").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/payments/*/refunds").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/professionals/*/approve").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/complaints/*/status").hasRole("ADMIN")
                // Artisan & Admin endpoints
                .requestMatchers(HttpMethod.POST, "/api/offers/**", "/api/slots/**").hasAnyRole("ARTISAN", "ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/offers/**").hasAnyRole("ARTISAN", "ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/offers/**", "/api/slots/**").hasAnyRole("ARTISAN", "ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/bookings/*/accept", "/api/bookings/*/complete").hasAnyRole("ARTISAN", "ADMIN")
                // All other API endpoints require valid JWT (CLIENT, ARTISAN, or ADMIN)
                .requestMatchers("/api/**").authenticated()
                .anyRequest().permitAll()
            )
            .oauth2ResourceServer(oauth -> oauth
                .jwt(jwt -> jwt.jwtAuthenticationConverter(keycloakJwtConverter()))
            );
        return http.build();
    }

    @Bean
    public JwtAuthenticationConverter keycloakJwtConverter() {
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(jwt -> {
            List<GrantedAuthority> authorities = new ArrayList<>();
            Map<String, Object> realmAccess = jwt.getClaim("realm_access");
            if (realmAccess != null && realmAccess.get("roles") instanceof Collection<?> roles) {
                for (Object r : roles) {
                    authorities.add(new SimpleGrantedAuthority("ROLE_" + r.toString().toUpperCase()));
                }
            }
            return authorities;
        });
        return converter;
    }
}
