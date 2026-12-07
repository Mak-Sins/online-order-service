package com.foodordering.onlineorderservice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest
@AutoConfigureMockMvc
class OrderPersistenceIntegrationTests {

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private JdbcTemplate jdbcTemplate;

	@Autowired
	private MeterRegistry meterRegistry;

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

	@Test
	void recordsCreatedReplayAndConflictPersistenceOutcomes() throws Exception {
		UUID orderId = UUID.randomUUID();
		double createdBefore = persistenceOutcome(
				OrderPersistenceMetrics.Outcome.CREATED,
				OrderPersistenceMetrics.FailureCategory.NONE);
		double replayBefore = persistenceOutcome(
				OrderPersistenceMetrics.Outcome.EQUIVALENT_REPLAY,
				OrderPersistenceMetrics.FailureCategory.NONE);
		double conflictBefore = persistenceOutcome(
				OrderPersistenceMetrics.Outcome.CONFLICT,
				OrderPersistenceMetrics.FailureCategory.ORDER_ID_CONFLICT);
		long durationBefore = persistenceAttemptCount();

		mockMvc.perform(post("/api/v1/orders")
				.contentType(MediaType.APPLICATION_JSON)
				.content(orderJson(orderId, 2)))
				.andExpect(status().isCreated());

		mockMvc.perform(post("/api/v1/orders")
				.contentType(MediaType.APPLICATION_JSON)
				.content(equivalentOrderJson(orderId)))
				.andExpect(status().isOk());

		mockMvc.perform(post("/api/v1/orders")
				.contentType(MediaType.APPLICATION_JSON)
				.content(orderJson(orderId, 3)))
				.andExpect(status().isConflict());

		assertEquals(createdBefore + 1, persistenceOutcome(
				OrderPersistenceMetrics.Outcome.CREATED,
				OrderPersistenceMetrics.FailureCategory.NONE));
		assertEquals(replayBefore + 1, persistenceOutcome(
				OrderPersistenceMetrics.Outcome.EQUIVALENT_REPLAY,
				OrderPersistenceMetrics.FailureCategory.NONE));
		assertEquals(conflictBefore + 1, persistenceOutcome(
				OrderPersistenceMetrics.Outcome.CONFLICT,
				OrderPersistenceMetrics.FailureCategory.ORDER_ID_CONFLICT));
		assertEquals(durationBefore + 3, persistenceAttemptCount());
		assertEquals(1, countOrders(orderId));
	}

	@Test
	void resolvesConcurrentEquivalentSubmissionsWithoutServerErrors() throws Exception {
		UUID orderId = UUID.randomUUID();
		installInsertDelay();

		try {
			List<Integer> responseStatuses = submitConcurrently(
					orderJson(orderId, 2),
					orderJson(orderId, 2));

			assertEquals(1, responseStatuses.stream().filter(status -> status == 201).count());
			assertEquals(1, responseStatuses.stream().filter(status -> status == 200).count());
			assertEquals(1, countOrders(orderId));
		} finally {
			removeInsertDelay();
		}
	}

	@Test
	void resolvesConcurrentConflictingSubmissionsWithoutServerErrors() throws Exception {
		UUID orderId = UUID.randomUUID();
		installInsertDelay();

		try {
			List<Integer> responseStatuses = submitConcurrently(
					orderJson(orderId, 2),
					orderJson(orderId, 3));

			assertEquals(1, responseStatuses.stream().filter(status -> status == 201).count());
			assertEquals(1, responseStatuses.stream().filter(status -> status == 409).count());
			assertTrue(responseStatuses.stream().allMatch(status -> status == 201 || status == 409));
			assertEquals(1, countOrders(orderId));
		} finally {
			removeInsertDelay();
		}
	}

	private List<Integer> submitConcurrently(String... orderJsonBodies) throws Exception {
		ExecutorService executor = Executors.newFixedThreadPool(orderJsonBodies.length);
		CountDownLatch ready = new CountDownLatch(orderJsonBodies.length);
		CountDownLatch start = new CountDownLatch(1);
		try {
			List<Future<Integer>> responses = new ArrayList<>();
			for (String body : orderJsonBodies) {
				responses.add(executor.submit(() -> {
					ready.countDown();
					start.await();
					MvcResult result = mockMvc.perform(post("/api/v1/orders")
							.contentType(MediaType.APPLICATION_JSON)
							.content(body))
							.andReturn();
					return result.getResponse().getStatus();
				}));
			}
			ready.await();
			start.countDown();
			List<Integer> statuses = new ArrayList<>();
			for (Future<Integer> response : responses) {
				statuses.add(response.get());
			}
			return statuses;
		} finally {
			executor.shutdownNow();
		}
	}

	private void installInsertDelay() {
		jdbcTemplate.execute("""
				CREATE OR REPLACE FUNCTION delay_order_insert() RETURNS trigger
				LANGUAGE plpgsql AS $$
				BEGIN
					PERFORM pg_sleep(0.5);
					RETURN NEW;
				END;
				$$
				""");
		jdbcTemplate.execute("""
				CREATE TRIGGER delay_order_insert_trigger
				BEFORE INSERT ON orders
				FOR EACH ROW EXECUTE FUNCTION delay_order_insert()
				""");
	}

	private void removeInsertDelay() {
		jdbcTemplate.execute("DROP TRIGGER IF EXISTS delay_order_insert_trigger ON orders");
		jdbcTemplate.execute("DROP FUNCTION IF EXISTS delay_order_insert()");
	}

	private int countOrders(UUID orderId) {
		return jdbcTemplate.queryForObject(
				"SELECT COUNT(*) FROM orders WHERE order_id = ?",
				Integer.class,
				orderId);
	}

	private double persistenceOutcome(
			OrderPersistenceMetrics.Outcome outcome,
			OrderPersistenceMetrics.FailureCategory failureCategory) {
		Counter counter = meterRegistry.find(OrderPersistenceMetrics.PERSISTENCE_COUNTER)
				.tags(
						"order_type", "online",
						"outcome", outcome.label(),
						"failure_category", failureCategory.label())
				.counter();
		return counter == null ? 0 : counter.count();
	}

	private long persistenceAttemptCount() {
		Timer timer = meterRegistry.find(OrderPersistenceMetrics.PERSISTENCE_DURATION)
				.tag("order_type", "online")
				.timer();
		return timer == null ? 0 : timer.count();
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
