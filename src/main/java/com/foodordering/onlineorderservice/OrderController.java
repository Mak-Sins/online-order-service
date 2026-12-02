package com.foodordering.onlineorderservice;

import java.util.Optional;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

	private final OrderRequestValidator validator;
	private final OrderSubmissionService submissionService;

	public OrderController(OrderRequestValidator validator, OrderSubmissionService submissionService) {
		this.validator = validator;
		this.submissionService = submissionService;
	}

	@PostMapping
	public ResponseEntity<Void> submit(@RequestBody JsonNode order) {
		Optional<String> validationError = validator.validateOnlineOrder(order);
		if (validationError.isPresent()) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, validationError.get());
		}

		OrderSubmissionResult result = submissionService.submit(order);
		HttpStatus status = result == OrderSubmissionResult.CREATED ? HttpStatus.CREATED : HttpStatus.OK;
		return ResponseEntity.status(status).build();
	}
}
