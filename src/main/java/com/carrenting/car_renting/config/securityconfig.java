package com.carrenting.car_renting.config;

import com.carrenting.car_renting.filter.adminfilter;
import com.carrenting.car_renting.filter.authfilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
public class securityconfig {

    private final authfilter authFilter;
    private final adminfilter adminFilter;

    public securityconfig(authfilter authFilter, adminfilter adminFilter) {
        this.authFilter = authFilter;
        this.adminFilter = adminFilter;
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        // Auth & public registration/onboarding
                        .requestMatchers("/api/auth/login", "/api/auth/logout", "/api/auth/register", "/api/auth/me").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/renters").permitAll()

                        // Public contact & newsletter subscription (API layer)
                        .requestMatchers(HttpMethod.POST, "/api/contact").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/subscribers").permitAll()

                        // Cars & reviews: public read; review submission requires authenticated user
                        // Placed BEFORE POST /api/cars/** (ADMIN) so user reviews are not blocked as 403
                        .requestMatchers(HttpMethod.GET, "/api/cars", "/api/cars/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/cars/*/reviews").authenticated()

                        // Discounts / coupons
                        .requestMatchers(HttpMethod.GET, "/api/discounts", "/api/coupons").permitAll()
                        .requestMatchers("/api/discounts/all", "/api/coupons/all").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/discounts/*", "/api/coupons/*").permitAll()

                        // Chủ xe: quản lý xe và đơn của chính mình
                        .requestMatchers("/api/owner/**").hasRole("OWNER")

                        // Authenticated current user profile
                        .requestMatchers("/api/users/me", "/api/users/me/**").authenticated()

                        // Admin-only routes (cars write, bookings management, discounts write, drivers, owners, admins, users, licenses)
                        .requestMatchers(HttpMethod.POST, "/api/cars/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/cars/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/cars/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/bookings").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/bookings/*/status").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/bookings/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/discounts", "/api/coupons").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/api/discounts/**", "/api/coupons/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/api/discounts/**", "/api/coupons/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/renters").hasRole("ADMIN")
                        .requestMatchers(
                                "/api/admin/drivers",
                                "/api/admin/drivers/**",
                                "/api/owners",
                                "/api/owners/**",
                                "/api/admins",
                                "/api/admins/**",
                                "/api/users/**",
                                "/api/licenses/*/verify"
                        ).hasRole("ADMIN")

                        .anyRequest().authenticated()
                )
                .addFilterBefore(authFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterAfter(adminFilter, authfilter.class);

        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public FilterRegistrationBean<authfilter> authFilterRegistration(authfilter filter) {
        FilterRegistrationBean<authfilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public FilterRegistrationBean<adminfilter> adminFilterRegistration(adminfilter filter) {
        FilterRegistrationBean<adminfilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }
}
