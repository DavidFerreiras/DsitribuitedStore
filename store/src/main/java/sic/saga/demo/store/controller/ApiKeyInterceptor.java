package sic.saga.demo.store.controller;
/**
 * This is a very simple approach to create an interceptor the detect absence
 * of the API Key (see also WebConfig). However, HTTP Authentication (https://www.rfc-editor.org/rfc/rfc7235)
 * has other ways than a simple API key.
 * Also, Spring has Spring Security (https://spring.io/projects/spring-security)
 * a fully configurable authentication and access-control framework.
 * However, such topics are out of scope of this course.
 * */
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@Component
public class ApiKeyInterceptor implements HandlerInterceptor {
    //@Value("${app.api-key}") String expectedKey;
    String expectedKey="NxzrehYu67vkfqs9utIws2ifgzVZzjJ9XZ7LFSCTgpQ1oB9ESi9G8MCZ9";
    @Value("${app.api-key-header}") String headerName;

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws Exception {
        String path = req.getRequestURI();
        if (path.startsWith("/store-service/healthy")) return true; // public

        String key = req.getHeader(headerName);
        if (expectedKey.equals(key)) return true;

        res.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Missing or invalid API key");
        return false;
    }
}