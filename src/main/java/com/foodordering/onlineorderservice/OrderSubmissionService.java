package com.foodordering.onlineorderservice;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.JsonNode;

@Service
public class OrderSubmissionService {

	private final JdbcTemplate jdbcTemplate;
	private final CanonicalPayloadHasher payloadHasher;

	public OrderSubmissionService(JdbcTemplate jdbcTemplate, CanonicalPayloadHasher payloadHasher) {
		this.jdbcTemplate = jdbcTemplate;
		this.payloadHasher = payloadHasher;
	}

	@Transactional
	public OrderSubmissionResult submit(JsonNode order) {
		UUID orderId = UUID.fromString(order.get("orderId").stringValue());
		String payloadHash = payloadHasher.hash(order);
		List<String> existingHashes = jdbcTemplate.query(
				"SELECT payload_sha256 FROM orders WHERE order_id = ?",
				(resultSet, rowNumber) -> resultSet.getString("payload_sha256"),
				orderId);

		if (!existingHashes.isEmpty()) {
			if (payloadHash.equals(existingHashes.get(0))) {
				return OrderSubmissionResult.EQUIVALENT_REPLAY;
			}
			throw new ResponseStatusException(HttpStatus.CONFLICT,
					"orderId is already associated with different order content.");
		}

		jdbcTemplate.update("""
				INSERT INTO orders (order_id, order_type, submitted_at, payload, payload_sha256)
				VALUES (?, ?, ?, CAST(? AS JSONB), ?)
				""",
				orderId,
				order.get("orderType").stringValue(),
				OffsetDateTime.parse(order.get("submittedAt").stringValue()),
				order.toString(),
				payloadHash);

		return OrderSubmissionResult.CREATED;
	}
}
