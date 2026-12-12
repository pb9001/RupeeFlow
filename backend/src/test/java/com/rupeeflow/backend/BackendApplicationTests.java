package com.rupeeflow.backend;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties={
	"spring.datasource.url=jdbc:h2:mem:rupeeflow;MODE=MySQL",
	"spring.datasource.driver-class-name=org.h2.Driver",
	"spring.datasource.username=sa",
	"spring.datasource.password=",
	"spring.jpa.hibernate.ddl-auto=none",
	"JWT_SECRET=0123456789abcdef0123456789abcdef",
	"rupeeflow.jwt.secret=0123456789abcdef0123456789abcdef"
})
class BackendApplicationTests {

	@Test
	void contextLoads() {
	}

}
