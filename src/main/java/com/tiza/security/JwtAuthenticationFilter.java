package com.tiza.security;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Lee {@code Authorization: Bearer <token>}, lo valida y, si es correcto, registra la
 * autenticación en el {@link SecurityContextHolder}. Un token ausente o inválido no corta
 * la cadena: la regla de autorización correspondiente devolverá 401.
 * <p>
 * No se anota con {@code @Component} para que Spring Boot no lo registre además como
 * filtro de servlet global; se instancia en {@link SecurityConfig}.
 * <p>
 * Autoridades concedidas: el rol ({@code ROLE_USER}/{@code ROLE_ADMIN}) y el plan como
 * {@code PLAN_BASICO}/{@code PLAN_AVANZADO}, para poder aplicar RBAC por plan.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";
    public static final String PLAN_AUTHORITY_PREFIX = "PLAN_";

    private final JwtTokenProvider jwtTokenProvider;

    public JwtAuthenticationFilter(JwtTokenProvider jwtTokenProvider) {
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {

        String token = resolveToken(request);
        if (token != null
                && SecurityContextHolder.getContext().getAuthentication() == null
                && jwtTokenProvider.validateToken(token)) {

            Claims claims = jwtTokenProvider.getClaims(token);
            String email = claims.getSubject();

            List<GrantedAuthority> authorities = new ArrayList<>();
            String rol = claims.get(JwtTokenProvider.CLAIM_ROL, String.class);
            String plan = claims.get(JwtTokenProvider.CLAIM_PLAN, String.class);
            if (rol != null) {
                authorities.add(new SimpleGrantedAuthority(rol));
            }
            if (plan != null) {
                authorities.add(new SimpleGrantedAuthority(PLAN_AUTHORITY_PREFIX + plan));
            }

            UsernamePasswordAuthenticationToken authentication =
                    UsernamePasswordAuthenticationToken.authenticated(email, null, authorities);
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authentication);
            SecurityContextHolder.setContext(context);
        }

        chain.doFilter(request, response);
    }

    private static String resolveToken(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())) {
            return null;
        }
        String token = header.substring(BEARER_PREFIX.length()).trim();
        return token.isEmpty() ? null : token;
    }
}
