package com.br.lfp.jujubas;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

import java.security.SecureRandom;
import java.util.Base64;

@SpringBootTest
class JujubasApplicationTests {

	@DynamicPropertySource
	static void configureTestJwtSecret(DynamicPropertyRegistry registry) {
		byte[] bytes = new byte[32];
		new SecureRandom().nextBytes(bytes);
		registry.add("app.security.jwt.secret", () -> Base64.getEncoder().encodeToString(bytes));
	}

	@Test
	void contextLoads() {
	}

}
