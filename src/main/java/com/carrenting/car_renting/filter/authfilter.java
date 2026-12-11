package com.carrenting.car_renting.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Component
public class authfilter extends OncePerRequestFilter {

    public static final String SESSION_USER_ID = "AUTH_USER_ID";
    public static final String SESSION_USER_EMAIL = "AUTH_USER_EMAIL";
    public static final String SESSION_USER_ROLE = "AUTH_USER_ROLE";

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        String method = request.getMethod();

        if (path.equals("/api/auth/login") || path.equals("/api/auth/logout") || path.equals("/api/auth/register")) {
            return true;
        }
        // Allow public renter registration
        if (path.equals("/api/renters") && "POST".equalsIgnoreCase(method)) {
            return true;
        }
        // Allow public contact submission and newsletter subscription
        if ("POST".equalsIgnoreCase(method)
                && (path.equals("/api/contact") || path.equals("/api/subscribers"))) {
            return true;
        }
        // Allow public read for cars (including car reviews) and active discounts/coupons
        if ("GET".equalsIgnoreCase(method)) {
            if (path.equals("/api/cars") || path.startsWith("/api/cars/")) {
                return true;
            }
            if ((path.equals("/api/discounts") || path.startsWith("/api/discounts/")
                    || path.equals("/api/coupons") || path.startsWith("/api/coupons/"))
                    && !path.equals("/api/discounts/all") && !path.equals("/api/coupons/all")) {
                return true;
            }
        }
        return !path.startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        HttpSession session = request.getSession(false);
        if (session == null || session.getAttribute(SESSION_USER_ID) == null) {
            SecurityContextHolder.clearContext();
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"Unauthorized. Please login first.\"}");
            return;
        }

        String email = (String) session.getAttribute(SESSION_USER_EMAIL);
        String role = (String) session.getAttribute(SESSION_USER_ROLE);

        List<SimpleGrantedAuthority> authorities = new ArrayList<>();
        if (role != null && !role.isBlank()) {
            authorities.add(new SimpleGrantedAuthority("ROLE_" + role));
        }

        UsernamePasswordAuthenticationToken authentication = new UsernamePasswordAuthenticationToken(
                email,
                null,
                authorities
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);

        filterChain.doFilter(request, response);
    }
}
