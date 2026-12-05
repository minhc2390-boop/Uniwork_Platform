package com.uniwork.config;

import com.uniwork.service.EnglishTranslationService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.i18n.SessionLocaleResolver;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Filter chuyển ngữ toàn bộ HTML sang Tiếng Anh khi ngôn ngữ phiên là EN.
 * Loại trừ hoàn toàn trang Super Admin (/admin/**), tài nguyên tĩnh và API.
 */
@Component
@Order(Ordered.LOWEST_PRECEDENCE - 10)
@RequiredArgsConstructor
public class SiteEnglishTranslationFilter extends OncePerRequestFilter {

    private final EnglishTranslationService translationService;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String uri = request.getRequestURI();
        if (uri == null) {
            return true;
        }
        String ctx = request.getContextPath();
        if (ctx != null && !ctx.isEmpty() && uri.startsWith(ctx)) {
            uri = uri.substring(ctx.length());
        }
        // Loại trừ hoàn toàn Super Admin, static assets, uploads và REST/SSE APIs
        return uri.startsWith("/admin")
                || uri.startsWith("/css/")
                || uri.startsWith("/js/")
                || uri.startsWith("/images/")
                || uri.startsWith("/uploads/")
                || uri.startsWith("/api/")
                || uri.equals("/favicon.ico");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        if (!isEnglishRequested(request)) {
            filterChain.doFilter(request, response);
            return;
        }

        ContentCachingResponseWrapper wrapper = new ContentCachingResponseWrapper(response);
        filterChain.doFilter(request, wrapper);

        String contentType = wrapper.getContentType();
        if (contentType != null && contentType.toLowerCase(Locale.ROOT).contains("text/html")) {
            byte[] originalBytes = wrapper.getContentAsByteArray();
            if (originalBytes.length > 0) {
                String originalHtml = new String(originalBytes, StandardCharsets.UTF_8);
                String translatedHtml = translationService.translateHtml(originalHtml);
                byte[] translatedBytes = translatedHtml.getBytes(StandardCharsets.UTF_8);

                response.setCharacterEncoding(StandardCharsets.UTF_8.name());
                response.setContentType("text/html;charset=UTF-8");
                response.getOutputStream().write(translatedBytes);
                return;
            }
        }

        wrapper.copyBodyToResponse();
    }

    private boolean isEnglishRequested(HttpServletRequest request) {
        String langParam = request.getParameter("lang");
        if (langParam != null && !langParam.isBlank()) {
            return "en".equalsIgnoreCase(langParam.trim());
        }
        HttpSession session = request.getSession(false);
        if (session != null) {
            Object locObj = session.getAttribute(SessionLocaleResolver.LOCALE_SESSION_ATTRIBUTE_NAME);
            if (locObj instanceof Locale locale) {
                return "en".equalsIgnoreCase(locale.getLanguage());
            }
        }
        return false;
    }
}
