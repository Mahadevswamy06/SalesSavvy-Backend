package com.example.demo.filter;

import com.example.demo.entity.Role;
import com.example.demo.entity.User;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.AuthService;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Arrays;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@WebFilter(urlPatterns = {"/api/*", "/admin/*"})
public class AuthenticationFilter implements Filter {
    private static final Logger logger = LoggerFactory.getLogger(AuthenticationFilter.class);
    private final AuthService authService;
    private final UserRepository userRepository;
    private final String allowedOrigin;

    public AuthenticationFilter(AuthService authService, UserRepository userRepository,
                                 @Value("${FRONTEND_ORIGIN:http://localhost:5174}") String allowedOrigin) {
        this.authService = authService;
        this.userRepository = userRepository;
        this.allowedOrigin = allowedOrigin;
    }

    private boolean isPublicCatalogRead(String uri, String method) {
        if (!"GET".equalsIgnoreCase(method)) return false;
        return uri.equals("/api/products") || uri.matches("/api/products/[0-9]+")
                || uri.equals("/api/categories") || uri.matches("/api/categories/[0-9]+");
    }

    private boolean isPublic(String uri, String method) {
        return ("POST".equalsIgnoreCase(method) &&
                (uri.equals("/api/users/register") || uri.equals("/api/auth/login")))
                || isPublicCatalogRead(uri, method);
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse res = (HttpServletResponse) response;
        String uri = req.getRequestURI();
        String method = req.getMethod();

        String origin = req.getHeader("Origin");
        if (origin != null && !allowedOrigin.equals(origin)) {
            res.sendError(HttpServletResponse.SC_FORBIDDEN, "Origin not allowed");
            return;
        }

        if (origin != null) {
            res.setHeader("Access-Control-Allow-Origin", allowedOrigin);
            res.setHeader("Vary", "Origin");
            res.setHeader("Access-Control-Allow-Credentials", "true");
            res.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, PATCH, DELETE, OPTIONS");
            res.setHeader("Access-Control-Allow-Headers", "Content-Type, X-Requested-With");
        }

        if ("OPTIONS".equalsIgnoreCase(method)) {
            if (origin == null || !allowedOrigin.equals(origin)) {
                res.sendError(HttpServletResponse.SC_FORBIDDEN, "CORS origin required");
                return;
            }
            res.setStatus(HttpServletResponse.SC_NO_CONTENT);
            return;
        }

        // Cookie-authenticated state changes require both the exact trusted Origin
        // and a non-simple custom header, providing a CSRF barrier.
        boolean safeMethod = "GET".equalsIgnoreCase(method) || "HEAD".equalsIgnoreCase(method);
        if (!safeMethod && !isPublic(uri, method)) {
            if (!allowedOrigin.equals(origin)
                    || !"XMLHttpRequest".equals(req.getHeader("X-Requested-With"))) {
                res.sendError(HttpServletResponse.SC_FORBIDDEN, "CSRF validation failed");
                return;
            }
        }

        if (isPublic(uri, method)) {
            chain.doFilter(request, response);
            return;
        }

        String token = null;
        Cookie[] cookies = req.getCookies();
        if (cookies != null) {
            token = Arrays.stream(cookies)
                    .filter(cookie -> "authToken".equals(cookie.getName()))
                    .map(Cookie::getValue).findFirst().orElse(null);
        }
        if (token == null || !authService.validateToken(token)) {
            res.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized");
            return;
        }

        String username = authService.extractUsername(token);
        Optional<User> found = userRepository.findByUsername(username);
        if (found.isEmpty()) {
            res.sendError(HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized");
            return;
        }

        User user = found.get();
        boolean adminPath = uri.startsWith("/admin/") || uri.startsWith("/api/admin/");
        boolean adminImageUpload = uri.matches("/api/products/[0-9]+/color-image");
        if ((adminPath || adminImageUpload) && user.getRole() != Role.ADMIN) {
            res.sendError(HttpServletResponse.SC_FORBIDDEN, "Administrator access required");
            return;
        }
        if (uri.startsWith("/api/") && !adminPath && !adminImageUpload
                && user.getRole() != Role.CUSTOMER && user.getRole() != Role.ADMIN) {
            res.sendError(HttpServletResponse.SC_FORBIDDEN, "Access denied");
            return;
        }

        req.setAttribute("authenticatedUser", user);
        chain.doFilter(request, response);
    }
}
