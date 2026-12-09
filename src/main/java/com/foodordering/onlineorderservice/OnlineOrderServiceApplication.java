package com.foodordering.onlineorderservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class OnlineOrderServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(OnlineOrderServiceApplication.class, args);
	}

}
