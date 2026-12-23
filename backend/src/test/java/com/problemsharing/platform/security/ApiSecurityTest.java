package com.problemsharing.platform.security;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Sends real requests through the security filters, controllers and an in-memory database. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiSecurityTest {

    @Autowired
    private MockMvc mvc;

    private record Account(String alias, String token) {
    }

    @Test
    void visitorsCanReadButNotWrite() throws Exception {
        mvc.perform(get("/api/feed/latest")).andExpect(status().isOk());
        mvc.perform(get("/api/feed/trending")).andExpect(status().isOk());

        mvc.perform(json(post("/api/posts"), "{}")).andExpect(status().isUnauthorized());
        mvc.perform(json(post("/api/posts/1/comments"), "{\"content\":\"hi\"}")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/follows/someone")).andExpect(status().isUnauthorized());
        mvc.perform(json(post("/api/ai/tags"), "{}")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/analytics")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/analytics").header("Authorization", "Bearer forged")).andExpect(status().isUnauthorized());
    }

    @Test
    void noResponseContainsAPasswordHash() throws Exception {
        String alias = newAlias();
        mvc.perform(json(post("/api/auth/signup"), credentials(alias, "password")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(content().string(not(containsString("passwordHash"))));
        mvc.perform(json(post("/api/auth/login"), credentials(alias, "password")))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("passwordHash"))));
        mvc.perform(get("/api/users/{alias}/profile", alias))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("passwordHash"))));
        mvc.perform(get("/api/search/users").param("keyword", alias))
                .andExpect(jsonPath("$[0].alias").value(alias))
                .andExpect(content().string(not(containsString("passwordHash"))));
    }

    @Test
    void aWrongPasswordGivesAPlainError() throws Exception {
        Account account = signUp();

        mvc.perform(json(post("/api/auth/login"), credentials(account.alias(), "wrong")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("Invalid username or password"));
    }

    @Test
    void aPostBelongsToTheLoggedInUserWhateverTheRequestSays() throws Exception {
        Account owner = signUp();
        Account attacker = signUp();
        int postId = createPost(owner, "{\"whatHappened\":\"original\"}");

        // Sending another user's alias and post id must create a new post, not change theirs.
        String body = "{\"id\":" + postId + ",\"userAlias\":\"" + owner.alias() + "\",\"whatHappened\":\"hacked\"}";
        mvc.perform(as(attacker, json(post("/api/posts"), body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id", not(postId)))
                .andExpect(jsonPath("$.userAlias").value(attacker.alias()));
        mvc.perform(as(owner, get("/api/posts/{id}", postId)))
                .andExpect(jsonPath("$.whatHappened").value("original"))
                .andExpect(jsonPath("$.userAlias").value(owner.alias()));
    }

    @Test
    void onlyTheOwnerCanDeleteAPost() throws Exception {
        Account owner = signUp();
        Account attacker = signUp();
        int postId = createPost(owner, "{\"whatHappened\":\"mine\"}");

        mvc.perform(as(attacker, delete("/api/posts/{id}", postId)).param("alias", owner.alias()))
                .andExpect(status().isForbidden());
        mvc.perform(as(owner, delete("/api/posts/{id}", postId))).andExpect(status().isOk());
        mvc.perform(as(owner, get("/api/posts/{id}", postId))).andExpect(status().isNotFound());
    }

    @Test
    void commentsAreSavedUnderTheLoggedInUserAndPublicToRead() throws Exception {
        Account owner = signUp();
        Account reader = signUp();
        int postId = createPost(owner, "{\"whatHappened\":\"mine\"}");

        mvc.perform(as(reader, json(post("/api/posts/{id}/comments", postId), "{\"content\":\"thanks\"}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userAlias").value(reader.alias()));
        mvc.perform(get("/api/posts/{id}/comments", postId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].content").value("thanks"));
    }

    @Test
    void nobodyCanChangeAnotherAccount() throws Exception {
        Account victim = signUp();
        Account attacker = signUp();

        mvc.perform(as(attacker, json(put("/api/users/{alias}/profile", victim.alias()), "{\"bio\":\"hacked\"}"))
                .param("currentUserAlias", victim.alias())).andExpect(status().isForbidden());
        mvc.perform(as(attacker, put("/api/users/{alias}/alias", victim.alias()))
                .param("newAlias", newAlias())).andExpect(status().isForbidden());
    }

    @Test
    void savingOnePartOfTheProfileKeepsTheRest() throws Exception {
        Account account = signUp();

        mvc.perform(as(account, json(put("/api/users/{alias}/profile", account.alias()), "{\"bio\":\"hello\"}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bio").value("hello"))
                .andExpect(jsonPath("$.profileVisible").value(true));
        mvc.perform(as(account, json(put("/api/users/{alias}/profile", account.alias()), "{\"profileVisible\":false}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bio").value("hello"))
                .andExpect(jsonPath("$.profileVisible").value(false))
                .andExpect(jsonPath("$.allowAiAnalysis").value(true));
    }

    @Test
    void aLoginKeepsWorkingAfterTheUsernameChanges() throws Exception {
        Account account = signUp();
        String renamed = newAlias();

        mvc.perform(as(account, put("/api/users/{alias}/alias", account.alias())).param("newAlias", renamed))
                .andExpect(status().isOk());

        mvc.perform(as(account, json(post("/api/posts"), "{\"whatHappened\":\"after rename\"}")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userAlias").value(renamed));
    }

    @Test
    void invalidRequestsDoNotLeakServerDetails() throws Exception {
        Account account = signUp();

        mvc.perform(as(account, json(post("/api/posts"), "{broken")))
                .andExpect(status().isBadRequest())
                .andExpect(content().string(not(containsString("Exception"))));
        mvc.perform(as(account, get("/api/does-not-exist"))).andExpect(status().isNotFound());
    }

    private Account signUp() throws Exception {
        String alias = newAlias();
        String response = mvc.perform(json(post("/api/auth/signup"), credentials(alias, "password")))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return new Account(alias, JsonPath.read(response, "$.token"));
    }

    private int createPost(Account account, String body) throws Exception {
        String response = mvc.perform(as(account, json(post("/api/posts"), body)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(response, "$.id");
    }

    private static MockHttpServletRequestBuilder as(Account account, MockHttpServletRequestBuilder request) {
        return request.header("Authorization", "Bearer " + account.token());
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static String credentials(String alias, String password) {
        return "{\"alias\":\"" + alias + "\",\"password\":\"" + password + "\"}";
    }

    private static String newAlias() {
        return "user-" + UUID.randomUUID().toString().substring(0, 8);
    }
}
