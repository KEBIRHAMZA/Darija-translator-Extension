package com.example.darija.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.env.MockEnvironment;

class SqliteDirectoryEnvironmentPostProcessorTest {

    private final SqliteDirectoryEnvironmentPostProcessor processor = new SqliteDirectoryEnvironmentPostProcessor();

    @TempDir
    Path tmp;

    @Test
    void createsMissingParentDirectory() {
        Path db = tmp.resolve("nested/data/app.db");
        MockEnvironment env = new MockEnvironment().withProperty("spring.datasource.url", "jdbc:sqlite:" + db);

        processor.postProcessEnvironment(env, null);

        assertThat(Files.isDirectory(db.getParent())).isTrue();
        assertThat(Files.exists(db)).isFalse();
    }

    @Test
    void ignoresQueryStringAndNonSqliteUrls() {
        Path db = tmp.resolve("other/app.db");
        processor.postProcessEnvironment(
                new MockEnvironment().withProperty("spring.datasource.url", "jdbc:sqlite:" + db + "?mode=rwc"), null);
        assertThat(Files.isDirectory(db.getParent())).isTrue();

        Path untouched = tmp.resolve("untouched");
        processor.postProcessEnvironment(
                new MockEnvironment().withProperty("spring.datasource.url", "jdbc:h2:" + untouched + "/x"), null);
        assertThat(Files.exists(untouched)).isFalse();
    }
}
