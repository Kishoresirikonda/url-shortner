package com.urlshortener.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

@SpringBootTest(properties = {
        "app.rate-limit.create-per-minute=3",
        "app.clicks.flush-interval-ms=3600000"})
@AutoConfigureMockMvc
class RateLimitIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;

    private ResultActions createFrom(String ip) throws Exception {
        return mvc.perform(post("/api/links")
                .with(request -> {
                    request.setRemoteAddr(ip);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"url\":\"https://example.com/limited\"}"));
    }

    @Test
    void blocksTheClientOverTheLimitButNotOthers() throws Exception {
        for (int i = 0; i < 3; i++) {
            createFrom("203.0.113.10").andExpect(status().isCreated());
        }

        createFrom("203.0.113.10")
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string("Retry-After", "60"));

        createFrom("203.0.113.11").andExpect(status().isCreated());
    }
}
