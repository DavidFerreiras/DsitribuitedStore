package sic.saga.demo.payment.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@Component
public class ApiKeyInterceptor implements HandlerInterceptor {
    @Value("${app.api-key}") String expectedKey;
    @Value("${app.api-key-header}") String headerName;

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws Exception {
        String path = req.getRequestURI();
        if (path.startsWith("/payment-service/healthy")) return true; // public

        String key = req.getHeader(headerName);
        if (expectedKey.equals(key)) return true;

        res.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Missing or invalid API key");
        return false;
    }
}