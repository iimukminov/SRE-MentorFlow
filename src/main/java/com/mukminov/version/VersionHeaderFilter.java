package com.mukminov.version;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * HTTP-фильтр, добавляющий заголовки X-App-Version и X-Pod-Name ко всем ответам приложения.
 * ВАЖНО: добавлен исключительно для учебного домашнего задания по стратегиям деплоя,
 * чтобы версию и имя пода можно было проверить на любом HTTP-эндпоинте.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class VersionHeaderFilter extends OncePerRequestFilter {

    private final String appVersion;
    private final String podName;

    public VersionHeaderFilter(
            @Value("${app.version:v1.0.0}") String appVersion,
            @Value("${HOSTNAME:local}") String podName) {
        this.appVersion = appVersion;
        this.podName = podName;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        response.setHeader("X-App-Version", appVersion);
        response.setHeader("X-Pod-Name", podName);
        filterChain.doFilter(request, response);
    }
}