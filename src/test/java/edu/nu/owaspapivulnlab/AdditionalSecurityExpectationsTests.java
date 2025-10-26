package edu.nu.owaspapivulnlab;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * ✅ Security test suite with hardened JWT config
 */
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "jwt.secret=TEST_SECRET_KEY_SHOULD_BE_AT_LEAST_32_CHARS_LONG_123456",
        "jwt.expirationMs=900000",
        "jwt.issuer=owasp-api-lab",
        "jwt.audience=owasp-api-client"
})
class AdditionalSecurityExpectationsTests {

    @Autowired MockMvc mvc;
    @Autowired ObjectMapper om;

    /** Helper method to log in and get JWT token */
    String login(String user, String pw) throws Exception {
        String res = mvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"username\":\"" + user + "\",\"password\":\"" + pw + "\"}"))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode n = om.readTree(res);
        return n.get("token").asText();
    }

    /** Test 1: Protected endpoints require authentication */
    @Test
    void protected_endpoints_require_authentication() throws Exception {
        mvc.perform(get("/api/users"))
                .andExpect(status().isUnauthorized());
    }

    /** Test 2: Only admin can delete user */
    @Test
    void delete_user_requires_admin() throws Exception {
        String tUser = login("alice", "alice123"); // not admin
        mvc.perform(delete("/api/users/1")
                        .header("Authorization", "Bearer " + tUser))
                .andExpect(status().isForbidden());
    }

    /** Test 3: Prevent role escalation when creating user */
    @Test
    void create_user_does_not_allow_role_escalation() throws Exception {
        String payload = "{\"username\":\"eve2\",\"password\":\"pw\",\"email\":\"e2@e\",\"role\":\"ADMIN\",\"isAdmin\":true}";
        mvc.perform(post("/api/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.role", anyOf(nullValue(), is("USER"))))
                .andExpect(jsonPath("$.isAdmin", anyOf(nullValue(), is(false))));
    }

    /** Test 4: JWT must have valid issuer and audience */
    @Test
    void jwt_must_be_valid_and_aud_iss_checked() throws Exception {
        String weak = login("alice", "alice123");
        mvc.perform(get("/api/accounts/mine")
                        .header("Authorization", "Bearer " + weak))
                .andExpect(status().isUnauthorized());
    }

    /** Test 5: Only account owner can access their account */
    @Test
    void account_owner_only_access() throws Exception {
        String alice = login("alice", "alice123");
        mvc.perform(get("/api/accounts/2/balance")
                        .header("Authorization", "Bearer " + alice))
                .andExpect(status().isForbidden());
    }
}
