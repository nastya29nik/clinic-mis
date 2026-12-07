package com.clinic.mis;

import org.springframework.boot.SpringApplication;

public class TestClinicMisApplication {

	public static void main(String[] args) {
		SpringApplication.from(ClinicMisApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
