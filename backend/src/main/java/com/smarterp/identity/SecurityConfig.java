package com.smarterp.identity;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.smarterp.common.Result;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;

import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import java.io.IOException;
import java.security.NoSuchAlgorithmException;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {
    @Bean
    BCryptPasswordEncoder passwords() {
        return new BCryptPasswordEncoder();
    }

    // Local single-instance server: restart invalidates outstanding tokens.
    @Bean
    SecretKey signingKey() throws NoSuchAlgorithmException {
        return KeyGenerator.getInstance("HmacSHA256").generateKey();
    }

    @Bean
    JwtEncoder encoder(SecretKey key) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }

    @Bean
    JwtDecoder decoder(SecretKey key) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(key).build();
        decoder.setJwtValidator(JwtValidators.createDefaultWithIssuer("smart-erp"));
        return decoder;
    }

    @Bean
    SecurityFilterChain security(HttpSecurity http, AccountMapper accounts, ObjectMapper json) throws Exception {
        return http.csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(r -> r
                        .requestMatchers(HttpMethod.POST, "/api/auth/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/", "/index.html", "/erp.css", "/erp.js", "/grid.js",
                                "/actuator/health", "/hello", "/welcome",
                                "/author", "/version", "/calculate", "/product/{id}", "/purchase/calculate").permitAll()
                        .requestMatchers("/api/users").hasAuthority("user:manage")
                        .anyRequest().authenticated())
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((req, res, ex) -> reject(json, res, 401))
                        .accessDeniedHandler((req, res, ex) -> reject(json, res, 403)))
                .oauth2ResourceServer(o -> o
                        .authenticationEntryPoint((req, res, ex) -> reject(json, res, 401))
                        .accessDeniedHandler((req, res, ex) -> reject(json, res, 403))
                        .jwt(j -> j.jwtAuthenticationConverter(jwt -> {
                            Account account = accounts.selectById(Long.valueOf(jwt.getSubject()));
                            if (account == null || !account.passwordVersion.toString().equals(jwt.getClaimAsString("pv")))
                                throw new org.springframework.security.oauth2.server.resource.InvalidBearerTokenException("Invalid session");
                            var permissions = accounts.permissions(account.roleCode).stream()
                                    .map(SimpleGrantedAuthority::new).toList();
                            return new JwtAuthenticationToken(jwt, permissions);
                        })))
                .build();
    }

    private void reject(ObjectMapper json, HttpServletResponse res, int code) throws IOException {
        res.setStatus(code);
        res.setContentType("application/json;charset=UTF-8");
        if (code == 401) res.setHeader("WWW-Authenticate", "Bearer");
        json.writeValue(res.getOutputStream(), Result.error(code, code == 401 ? "请先登录或重新登录" : "权限不足"));
    }
}
