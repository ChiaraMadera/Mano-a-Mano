package com.chiaramadera.manoamano.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
class FiltroAdministradorInicial extends OncePerRequestFilter {

    private final AdministradorInicial administradorInicial;

    FiltroAdministradorInicial(AdministradorInicial administradorInicial) {
        this.administradorInicial = administradorInicial;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        if (!administradorInicial.estaInicializado()) {
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return;
        }
        filterChain.doFilter(request, response);
    }
}
