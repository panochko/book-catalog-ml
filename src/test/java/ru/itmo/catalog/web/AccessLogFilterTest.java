package ru.itmo.catalog.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThatCode;

class AccessLogFilterTest {

    @Test
    void passesRequestThroughEvenWithHostileInput() {
        AccessLogFilter filter = new AccessLogFilter(new ObjectMapper());
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/books");
        request.setQueryString("author=%0A{\"ip\":\"fake\"}" + "x".repeat(5000));
        assertThatCode(() -> filter.doFilter(request, new MockHttpServletResponse(), new MockFilterChain()))
                .doesNotThrowAnyException();
    }
}
