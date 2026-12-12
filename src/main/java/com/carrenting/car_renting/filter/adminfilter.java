package com.carrenting.car_renting.filter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class adminfilter extends OncePerRequestFilter {

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        String method = request.getMethod();

        if (path.equals("/api/users/me") || path.startsWith("/api/users/me/")) {
            return true;
        }

        // User car reviews (/api/cars/{id}/reviews) are handled in reviewcontroller for authenticated users
        boolean isCarReviewPath = path.matches("^/api/cars/[^/]+/reviews/?$");

        boolean isAdminRoute = path.startsWith("/api/admins")
                || path.equals("/api/admin/drivers")
                || path.startsWith("/api/admin/drivers/")
                || path.equals("/api/owners")
                || path.startsWith("/api/owners/")
                || path.startsWith("/api/users")
                || (path.startsWith("/api/licenses/") && path.endsWith("/verify"))
                || (path.equals("/api/renters") && "GET".equalsIgnoreCase(method))
                || (((path.equals("/api/cars") || path.startsWith("/api/cars/")) && !isCarReviewPath)
                    && !"GET".equalsIgnoreCase(method))
                || (path.equals("/api/bookings") && "GET".equalsIgnoreCase(method))
                || (path.startsWith("/api/bookings/") && path.endsWith("/status") && "PATCH".equalsIgnoreCase(method))
                || (path.startsWith("/api/bookings/") && "DELETE".equalsIgnoreCase(method))
                || ((path.equals("/api/discounts/all") || path.equals("/api/coupons/all")) && "GET".equalsIgnoreCase(method))
                || ((path.equals("/api/discounts") || path.equals("/api/coupons")) && "POST".equalsIgnoreCase(method))
                || ((path.startsWith("/api/discounts/") || path.startsWith("/api/coupons/"))
                    && ("PUT".equalsIgnoreCase(method) || "DELETE".equalsIgnoreCase(method)));
        return !isAdminRoute;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        HttpSession session = request.getSession(false);
        String role = session != null ? (String) session.getAttribute(authfilter.SESSION_USER_ROLE) : null;

        if (!"ADMIN".equals(role)) {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":\"Forbidden. Admin access required.\"}");
            return;
        }

        filterChain.doFilter(request, response);
    }
}
