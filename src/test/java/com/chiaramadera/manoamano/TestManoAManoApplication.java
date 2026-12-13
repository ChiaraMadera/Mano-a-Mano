package com.chiaramadera.manoamano;

import org.springframework.boot.SpringApplication;

public class TestManoAManoApplication {

	public static void main(String[] args) {
		SpringApplication.from(ManoAManoApplication::main).with(TestcontainersConfiguration.class).run(args);
	}

}
