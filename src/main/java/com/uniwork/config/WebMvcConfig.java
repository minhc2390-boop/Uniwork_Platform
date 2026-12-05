package com.uniwork.config;

import com.uniwork.interceptor.AuthInterceptor;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;
import org.springframework.web.servlet.i18n.SessionLocaleResolver;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;

@Configuration
@RequiredArgsConstructor
public class WebMvcConfig implements WebMvcConfigurer {
    private final AuthInterceptor authInterceptor;

    @Bean
    public LocaleResolver localeResolver() {
        SessionLocaleResolver resolver = new SessionLocaleResolver();
        resolver.setDefaultLocale(Locale.forLanguageTag("vi"));
        return resolver;
    }

    @Bean
    public LocaleChangeInterceptor localeChangeInterceptor() {
        LocaleChangeInterceptor interceptor = new LocaleChangeInterceptor();
        interceptor.setParamName("lang");
        return interceptor;
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        Path uploadDir = Paths.get("uploads").toAbsolutePath().normalize();
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations("file:" + uploadDir.toString() + "/");
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // 1. Đăng ký bộ lọc chuyển đổi ngôn ngữ (i18n - ?lang=vi / ?lang=en)
        registry.addInterceptor(localeChangeInterceptor())
                .addPathPatterns("/**");

        // 2. Đăng ký bộ lọc AuthInterceptor để bảo vệ các URL nhạy cảm
        registry.addInterceptor(authInterceptor)
                // Những đường dẫn BẮT BUỘC đăng nhập mới được vào
                .addPathPatterns(
                        "/profile/**",
                        "/employer/**",
                        "/admin/**")
                // Những đường dẫn CÔNG KHAI (ai cũng vào được)
                .excludePathPatterns(
                        "/",
                        "/home",
                        "/jobs/**",
                        "/companies/**",
                        "/login",
                        "/register",
                        "/employer/register",
                        "/logout",
                        "/css/**",
                        "/js/**",
                        "/images/**",
                        "/uploads/**");
    }
}
