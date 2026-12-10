package com.example.darija.integration;

import com.example.darija.testsupport.StubLlmClient;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.util.FileSystemUtils;

/**
 * Base class for full-stack tests: real Spring Security + SQLite file, stub LLM, MockMvc.
 *
 * <p>Each Spring context gets its own SQLite file inside one JVM-wide temporary directory. A per-class
 * {@code @TempDir} is deliberately not used here: Spring caches contexts across test classes, so a
 * context could outlive a deleted per-class directory.
 */
@SpringBootTest(properties = {
        "app.llm.provider=stub",
        "app.security.seed-user.username=tester",
        "app.security.seed-user.password=Passw0rd!!"
})
@AutoConfigureMockMvc
public abstract class AbstractApiTest {

    protected static final String SEED_USER = "tester";
    protected static final String SEED_PASSWORD = "Passw0rd!!";

    private static final Path DB_DIR = createTempDir();

    private static Path createTempDir() {
        try {
            Path dir = Files.createTempDirectory("darija-test-db");
            Runtime.getRuntime().addShutdownHook(new Thread(() -> FileSystemUtils.deleteRecursively(dir.toFile())));
            return dir;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void sqliteFile(DynamicPropertyRegistry registry) {
        String url = "jdbc:sqlite:" + DB_DIR.resolve("app-" + UUID.randomUUID() + ".db");
        registry.add("spring.datasource.url", () -> url);
    }

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected StubLlmClient llm;

    @BeforeEach
    void resetStub() {
        llm.reset();
    }
}
