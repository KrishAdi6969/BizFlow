package com.bizflow.bizflow;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;

@EnableAsync
@SpringBootApplication
public class BizflowApplication {

	public static void main(String[] args) {
		SpringApplication.run(BizflowApplication.class, args);
	}

}
