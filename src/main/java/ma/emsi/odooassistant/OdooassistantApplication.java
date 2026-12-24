package ma.emsi.odooassistant;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class OdooassistantApplication {

	public static void main(String[] args) {
		SpringApplication.run(OdooassistantApplication.class, args);
	}

}
