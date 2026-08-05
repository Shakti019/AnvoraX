package com.anvorax.common.health;

import com.anvorax.common.health.HealthService.DatabaseHealthReport;
import com.anvorax.common.health.HealthService.DatabaseStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class HealthControllerTest {

	@Autowired
	private MockMvc mockMvc;

	@MockitoBean
	private HealthService healthService;

	@Test
	void reportsBothDatastoresWithoutRequiringAuthentication() throws Exception {
		given(healthService.checkAll()).willReturn(new DatabaseHealthReport(
				DatabaseStatus.up("PostgreSQL", "Connected to Supabase PostgreSQL"),
				DatabaseStatus.up("MongoDB", "Connected to MongoDB Atlas")));

		mockMvc.perform(get("/api/v1/health/db"))
				.andExpect(status().isOk())
				.andExpect(jsonPath("$.postgres.connected").value(true))
				.andExpect(jsonPath("$.mongo.connected").value(true));
	}

	@Test
	void returnsServiceUnavailableWhenADatastoreIsDown() throws Exception {
		given(healthService.checkAll()).willReturn(new DatabaseHealthReport(
				DatabaseStatus.up("PostgreSQL", "Connected to Supabase PostgreSQL"),
				DatabaseStatus.down("MongoDB", "Connection refused")));

		mockMvc.perform(get("/api/v1/health/db"))
				.andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.mongo.connected").value(false));
	}
}
