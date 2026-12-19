package com.example.foodiehub.config;

import java.io.IOException;

import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.session.NullAuthenticatedSessionStrategy;
import org.springframework.security.web.context.NullSecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration configuration) throws Exception {

        return configuration.getAuthenticationManager();
    }

    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter> jwtFilterRegistration(
            JwtAuthenticationFilter filter) {
        FilterRegistrationBean<JwtAuthenticationFilter> registration =
                new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthenticationFilter jwtAuthenticationFilter) throws Exception {

        http

            // CSRF protection for browser forms; skip CsrfAuthenticationStrategy since JWT auth is stateless per request
            .csrf(csrf -> csrf
                .csrfTokenRepository(csrfTokenRepository())
                .sessionAuthenticationStrategy(new NullAuthenticatedSessionStrategy())
                .ignoringRequestMatchers("/api/**")
            )

            // Never persist Authentication in HttpSession; JWT is the single source of truth
            .securityContext(sc -> sc
                .securityContextRepository(new NullSecurityContextRepository())
            )

            // Session created only when needed (e.g. flash messages), never for auth state.
            // NullAuthenticatedSessionStrategy prevents SessionManagementFilter from rotating/clearing
            // XSRF-TOKEN on every stateless JWT request.
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                .sessionAuthenticationStrategy(new NullAuthenticatedSessionStrategy())
            )

            .authorizeHttpRequests(auth -> auth

                // Public frontend pages
                .requestMatchers(
                    "/",
                    "/login",
                    "/register",
                    "/error",
                    "/favicon.ico"
                ).permitAll()

                // Static resources
                .requestMatchers(
                    "/css/**",
                    "/images/**"
                ).permitAll()

                // Restaurant pages require a login or registration
                .requestMatchers(
                    "/restaurants",
                    "/restaurants/**"
                ).authenticated()

                // ADMIN FRONTEND
                .requestMatchers("/admin/**")
                    .hasRole("ADMIN")

                // OWNER FRONTEND
                .requestMatchers("/owner/**")
                    .hasAnyRole("RESTAURANT_OWNER", "ADMIN")

                // Customer-only frontend ordering pages
                .requestMatchers(
                    "/cart/**",
                    "/checkout/**",
                    "/my-orders",
                    "/orders/**"
                ).hasRole("CUSTOMER")

                // Public APIs
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/users",
                    "/api/auth/login",
                    "/api/chatbot/**",
                    "/api/whatsapp/webhook",
                    "/api/payments/webhook"
                ).permitAll()

                .requestMatchers(
                    HttpMethod.GET,
                    "/api/whatsapp/webhook"
                ).permitAll()

                .requestMatchers(
                    HttpMethod.GET,
                    "/api/restaurants/**",
                    "/api/foods/**"
                ).authenticated()

                // User profile
                .requestMatchers(
                    "/api/users/profile"
                ).authenticated()

                // Admin APIs
                .requestMatchers("/api/admin/**")
                    .hasRole("ADMIN")

                // User role management
                .requestMatchers(
                    HttpMethod.PUT,
                    "/api/users/*/role"
                ).hasRole("ADMIN")

                // User management
                .requestMatchers(
                    HttpMethod.GET,
                    "/api/users/**"
                ).hasRole("ADMIN")

                .requestMatchers(
                    HttpMethod.DELETE,
                    "/api/users/**"
                ).hasRole("ADMIN")

                // Restaurant and food management
                .requestMatchers(
                    HttpMethod.POST,
                    "/api/restaurants/**",
                    "/api/foods/**"
                ).hasAnyRole("RESTAURANT_OWNER", "ADMIN")

                .requestMatchers(
                    HttpMethod.PUT,
                    "/api/restaurants/**",
                    "/api/foods/**"
                ).hasAnyRole("RESTAURANT_OWNER", "ADMIN")

                .requestMatchers(
                    HttpMethod.DELETE,
                    "/api/restaurants/**",
                    "/api/foods/**"
                ).hasAnyRole("RESTAURANT_OWNER", "ADMIN")

                // Cart APIs - CUSTOMER and ADMIN
                .requestMatchers("/api/cart/**")
                    .hasAnyRole("CUSTOMER", "ADMIN")

                // Payment APIs - CUSTOMER and ADMIN
                .requestMatchers("/api/payments/**")
                    .hasAnyRole("CUSTOMER", "ADMIN")

                // Order status management & owner order listing
                .requestMatchers(HttpMethod.GET, "/api/orders/owner")
                    .hasAnyRole("RESTAURANT_OWNER", "ADMIN")

                .requestMatchers("/api/orders/*/status")
                    .hasAnyRole("RESTAURANT_OWNER", "ADMIN")

                // Customer order APIs - CUSTOMER and ADMIN
                .requestMatchers("/api/orders/**")
                    .hasAnyRole("CUSTOMER", "ADMIN")

                // All remaining requests require authentication
                .anyRequest().authenticated()
            )

            .exceptionHandling(exceptions -> exceptions
                .authenticationEntryPoint((request, response, exception) -> {
                    String uri = request.getRequestURI();
                    if (uri.startsWith("/api/") || uri.startsWith("/checkout/payment/")) {
                        response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_UNAUTHORIZED);
                        response.setContentType("application/json");
                        response.getWriter().write("{\"error\":\"Authentication is required. Please sign in again.\"}");
                    } else {
                        response.sendRedirect("/login?required=true");
                    }
                })
                .accessDeniedHandler((request, response, exception) -> {
                    String uri = request.getRequestURI();
                    if (uri.startsWith("/api/") || uri.startsWith("/checkout/payment/")) {
                        response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_FORBIDDEN);
                        response.setContentType("application/json");
                        response.getWriter().write("{\"error\":\"Session expired or access denied. Please refresh the page and try again.\"}");
                    } else if (exception instanceof CsrfException && "/login".equals(uri)) {
                        response.sendRedirect("/login?expired=true");
                    } else {
                        response.sendRedirect("/restaurants?error=forbidden");
                    }
                })
            )

            // Configure logout to clear JWT cookie, session, and security context
            .logout(logout -> logout
                .logoutUrl("/logout")
                .deleteCookies("FOODIEHUB_TOKEN", "JSESSIONID")
                .invalidateHttpSession(true)
                .clearAuthentication(true)
                .logoutSuccessUrl("/login?logout=true")
                .permitAll()
            )

            // Disable default authentication mechanisms
            .httpBasic(basic -> basic.disable())

            .formLogin(form -> form.disable())

            // Ensure CSRF cookie is written before response headers commit
            .addFilterAfter(
                new CsrfCookieFilter(),
                CsrfFilter.class
            )

            // JWT authentication filter
            .addFilterBefore(
                jwtAuthenticationFilter,
                UsernamePasswordAuthenticationFilter.class
            );

        return http.build();
    }

    private CookieCsrfTokenRepository csrfTokenRepository() {
        CookieCsrfTokenRepository repository = new CookieCsrfTokenRepository();
        repository.setCookiePath("/");
        return repository;
    }

    /**
     * Eagerly resolves the deferred CSRF token on HTML/page requests so the
     * XSRF-TOKEN cookie is attached before large Thymeleaf views flush, while
     * skipping static assets/API requests so parallel sub-resource fetches never
     * overwrite an active CSRF cookie.
     */
    private static final class CsrfCookieFilter extends OncePerRequestFilter {
        @Override
        protected boolean shouldNotFilter(HttpServletRequest request) {
            String path = request.getRequestURI();
            return path.startsWith("/css/")
                    || path.startsWith("/images/")
                    || path.startsWith("/api/")
                    || "/favicon.ico".equals(path)
                    || "/error".equals(path);
        }

        @Override
        protected void doFilterInternal(
                HttpServletRequest request,
                HttpServletResponse response,
                FilterChain filterChain) throws ServletException, IOException {
            CsrfToken csrfToken = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
            if (csrfToken != null) {
                csrfToken.getToken();
            }
            filterChain.doFilter(request, response);
        }
    }
}







