package com.mockmate.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeAll;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.DockerClientFactory;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.utility.DockerImageName;

import com.mockmate.ai.Json;
import com.mockmate.resume.ResumeFileStore;

/**
 * Starts a real PostgreSQL in Docker and the whole app on a random port. The container is shared by every test
 * class. Each test makes its own users, so tests never touch each other's data.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class ApiTestBase {
    public static final String PASSWORD = "blue tiffin at 7am";

    private static final boolean DOCKER = DockerClientFactory.instance().isDockerAvailable();
    private static final GenericContainer<?> POSTGRES = DOCKER ? startPostgres() : null;
    private static final Path FILES = tempDir();

    private static final String SCORES = "{\"correctness\":7,\"depth\":7,\"clarity\":7}";
    private static final String FEEDBACK =
            "{\"went_well\":[\"Clear\"],\"improve\":[\"Add an example\"],\"better_answer_outline\":\"Say what you built.\"}";
    private static final String COUNTS =
            "SELECT (SELECT count(*) FROM users WHERE id = u.id) AS users, "
                    + "(SELECT count(*) FROM resumes WHERE user_id = u.id) AS resumes, "
                    + "(SELECT count(*) FROM claims c JOIN resumes r ON r.id = c.resume_id WHERE r.user_id = u.id) AS claims, "
                    + "(SELECT count(*) FROM sessions WHERE user_id = u.id) AS sessions, "
                    + "(SELECT count(*) FROM turns t JOIN sessions s ON s.id = t.session_id WHERE s.user_id = u.id) AS turns, "
                    + "(SELECT count(*) FROM claim_status cs JOIN sessions s ON s.id = cs.session_id WHERE s.user_id = u.id) AS claim_results, "
                    + "(SELECT count(*) FROM session_usage WHERE user_id = u.id) AS usage_days "
                    + "FROM (SELECT CAST(? AS uuid) AS id) u";

    public record Reply(int status, String body, String cookie) {
        public Map<String, Object> json() {
            return Json.parseModelObject(body);
        }
    }

    public record Account(UUID id, String email, String password, String cookie) {}

    public record Seeded(UUID resumeId, String fileRef, UUID claimId, UUID doneSession, UUID activeSession, UUID turnId) {}

    @Value("${local.server.port}")
    private int port;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected ResumeFileStore store;

    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();

    @BeforeAll
    static void needDocker() {
        assumeTrue(DOCKER, "Docker is not running, so these database tests are skipped.");
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> "jdbc:postgresql://" + POSTGRES.getHost() + ":"
                + POSTGRES.getMappedPort(5432) + "/mockmate");
        registry.add("spring.datasource.username", () -> "test");
        registry.add("spring.datasource.password", () -> "test");
        registry.add("mockmate.auth.jwt-secret", () -> "integration-test-secret-that-is-long-enough-123456");
        registry.add("mockmate.version", () -> "test");
        registry.add("mockmate.resume.storage-dir", FILES::toString);
    }

    private static GenericContainer<?> startPostgres() {
        GenericContainer<?> container = new GenericContainer<>(DockerImageName.parse("postgres:16-alpine"))
                .withEnv("POSTGRES_USER", "test")
                .withEnv("POSTGRES_PASSWORD", "test")
                .withEnv("POSTGRES_DB", "mockmate")
                .withExposedPorts(5432)
                .waitingFor(Wait.forLogMessage(".*database system is ready to accept connections.*\\s", 2));
        container.start();
        return container;
    }

    private static Path tempDir() {
        try {
            return Files.createTempDirectory("mockmate-test-files");
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // ----- calling the API -----

    /** cookie looks like "mm_session=..." or is null for a visitor who is not logged in. */
    protected Reply call(String method, String path, String cookie, String json) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1" + path))
                .version(HttpClient.Version.HTTP_1_1)
                .timeout(Duration.ofSeconds(60));
        if (json != null) {
            request.header("Content-Type", "application/json");
        }
        if (cookie != null) {
            request.header("Cookie", cookie);
        }
        request.method(method, json == null
                ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));
        try {
            HttpResponse<String> response = http.send(request.build(), HttpResponse.BodyHandlers.ofString());
            String cookieOut = response.headers().firstValue("Set-Cookie").map(v -> v.split(";", 2)[0]).orElse(null);
            return new Reply(response.statusCode(), response.body(), cookieOut);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }

    protected Account newAccount() {
        String email = "user-" + UUID.randomUUID() + "@example.com";
        Reply registered = call("POST", "/auth/register", null,
                "{\"email\":\"" + email + "\",\"password\":\"" + PASSWORD + "\",\"acceptTerms\":true}");
        assertThat(registered.status()).as("register").isEqualTo(201);
        return login(email, PASSWORD);
    }

    protected Account login(String email, String password) {
        Reply reply = call("POST", "/auth/login", null,
                "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");
        assertThat(reply.status()).as("login").isEqualTo(200);
        UUID id = jdbc.queryForObject("SELECT id FROM users WHERE email = ?", UUID.class, email);
        return new Account(id, email, password, reply.cookie());
    }

    // ----- seeding and counting -----

    /** A confirmed resume with a real file, one claim, one finished session with a turn and one running session. */
    protected Seeded seed(Account owner) {
        UUID resume = UUID.randomUUID();
        UUID claim = UUID.randomUUID();
        UUID done = UUID.randomUUID();
        UUID active = UUID.randomUUID();
        UUID turn = UUID.randomUUID();
        String ref = store.save("%PDF-1.7 test file".getBytes(StandardCharsets.US_ASCII));

        jdbc.update("INSERT INTO resumes (id, user_id, file_ref, source, parse_status, confirmed, confirmed_at) "
                + "VALUES (?, ?, ?, 'upload', 'parsed', true, now())", resume, owner.id(), ref);
        jdbc.update("INSERT INTO claims (id, resume_id, text, kind) VALUES (?, ?, 'Built a REST API', 'project')",
                claim, resume);
        jdbc.update("INSERT INTO sessions (id, user_id, resume_id, round_type, difficulty, status, state, turn_cap, "
                + "local_date, overall_score, ended_at) VALUES (?, ?, ?, 'hr', 'beginner', 'completed', 'COMPLETED', "
                + "16, current_date, 7.0, now())", done, owner.id(), resume);
        jdbc.update("INSERT INTO sessions (id, user_id, resume_id, round_type, difficulty, status, state, turn_cap, "
                + "local_date) VALUES (?, ?, ?, 'hr', 'beginner', 'active', 'AWAITING_ANSWER', 16, current_date)",
                active, owner.id(), resume);
        jdbc.update("INSERT INTO turns (id, session_id, seq, plan_index, question, answer, eval_status, scores, "
                + "reason, feedback, topic_tags) VALUES (?, ?, 1, 0, 'Tell me about yourself?', 'I build things.', "
                + "'scored', CAST(? AS jsonb), 'Clear enough.', CAST(? AS jsonb), ARRAY['Communication']::text[])",
                turn, done, SCORES, FEEDBACK);
        jdbc.update("INSERT INTO claim_status (session_id, claim_id, status, evidence) "
                + "VALUES (?, ?, 'supported', 'I built it myself.')", done, claim);
        return new Seeded(resume, ref, claim, done, active, turn);
    }

    /** How many rows this user has in each table. Still works after the user is deleted. */
    protected Map<String, Object> counts(UUID userId) {
        return jdbc.queryForMap(COUNTS, userId);
    }
}