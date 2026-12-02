package com.foodordering.onlineorderservice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class OrderPersistenceIntegrationTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Test
	void commitsNewOrderBeforeReturningCreated() throws Exception {
		UUID orderId = UUID.randomUUID();

		mockMvc.perform(post("/api/v1/orders")
				.contentType(MediaType.APPLICATION_JSON)
				.content(orderJson(orderId, 2)))
				.andExpect(status().isCreated());

		assertEquals(1, countOrders(orderId));
	}

	@Test
	void returnsOkForEquivalentPayloadWithDifferentKeyOrderAndWhitespace() throws Exception {
		UUID orderId = UUID.randomUUID();

		mockMvc.perform(post("/api/v1/orders")
				.contentType(MediaType.APPLICATION_JSON)
				.content(orderJson(orderId, 2)))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/api/v1/orders")
				.contentType(MediaType.APPLICATION_JSON)
				.content(equivalentOrderJson(orderId)))
				.andExpect(status().isOk());

		assertEquals(1, countOrders(orderId));
	}

	@Test
	void returnsConflictForDifferentContentWithExistingOrderId() throws Exception {
		UUID orderId = UUID.randomUUID();

		mockMvc.perform(post("/api/v1/orders")
				.contentType(MediaType.APPLICATION_JSON)
				.content(orderJson(orderId, 2)))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/api/v1/orders")
				.contentType(MediaType.APPLICATION_JSON)
				.content(orderJson(orderId, 3)))
				.andExpect(status().isConflict());

		assertEquals(1, countOrders(orderId));
	}

	private int countOrders(UUID orderId) {
		return jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM orders WHERE order_id = ?",
				Integer.class,
				orderId);
	}

	private String orderJson(UUID orderId, int quantity) {
		return """
				{
				  "schemaVersion": 1,
				  "orderId": "%s",
				  "orderType": "ONLINE",
				  "submittedAt": "2026-12-02T10:00:00Z",
				  "items": [{"productId": "burger", "quantity": %d}]
				}
				""".formatted(orderId, quantity);
	}

	private String equivalentOrderJson(UUID orderId) {
		return """
				{"items":[{"quantity":2,"productId":"burger"}],"submittedAt":"2026-12-02T10:00:00Z",
				 "orderType":"ONLINE","orderId":"%s","schemaVersion":1}
				""".formatted(orderId);
	}
}
