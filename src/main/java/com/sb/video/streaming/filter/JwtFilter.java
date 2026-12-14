package com.sb.video.streaming.filter;

import java.io.IOException;

import com.sb.video.streaming.exception.JwtExceptionHandler;
import com.sb.video.streaming.utils.JwtUtils;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.security.WeakKeyException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@RequiredArgsConstructor
public class JwtFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final UserDetailsService userDetailsService;
    private final JwtUtils jwtUtils;
    private final JwtExceptionHandler jwtExceptionHandler;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        String token = null;
        if (header != null) token = header.startsWith(BEARER_PREFIX) ? header.substring(7).trim() : null;
        if (token != null) {
            try {
                if (!jwtUtils.isAccessToken(token)) {
                    filterChain.doFilter(request, response);
                    return;
                }

                String username = jwtUtils.getUsername(token);
                UserDetails user = userDetailsService.loadUserByUsername(username);
                if (user.isEnabled()){
                    var authentication = UsernamePasswordAuthenticationToken.authenticated(user, null, user.getAuthorities());
                    authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    var context = SecurityContextHolder.createEmptyContext();
                    context.setAuthentication(authentication);
                    SecurityContextHolder.setContext(context);
                }

            } catch (WeakKeyException exception) {
                throw exception;
            } catch (JwtException | UsernameNotFoundException | BadCredentialsException exception) {
                SecurityContextHolder.clearContext();
                jwtExceptionHandler.commence(request, response,
                        new BadCredentialsException("Invalid bearer token", exception));
                return;
            }
        }

        filterChain.doFilter(request, response);
    }
}
