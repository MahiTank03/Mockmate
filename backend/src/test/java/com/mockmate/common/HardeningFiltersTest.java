package com.mockmate.common;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

class HardeningFiltersTest {
    private final OriginCheckFilter origin = new OriginCheckFilter(List.of("http://localhost:5173/", " http://localhost:5174 "));
    private final BodySizeFilter size = new BodySizeFilter(50);

    private static MockHttpServletRequest request(String method) {
        MockHttpServletRequest r = new MockHttpServletRequest(method, "/api/v1/anything");
        r.setServletPath("/api/v1/anything");
        return r;
    }

    private static MockFilterChain run(OncePerRequestFilter filter, MockHttpServletRequest req, MockHttpServletResponse res)
            throws Exception {
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(req, res, chain);
        return chain;
    }

    // ----- security headers -----

    @Test
    void everyReplyGetsTheSafeHeaders() throws Exception {
        MockHttpServletResponse res = new MockHttpServletResponse();
        MockFilterChain chain = run(new SecurityHeadersFilter(), request("GET"), res);

        assertThat(chain.getRequest()).isNotNull();
        assertThat(res.getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
        assertThat(res.getHeader("X-Frame-Options")).isEqualTo("DENY");
        assertThat(res.getHeader("Referrer-Policy")).isEqualTo("no-referrer");
        assertThat(res.getHeader("Content-Security-Policy")).contains("default-src 'none'", "frame-ancestors 'none'");
        assertThat(res.getHeader("Cache-Control")).isEqualTo("no-store");
    }

    // ----- origin check -----

    @Test
    void anAllowedOriginCanChangeThings() throws Exception {
        MockHttpServletRequest req = request("POST");
        req.addHeader("Origin", "http://localhost:5173");
        assertThat(run(origin, req, new MockHttpServletResponse()).getRequest()).isNotNull();

        MockHttpServletRequest second = request("DELETE");
        second.addHeader("Origin", "http://localhost:5174");
        assertThat(run(origin, second, new MockHttpServletResponse()).getRequest()).isNotNull();
    }

    @Test
    void theSameWebsiteIsAllowedEvenWhenNotListed() throws Exception {
        MockHttpServletRequest req = request("PUT");
        req.addHeader("Host", "mockmate.example");
        req.addHeader("Origin", "http://mockmate.example");
        assertThat(run(origin, req, new MockHttpServletResponse()).getRequest()).isNotNull();
    }

    @Test
    void anotherWebsiteCannotChangeThings() throws Exception {
        for (String method : List.of("POST", "PUT", "DELETE")) {
            MockHttpServletRequest req = request(method);
            req.addHeader("Host", "localhost:8080");
            req.addHeader("Origin", "https://evil.example");
            MockHttpServletResponse res = new MockHttpServletResponse();

            assertThat(run(origin, req, res).getRequest()).as(method).isNull();
            assertThat(res.getStatus()).isEqualTo(403);
            assertThat(res.getContentAsString()).contains("forbidden_origin");
        }
    }

    @Test
    void aNullOriginIsBlocked() throws Exception {
        MockHttpServletRequest req = request("POST");
        req.addHeader("Origin", "null");
        MockHttpServletResponse res = new MockHttpServletResponse();
        assertThat(run(origin, req, res).getRequest()).isNull();
        assertThat(res.getStatus()).isEqualTo(403);
    }

    @Test
    void readingIsNeverBlockedAndNoOriginIsFine() throws Exception {
        MockHttpServletRequest read = request("GET");
        read.addHeader("Origin", "https://evil.example");
        assertThat(run(origin, read, new MockHttpServletResponse()).getRequest()).isNotNull();

        assertThat(run(origin, request("POST"), new MockHttpServletResponse()).getRequest()).isNotNull();
    }

    // ----- body size -----

    @Test
    void aSmallBodyPasses() throws Exception {
        MockHttpServletRequest req = request("POST");
        req.setContent(new byte[10]);
        assertThat(run(size, req, new MockHttpServletResponse()).getRequest()).isNotNull();
    }

    @Test
    void aLargeBodyIsRefusedBeforeItIsRead() throws Exception {
        MockHttpServletRequest req = request("PUT");
        req.setContent(new byte[51]);
        MockHttpServletResponse res = new MockHttpServletResponse();

        assertThat(run(size, req, res).getRequest()).isNull();
        assertThat(res.getStatus()).isEqualTo(413);
        assertThat(res.getContentAsString()).contains("payload_too_large");
    }

    @Test
    void aBodyWithNoDeclaredSizeIsRefused() throws Exception {
        MockHttpServletRequest req = request("POST");
        req.addHeader("Transfer-Encoding", "chunked");
        MockHttpServletResponse res = new MockHttpServletResponse();
        assertThat(run(size, req, res).getRequest()).isNull();
        assertThat(res.getStatus()).isEqualTo(413);
    }

    @Test
    void uploadsAndReadsAreNotCheckedHere() throws Exception {
        MockHttpServletRequest upload = request("POST");
        upload.setContentType("multipart/form-data; boundary=x");
        upload.setContent(new byte[500]);
        assertThat(run(size, upload, new MockHttpServletResponse()).getRequest()).isNotNull();

        MockHttpServletRequest read = request("GET");
        read.setContent(new byte[500]);
        assertThat(run(size, read, new MockHttpServletResponse()).getRequest()).isNotNull();
    }
}