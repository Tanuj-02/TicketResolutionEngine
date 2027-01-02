package com.runtimerangers.ticketresolutionengine.config;

import com.runtimerangers.ticketresolutionengine.filters.JwtAuthenticationFilter;
import com.runtimerangers.ticketresolutionengine.filters.RoutingServiceAuthenticationFilter;
import com.runtimerangers.ticketresolutionengine.service.CustomUserDetailsService;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.configuration.WebSecurityCustomizer;
import org.springframework.security.web.firewall.StrictHttpFirewall;
import java.util.List;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public WebSecurityCustomizer queryMethodSupport() {
        var firewall = new StrictHttpFirewall();
        firewall.setAllowedHttpMethods(List.of(
                "GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS", "QUERY"));
        return web -> web.httpFirewall(firewall);
    }

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final RoutingServiceAuthenticationFilter routingServiceAuthenticationFilter;
    private final CustomUserDetailsService userDetailService;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter,
                          RoutingServiceAuthenticationFilter routingServiceAuthenticationFilter,
                          CustomUserDetailsService userDetailService){
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.routingServiceAuthenticationFilter = routingServiceAuthenticationFilter;
        this.userDetailService = userDetailService;
    }
    @Bean
    public PasswordEncoder passwordEncoder(){
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationProvider authenticationProvider(){
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(userDetailService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }
    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration configuration)
            throws Exception {

        return configuration.getAuthenticationManager();
    }
    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            @org.springframework.beans.factory.annotation.Value("${springdoc.swagger-ui.path:/docs}") String swaggerUiPath) throws Exception {

        http
                .csrf(csrf -> csrf.disable())

                .sessionManagement(session ->
                        session.sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS
                        )
                )

                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                "/api/auth/**",
                                "/error",
                                "/v3/api-docs/**",
                                "/swagger-ui/**",
                                swaggerUiPath,
                                swaggerUiPath + "/**"
                        ).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/internal/routing/agents/workload")
                        .hasRole("ROUTING_SERVICE")
                        .requestMatchers("/api/internal/**").denyAll()
                        //Admin endpoints
                        .requestMatchers("/api/admin/**")
                        .hasRole("ADMIN")
                        //Support agent endpoints
                        .requestMatchers("/api/agents/**")
                        .hasAnyRole("ADMIN", "AGENT")

                        .requestMatchers(HttpMethod.valueOf("QUERY"), "/api/tickets/solved")
                        .hasRole("ADMIN")

                        .anyRequest().authenticated()
                )
                .exceptionHandling(exception -> exception
                        .authenticationEntryPoint((request, response, authException) -> {
                            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                            response.setContentType("application/json");
                            response.getWriter().write("{\"message\":\"Please provide a valid JWT token\"}");
                        })
                )
                .exceptionHandling(exceptions -> exceptions.accessDeniedHandler((request, response, ex) -> {
                    response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                    response.setContentType("application/json");
                    response.getWriter().write("{\"message\":\"You do not have permission to perform this action\"}");
                }))
                .authenticationProvider(authenticationProvider())
                .addFilterBefore(routingServiceAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
