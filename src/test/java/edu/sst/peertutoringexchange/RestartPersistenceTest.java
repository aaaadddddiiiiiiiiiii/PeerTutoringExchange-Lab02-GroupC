package edu.sst.peertutoringexchange;

import static org.assertj.core.api.Assertions.assertThat;

import edu.sst.peertutoringexchange.dto.TutorProfileCreateRequest;
import edu.sst.peertutoringexchange.dto.TutoringOfferCreateRequest;
import edu.sst.peertutoringexchange.service.TutorProfileService;
import edu.sst.peertutoringexchange.service.TutoringOfferService;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.context.ConfigurableApplicationContext;

/** Starts the application twice on the same database file. */
class RestartPersistenceTest {

    @TempDir
    Path dir;

    private ConfigurableApplicationContext start() {
        return SpringApplication.run(PeerTutoringExchangeApplication.class,
                "--server.port=0", "--spring.datasource.url=jdbc:h2:file:" + dir.resolve("restart").toAbsolutePath());
    }

    @Test
    void recordsSurviveARestart() {
        Long tutorId;
        try (ConfigurableApplicationContext app = start()) {
            tutorId = app.getBean(TutorProfileService.class).create(new TutorProfileCreateRequest(
                    "Asha Rao", "asha@example.test", "Teaches Java to beginners", List.of("java"))).id();
            app.getBean(TutoringOfferService.class).create(new TutoringOfferCreateRequest(
                    "Java collections practice", "Beginner exercises", List.of("collections"), tutorId));
        }
        try (ConfigurableApplicationContext app = start()) {
            assertThat(app.getBean(TutorProfileService.class).findById(tutorId).tags()).containsExactly("java");
            assertThat(app.getBean(TutoringOfferService.class).findByOwnerId(tutorId)).hasSize(1);
        }
    }
}
