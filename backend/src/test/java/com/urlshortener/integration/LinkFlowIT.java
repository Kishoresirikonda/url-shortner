package com.urlshortener.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.urlshortener.model.Link;
import com.urlshortener.repository.LinkRepository;
import com.urlshortener.service.ClickCounter;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest(properties = "app.clicks.flush-interval-ms=3600000") // flush manually in tests
@AutoConfigureMockMvc
class LinkFlowIT extends AbstractIntegrationTest {

    @Autowired MockMvc mvc;
    @Autowired StringRedisTemplate redis;
    @Autowired ClickCounter clickCounter;
    @Autowired LinkRepository repository;

    private String createLink(String url, String alias) throws Exception {
        String body = alias == null
                ? "{\"url\":\"%s\"}".formatted(url)
                : "{\"url\":\"%s\",\"alias\":\"%s\"}".formatted(url, alias);
        MvcResult result = mvc.perform(post("/api/links").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andReturn();
        return JsonPath.read(result.getResponse().getContentAsString(), "$.code");
    }

    @Test
    void createRedirectCountAndFlush() throws Exception {
        String code = createLink("https://example.com/landing", null);
        assertThat(redis.opsForValue().get("url:" + code)).endsWith("|https://example.com/landing");

        mvc.perform(get("/" + code))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://example.com/landing"));
        assertThat(redis.opsForValue().get("clicks:" + code)).isEqualTo("1");

        // details = persisted (0) + still buffered in Redis (1)
        mvc.perform(get("/api/links/" + code)).andExpect(jsonPath("$.clickCount").value(1));

        clickCounter.flush();
        assertThat(redis.opsForValue().get("clicks:" + code)).isNull();
        assertThat(repository.findByCode(code).orElseThrow().getClickCount()).isEqualTo(1);
    }

    @Test
    void duplicateAliasIsRejected() throws Exception {
        createLink("https://example.com/a", "taken-alias");

        mvc.perform(post("/api/links").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://example.com/b\",\"alias\":\"taken-alias\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void expiredLinkReturnsGone() throws Exception {
        repository.saveAndFlush(new Link(repository.nextId(), "gone-link", "https://example.com",
                Instant.now().minusSeconds(60)));

        mvc.perform(get("/gone-link")).andExpect(status().isGone());
    }

    @Test
    void deleteStopsTheRedirectImmediately() throws Exception {
        String code = createLink("https://example.com/d", null);
        mvc.perform(get("/" + code)).andExpect(status().isFound()); // now cached

        mvc.perform(delete("/api/links/" + code)).andExpect(status().isNoContent());

        mvc.perform(get("/" + code)).andExpect(status().isNotFound());
        mvc.perform(get("/api/links/" + code)).andExpect(status().isNotFound());
    }

    @Test
    void unsafeTargetsAreRejected() throws Exception {
        for (String url : new String[] {"http://127.0.0.1/admin", "https://user@example.com/"}) {
            mvc.perform(post("/api/links").contentType(MediaType.APPLICATION_JSON)
                            .content("{\"url\":\"%s\"}".formatted(url)))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    void livenessProbeIsUp() throws Exception {
        mvc.perform(get("/actuator/health/liveness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }
}
