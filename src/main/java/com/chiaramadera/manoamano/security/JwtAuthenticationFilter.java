package com.chiaramadera.manoamano.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Autentica la request con el header {@code Authorization: Bearer <token>}.
 *
 * <p>Un token válido deja al usuario autenticado con la autoridad {@code ROLE_<rol>}. Un token
 * inválido no corta la request: la deja sin autenticar y la marca con
 * {@link #ATRIBUTO_TOKEN_INVALIDO}. Así las rutas públicas ignoran un token inválido y en las
 * protegidas el {@link JwtAuthenticationEntryPoint} responde {@code TOKEN_INVALIDO}.
 *
 * <p>No es un {@code @Component}: si lo fuera, Spring Boot también lo registraría como filtro del
 * servlet, fuera de la cadena de seguridad.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    /** Atributo de la request que indica que llegó un token y no fue válido. */
    public static final String ATRIBUTO_TOKEN_INVALIDO = JwtAuthenticationFilter.class.getName() + ".TOKEN_INVALIDO";

    private static final String PREFIJO_BEARER = "Bearer ";

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    private final JwtService jwtService;

    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.regionMatches(true, 0, PREFIJO_BEARER, 0, PREFIJO_BEARER.length())) {
            autenticar(request, header.substring(PREFIJO_BEARER.length()).strip());
        }
        chain.doFilter(request, response);
    }

    private void autenticar(HttpServletRequest request, String token) {
        try {
            UsuarioAutenticado usuario = jwtService.validar(token);
            var autenticacion = UsernamePasswordAuthenticationToken.authenticated(usuario, null,
                    List.of(new SimpleGrantedAuthority("ROLE_" + usuario.rol().name())));
            SecurityContext contexto = SecurityContextHolder.createEmptyContext();
            contexto.setAuthentication(autenticacion);
            SecurityContextHolder.setContext(contexto);
        } catch (TokenInvalidoException ex) {
            // El detalle (expirado, mal firmado...) queda en el log; el cliente recibe TOKEN_INVALIDO
            log.debug("Token rechazado en {}: {}", request.getRequestURI(), ex.getMessage());
            request.setAttribute(ATRIBUTO_TOKEN_INVALIDO, Boolean.TRUE);
        }
    }
}
