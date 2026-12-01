package com.cookingplastic.triskeledu.eureka;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

// BKD-08: registro de servicios. Cada microservicio y el gateway se anotan aquí con su nombre al encender;
// el gateway enruta a "lb://ms-usuarios" sin conocer la IP ni el puerto del contenedor
@SpringBootApplication
@EnableEurekaServer
public class EurekaServerApplication {

	public static void main(String[] args) {
		SpringApplication.run(EurekaServerApplication.class, args);
	}

}
