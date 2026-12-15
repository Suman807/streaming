package com.sb.video.streaming.config;

import com.sb.video.streaming.exception.JwtExceptionHandler;
import com.sb.video.streaming.filter.AccessLogFilter;
import com.sb.video.streaming.filter.JwtFilter;
import com.sb.video.streaming.model.User;
import jakarta.servlet.DispatcherType;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtFilter jwtFilter;
    private final AccessLogFilter accessLogFilter;

    public SecurityConfig(JwtFilter jwtFilter, AccessLogFilter accessLogFilter) {
        this.jwtFilter = jwtFilter;
        this.accessLogFilter = accessLogFilter;
    }

    @Bean
    public BCryptPasswordEncoder passwordEncoder(){
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtExceptionHandler jwtExceptionHandler) throws Exception{
        http.csrf(AbstractHttpConfigurer::disable).cors(Customizer.withDefaults())
            .authorizeHttpRequests(auth -> auth
                    .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                    .requestMatchers("/health/**").permitAll()
                    .requestMatchers("/info").permitAll()
                    .requestMatchers("/actuator/**").permitAll()
                    .requestMatchers("/login/**", "/refresh/**").permitAll()
                    .requestMatchers("/admin/**").hasRole("ADMIN")
                    .requestMatchers("/user/**").hasRole("USER")
                    .requestMatchers("/register").permitAll()
                    .requestMatchers("/swagger-ui/**", "/v3/api-docs/**", "/swagger-ui.html").permitAll()
                    .anyRequest().authenticated()
            )
            .exceptionHandling(errors -> errors.authenticationEntryPoint(jwtExceptionHandler)
                    .accessDeniedHandler((request, response, exception) ->
                            response.sendError(403)))
            .formLogin(AbstractHttpConfigurer::disable)
            .sessionManagement(session -> session
                .sessionCreationPolicy(SessionCreationPolicy.STATELESS)
            )
            .addFilterBefore(accessLogFilter, UsernamePasswordAuthenticationFilter.class)
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                .logout(AbstractHttpConfigurer::disable);

        return http.build();
    }

    // @Bean
    // public DaoAuthenticationProvider authenticationProvider(UserDetailsService userDetailsService){
    //     DaoAuthenticationProvider auth = new DaoAuthenticationProvider(userDetailsService);
    //     auth.setPasswordEncoder(passwordEncoder());
    //     return auth;
    // }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration auth) throws Exception{
        return auth.getAuthenticationManager();
    }
}
