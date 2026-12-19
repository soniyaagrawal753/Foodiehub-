package com.example.foodiehub.config;

import java.io.IOException;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import com.example.foodiehub.service.CustomerUserDetailsService;
import com.example.foodiehub.service.JwtService;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    @Autowired
    private JwtService jwtService;

    @Autowired
    private CustomerUserDetailsService userDetailsService;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        String token = null;

        boolean isApiRequest = request.getRequestURI().startsWith("/api/");
        boolean browserChatbot = request.getRequestURI().startsWith("/api/chatbot");

        // REST API requests use the Authorization header.
        // The concierge is called from the browser, so it may also use the auth cookie.
        if (isApiRequest) {
            String authHeader = request.getHeader("Authorization");
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                token = authHeader.substring(7);
            } else if (browserChatbot) {
                token = readAuthCookie(request);
            }
        } else {
            token = readAuthCookie(request);
        }

        if (token != null && !token.isBlank()) {

            try {

                String email = jwtService.extractUsername(token);

                if (email != null) {

                    UserDetails userDetails =
                            userDetailsService.loadUserByUsername(email);

                    if (jwtService.isTokenValid(token, userDetails.getUsername())) {

                        UsernamePasswordAuthenticationToken authentication =
                                new UsernamePasswordAuthenticationToken(
                                        userDetails,
                                        null,
                                        userDetails.getAuthorities()
                                );

                        authentication.setDetails(
                                new WebAuthenticationDetailsSource()
                                        .buildDetails(request)
                        );

                        SecurityContextHolder.getContext()
                                .setAuthentication(authentication);

                    } else {
                        SecurityContextHolder.clearContext();
                        if (!isApiRequest) {
                            expireAuthCookie(request, response);
                        }
                    }
                }

            } catch (RuntimeException ex) {
                SecurityContextHolder.clearContext();
                if (!isApiRequest) {
                    expireAuthCookie(request, response);
                }
            }
        }

        filterChain.doFilter(request, response);
    }

    private String readAuthCookie(HttpServletRequest request) {
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie cookie : cookies) {
            if ("FOODIEHUB_TOKEN".equals(cookie.getName())) {
                return cookie.getValue();
            }
        }
        return null;
    }

    private void expireAuthCookie(
            HttpServletRequest request,
            HttpServletResponse response) {
        Cookie expired = new Cookie("FOODIEHUB_TOKEN", "");
        expired.setHttpOnly(true);
        expired.setSecure(request.isSecure());
        expired.setPath("/");
        expired.setMaxAge(0);
        expired.setAttribute("SameSite", "Lax");
        response.addCookie(expired);
    }
}




