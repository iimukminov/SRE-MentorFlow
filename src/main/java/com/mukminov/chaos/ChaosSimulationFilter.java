package com.mukminov.chaos;

import com.mukminov.metrics.MentorFlowMetrics;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.concurrent.ThreadLocalRandom;

/**
 * HTTP-фильтр симуляции задержек, ошибок HTTP 500 и генерации логов
 * для демонстрации деградации SLI/SLO/SLA и мониторинга инцидентов.
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
@RequiredArgsConstructor
public class ChaosSimulationFilter extends OncePerRequestFilter {

    private final ChaosState chaosState;
    private final MentorFlowMetrics mentorFlowMetrics;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.startsWith("/actuator") || path.startsWith("/api/v1/chaos");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {

        String uri = request.getRequestURI();
        String method = request.getMethod();

        // Задержка ответа (Latency SLI)
        int delay = chaosState.getLatencyMs();
        if (delay > 0) {
            log.warn("Chaos latency injection: High response time {}ms on {} {}", delay, method, uri);
            try {
                Thread.sleep(delay);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        } else {
            log.info("Processing {} {} normally (latency: optimal)", method, uri);
        }

        // Демонстрационная фиксация таймера GitHub Sync
        if (chaosState.isDegradeBusinessMetrics()) {
            log.warn("Chaos business degradation: GitHub API rate limit/slowdown detected. Sync latency: 1500ms");
            mentorFlowMetrics.recordGitHubSyncDuration(1500L);
        } else {
            log.info("GitHub sync health check: upstream response time normal (80ms)");
            mentorFlowMetrics.recordGitHubSyncDuration(80L);
        }

        // Инжекция HTTP 500 (Availability SLI)
        int errorRate = chaosState.getErrorRatePercent();
        if (errorRate > 0 && ThreadLocalRandom.current().nextInt(100) < errorRate) {
            log.error("Chaos error injection: Simulated internal failure on {} {} - database timeout / unhandled exception",
                    method, uri, new RuntimeException("Simulated 500 Internal Server Error"));

            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            response.setContentType("application/json");
            response.getWriter().write("{\"error\":true,\"message\":\"Chaos: Simulated 500 Error\"}");
            return;
        }

        filterChain.doFilter(request, response);
    }
}