package MbemX2.example.JobForMe;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

// Must use the "test" profile (in-memory H2). Without it the default "dev" profile connects to
// the local development PostgreSQL database, where ddl-auto: update changes the schema.
@SpringBootTest
@ActiveProfiles("test")
class JobForMeApplicationTests {

	@Test
	void contextLoads() {
	}

}
