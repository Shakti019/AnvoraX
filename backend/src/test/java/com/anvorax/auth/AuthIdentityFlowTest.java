package com.anvorax.auth;

import com.anvorax.identity.repository.AnonymousIdentityRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * End-to-end cover for the first roadmap milestone: register, log in, switch
 * identity, and confirm the anonymous face does not leak the real account.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AuthIdentityFlowTest {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private AnonymousIdentityRepository anonymousIdentityRepository;

	private JsonNode register(String email, String username) throws Exception {
		String body = """
				{"email":"%s","username":"%s","password":"Passw0rd!"}""".formatted(email, username);
		String response = mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON).content(body))
				.andExpect(status().isCreated())
				.andReturn().getResponse().getContentAsString();
		return objectMapper.readTree(response).get("data");
	}

	private String switchTo(String accessToken, String mode) throws Exception {
		String response = mockMvc.perform(post("/api/v1/identity/switch")
						.header("Authorization", "Bearer " + accessToken)
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"mode":"%s"}""".formatted(mode)))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.mode").value(mode))
				.andReturn().getResponse().getContentAsString();
		return objectMapper.readTree(response).get("data").get("accessToken").asText();
	}

	@Test
	void registeringStartsAPublicSessionWithNoAnonymousIdentityYet() throws Exception {
		JsonNode data = register("newcomer@anvorax.test", "newcomer");

		assertThat(data.get("mode").asText()).isEqualTo("PUBLIC");
		assertThat(data.get("accessToken").asText()).isNotBlank();
		assertThat(data.get("refreshToken").asText()).isNotBlank();
		// Lazy creation: nothing in the mapping table until this user goes anonymous.
		UUID userId = UUID.fromString(data.get("user").get("id").asText());
		assertThat(anonymousIdentityRepository.findByUserId(userId)).isEmpty();
	}

	@Test
	void switchingToAnonymousHidesTheRealAccountButKeepsTheSessionValid() throws Exception {
		JsonNode session = register("switcher@anvorax.test", "switcher");
		String publicToken = session.get("accessToken").asText();

		mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + publicToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.mode").value("PUBLIC"))
				.andExpect(jsonPath("$.data.email").value("switcher@anvorax.test"))
				.andExpect(jsonPath("$.data.username").value("switcher"));

		String anonymousToken = switchTo(publicToken, "ANONYMOUS");

		mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + anonymousToken))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.data.mode").value("ANONYMOUS"))
				// The real identity must not be reachable through the alias.
				.andExpect(jsonPath("$.data.email").doesNotExist())
				.andExpect(jsonPath("$.data.username").doesNotExist())
				.andExpect(jsonPath("$.data.handle").isNotEmpty());
	}

	@Test
	void theAliasIsStableAcrossRepeatedSwitches() throws Exception {
		JsonNode session = register("stable@anvorax.test", "stable");
		String publicToken = session.get("accessToken").asText();

		String firstHandle = handleOf(switchTo(publicToken, "ANONYMOUS"));
		switchTo(publicToken, "PUBLIC");
		String secondHandle = handleOf(switchTo(publicToken, "ANONYMOUS"));

		assertThat(firstHandle).isEqualTo(secondHandle);
	}

	private String handleOf(String accessToken) throws Exception {
		String response = mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + accessToken))
				.andExpect(status().isOk())
				.andReturn().getResponse().getContentAsString();
		return objectMapper.readTree(response).get("data").get("handle").asText();
	}

	@Test
	void refreshTokensRotateSoAStolenTokenCannotBeReplayed() throws Exception {
		JsonNode session = register("rotator@anvorax.test", "rotator");
		String originalRefresh = session.get("refreshToken").asText();

		mockMvc.perform(post("/api/v1/auth/refresh")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"refreshToken":"%s"}""".formatted(originalRefresh)))
				.andExpect(status().isOk());

		// The consumed token is now revoked.
		mockMvc.perform(post("/api/v1/auth/refresh")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"refreshToken":"%s"}""".formatted(originalRefresh)))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("EXPIRED_REFRESH_TOKEN"));
	}

	@Test
	void duplicateEmailIsRejected() throws Exception {
		register("dupe@anvorax.test", "dupeone");

		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"dupe@anvorax.test","username":"dupetwo","password":"Passw0rd!"}"""))
				.andExpect(status().isConflict())
				.andExpect(jsonPath("$.code").value("DUPLICATE_RESOURCE"));
	}

	@Test
	void weakPasswordIsRejectedWithFieldLevelDetail() throws Exception {
		mockMvc.perform(post("/api/v1/auth/register")
						.contentType(MediaType.APPLICATION_JSON)
						.content("""
								{"email":"weak@anvorax.test","username":"weak","password":"short"}"""))
				.andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("VALIDATION_FAILED"))
				.andExpect(jsonPath("$.fieldErrors.password").isNotEmpty());
	}

	@Test
	void protectedEndpointsRejectAnonymousCallers() throws Exception {
		mockMvc.perform(get("/api/v1/users/me"))
				.andExpect(status().isUnauthorized())
				.andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
	}
}
