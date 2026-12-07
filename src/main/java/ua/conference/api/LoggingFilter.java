package ua.conference.api;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;

public final class LoggingFilter implements Filter {
    private static final Logger LOGGER = LoggerFactory.getLogger(LoggingFilter.class);

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        long startTime = System.nanoTime();
        String requestTarget = httpRequest.getRequestURI();
        if (httpRequest.getQueryString() != null) {
            requestTarget += "?" + httpRequest.getQueryString();
        }
        try {
            chain.doFilter(request, response);
        } finally {
            long durationMillis = (System.nanoTime() - startTime) / 1_000_000;
            String message = "{} {} {} {} ms";
            if (httpResponse.getStatus() >= 500) {
                LOGGER.error(message, httpRequest.getMethod(), requestTarget,
                        httpResponse.getStatus(), durationMillis);
            } else if (httpResponse.getStatus() >= 400) {
                LOGGER.warn(message, httpRequest.getMethod(), requestTarget,
                        httpResponse.getStatus(), durationMillis);
            } else {
                LOGGER.info(message, httpRequest.getMethod(), requestTarget,
                        httpResponse.getStatus(), durationMillis);
            }
        }
    }
}
