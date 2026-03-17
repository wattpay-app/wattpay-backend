package com.wattpay.wattpay_backend;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@EnableScheduling
@SpringBootApplication
public class WattpayBackendApplication {

	public static void main(String[] args) {
		SpringApplication.run(WattpayBackendApplication.class, args);
	}

}
