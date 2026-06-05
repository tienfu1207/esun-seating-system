package com.esun.seating.common;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;

/**
 * 共用層 - XSS 防護。
 *
 * <p>對所有進入的 Query / Header 參數做 HTML escape，屬縱深防禦的一環。
 * 主要的 XSS / SQL Injection 防護仍由以下機制達成：
 * <ul>
 *   <li>所有 DB 存取皆透過 Stored Procedure 並以繫結參數傳值。</li>
 *   <li>員編等輸入以嚴格 Regex 驗證（只接受 5 位數字）。</li>
 *   <li>前端 Vue 對文字內容預設自動 escape，且未使用 v-html。</li>
 * </ul>
 */
@Configuration
public class XssFilterConfig {

    @Bean
    public FilterRegistrationBean<Filter> xssFilter() {
        FilterRegistrationBean<Filter> registration = new FilterRegistrationBean<>();
        registration.setFilter(new XssFilter());
        registration.addUrlPatterns("/*");
        registration.setName("xssFilter");
        registration.setOrder(1);
        return registration;
    }

    /** 實際執行 escape 的 Filter。 */
    static class XssFilter implements Filter {
        @Override
        public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
                throws IOException, ServletException {
            chain.doFilter(new XssRequestWrapper((HttpServletRequest) request), response);
        }
    }

    /** 包裝 Request，對取出的參數值做 escape。 */
    static class XssRequestWrapper extends HttpServletRequestWrapper {

        XssRequestWrapper(HttpServletRequest request) {
            super(request);
        }

        @Override
        public String getParameter(String name) {
            return clean(super.getParameter(name));
        }

        @Override
        public String[] getParameterValues(String name) {
            String[] values = super.getParameterValues(name);
            if (values == null) {
                return null;
            }
            String[] result = new String[values.length];
            for (int i = 0; i < values.length; i++) {
                result[i] = clean(values[i]);
            }
            return result;
        }

        @Override
        public String getHeader(String name) {
            return clean(super.getHeader(name));
        }

        private String clean(String value) {
            return value == null ? null : HtmlUtils.htmlEscape(value);
        }
    }
}
