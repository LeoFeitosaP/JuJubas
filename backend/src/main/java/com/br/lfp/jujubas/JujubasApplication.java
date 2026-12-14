package com.br.lfp.jujubas;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class JujubasApplication {

	public static void main(String[] args) {
		SpringApplication.run(JujubasApplication.class, args);
	}

}
