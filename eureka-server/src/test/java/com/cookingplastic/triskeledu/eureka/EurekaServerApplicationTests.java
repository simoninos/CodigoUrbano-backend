package com.cookingplastic.triskeledu.eureka;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.web.client.RestClient;

// BKD-08: el registro arranca y responde la lista de aplicaciones (vacía, nadie se ha registrado)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class EurekaServerApplicationTests {

	@LocalServerPort
	int puerto;

	@Test
	void elRegistroRespondeLaListaDeAplicaciones() {
		String lista = RestClient.create().get()
				.uri("http://localhost:" + puerto + "/eureka/apps")
				.header("Accept", "application/json")
				.retrieve().body(String.class);

		assertThat(lista).contains("applications");
	}

	@Test
	void saludUp() {
		String salud = RestClient.create().get().uri("http://localhost:" + puerto + "/actuator/health")
				.retrieve().body(String.class);

		assertThat(salud).contains("UP");
	}
}
