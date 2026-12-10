package com.example.darija.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class RequestIdFilterTest {

    private final RequestIdFilter filter = new RequestIdFilter();

    private String run(MockHttpServletRequest request, MockHttpServletResponse response, AtomicReference<String> seenInMdc)
            throws Exception {
        filter.doFilter(request, response, new MockFilterChain() {
            @Override
            public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res) {
                seenInMdc.set(MDC.get(RequestIdFilter.MDC_KEY));
            }
        });
        return response.getHeader(RequestIdFilter.HEADER);
    }

    @Test
    void generatesIdPutsItInMdcAndClearsItAfterwards() throws Exception {
        AtomicReference<String> seen = new AtomicReference<>();

        String header = run(new MockHttpServletRequest("GET", "/api/health"), new MockHttpServletResponse(), seen);

        assertThat(header).isNotBlank();
        assertThat(seen.get()).isEqualTo(header);
        assertThat(MDC.get(RequestIdFilter.MDC_KEY)).isNull();
    }

    @Test
    void reusesAValidIncomingId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/health");
        request.addHeader("X-Request-Id", "client-123");

        assertThat(run(request, new MockHttpServletResponse(), new AtomicReference<>())).isEqualTo("client-123");
    }

    @Test
    void replacesAnUnsafeIncomingId() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/health");
        request.addHeader("X-Request-Id", "bad id\nwith newline");

        String header = run(request, new MockHttpServletResponse(), new AtomicReference<>());

        assertThat(header).doesNotContain("\n").isNotEqualTo("bad id\nwith newline");
    }
}
