package com.chat.server.handler.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.auth.RegisterRequest;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.Gender;
import com.chat.common.enums.UserRole;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.server.model.NewUser;
import com.chat.server.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Locale;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mindrot.jbcrypt.BCrypt;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * Exercises {@link RegisterHandler} against a real PostgreSQL database.
 *
 * <p>The database is optional: without {@code TEST_DB_PASSWORD} (or when the database is
 * unreachable) every test is skipped instead of failing.
 */
class RegisterHandlerTest {
  private static final String DEFAULT_URL = "jdbc:postgresql://localhost:55433/registration_app";
  private static final String DEFAULT_USER = "registration_app";

  private final ObjectMapper mapper =
      JsonMapper.builder()
          .addModule(new JavaTimeModule())
          .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
          .build();

  private JdbcTemplate jdbc;
  private UserRepository repository;
  private RegisterHandler handler;
  private boolean databaseReady;

  @BeforeEach
  void setUp() {
    String password = System.getenv("TEST_DB_PASSWORD");
    if (password == null || password.isBlank()) {
      Assumptions.assumeTrue(false, "TEST_DB_PASSWORD is not set; skipping database tests");
      return;
    }

    DriverManagerDataSource dataSource =
        new DriverManagerDataSource(env("TEST_DB_URL", DEFAULT_URL), env("TEST_DB_USER", DEFAULT_USER), password);
    dataSource.setDriverClassName("org.postgresql.Driver");

    try (Connection connection = dataSource.getConnection()) {
      assertNotNull(connection);
    } catch (SQLException | RuntimeException exception) {
      Assumptions.assumeTrue(
          false, "PostgreSQL is not reachable; skipping database tests: " + exception.getMessage());
      return;
    }

    jdbc = new JdbcTemplate(dataSource);
    repository = new UserRepository(jdbc);
    handler = new RegisterHandler(mapper, repository);
    jdbc.update("DELETE FROM users WHERE username LIKE 'junit\\_%' ESCAPE '\\'");
    databaseReady = true;
  }

  @AfterEach
  void cleanUp() {
    if (!databaseReady) {
      return;
    }
    jdbc.update("DELETE FROM users WHERE username LIKE 'junit\\_%' ESCAPE '\\'");
  }

  @Test
  void registersValidAccountAndStoresBcryptHash() throws Exception {
    String username = newUsername();
    String email = newEmail();

    ResponseEnvelope response = handler.handle(request(validRequest(username, email)));

    assertTrue(response.success());
    assertNull(response.errorCode());
    long userId = response.data().get("userId").asLong();
    assertTrue(userId > 0);
    assertEquals(username, response.data().get("username").asText());

    String hash =
        jdbc.queryForObject(
            "SELECT password_hash FROM users WHERE user_id = ?", String.class, userId);
    assertNotNull(hash);
    assertTrue(hash.startsWith("$2a$"), "stored hash is not BCrypt: " + hash);
    int rounds = Integer.parseInt(hash.substring(4, hash.indexOf('$', 4)));
    System.out.println("BCrypt rounds measured: " + rounds);
  }

  @Test
  void usernameThatDiffersOnlyByCaseIsAlreadyExists() throws Exception {
    String username = newUsername();
    assertTrue(handler.handle(request(validRequest(username, newEmail()))).success());

    ResponseEnvelope response =
        handler.handle(request(validRequest(username.toUpperCase(Locale.ROOT), newEmail())));

    assertFalse(response.success());
    assertEquals(ErrorCode.ALREADY_EXISTS, response.errorCode());
    assertEquals("Username already exists", response.message());
  }

  @Test
  void emailThatDiffersOnlyByCaseIsAlreadyExists() throws Exception {
    String email = newEmail();
    assertTrue(handler.handle(request(validRequest(newUsername(), email))).success());

    ResponseEnvelope response =
        handler.handle(request(validRequest(newUsername(), email.toUpperCase(Locale.ROOT))));

    assertFalse(response.success());
    assertEquals(ErrorCode.ALREADY_EXISTS, response.errorCode());
    assertEquals("Email already exists", response.message());
  }

  @Test
  void dateOfBirthTodayFailsValidation() {
    RegisterRequest payload =
        new RegisterRequest(
            newUsername(),
            "Secret123",
            newEmail(),
            "Junit Tester",
            "1 Test Street",
            LocalDate.now(),
            Gender.MALE);

    ProtocolValidationException exception =
        assertThrows(ProtocolValidationException.class, () -> handler.handle(request(payload)));

    assertEquals(ErrorCode.VALIDATION_FAILED, exception.errorCode());
  }

  @Test
  void sevenCharacterPasswordFailsValidation() {
    RegisterRequest payload =
        new RegisterRequest(
            newUsername(),
            "Secret1",
            newEmail(),
            "Junit Tester",
            "1 Test Street",
            LocalDate.of(2000, 1, 1),
            Gender.MALE);

    ProtocolValidationException exception =
        assertThrows(ProtocolValidationException.class, () -> handler.handle(request(payload)));

    assertEquals(ErrorCode.VALIDATION_FAILED, exception.errorCode());
  }

  @Test
  void twoCharacterUsernameFailsValidation() {
    // Rejected by validation before any insert, so this short name never reaches the table.
    RegisterRequest payload =
        new RegisterRequest(
            "ab",
            "Secret123",
            newEmail(),
            "Junit Tester",
            "1 Test Street",
            LocalDate.of(2000, 1, 1),
            Gender.MALE);

    ProtocolValidationException exception =
        assertThrows(ProtocolValidationException.class, () -> handler.handle(request(payload)));

    assertEquals(ErrorCode.VALIDATION_FAILED, exception.errorCode());
  }

  @Test
  void duplicateUsernameInsertRaisesDuplicateKeyException() {
    String username = newUsername();
    repository.insert(newUser(username, newEmail()));

    DuplicateKeyException exception =
        assertThrows(
            DuplicateKeyException.class, () -> repository.insert(newUser(username, newEmail())));

    Throwable root = exception.getMostSpecificCause();
    String sqlState = root instanceof SQLException sqlException ? sqlException.getSQLState() : "n/a";
    System.out.println(
        "DuplicateKeyException class="
            + exception.getClass().getName()
            + ", root="
            + root.getClass().getName()
            + ", sqlState="
            + sqlState);
  }

  private RequestEnvelope request(RegisterRequest payload) {
    return new RequestEnvelope(
        "junit-req-" + UUID.randomUUID(), ActionType.REGISTER, mapper.valueToTree(payload));
  }

  private static RegisterRequest validRequest(String username, String email) {
    return new RegisterRequest(
        username,
        "Secret123",
        email,
        "Junit Tester",
        "1 Test Street",
        LocalDate.of(2000, 1, 1),
        Gender.FEMALE);
  }

  private static NewUser newUser(String username, String email) {
    String hash = BCrypt.hashpw("Secret123", BCrypt.gensalt());
    return new NewUser(
        username, hash, email, "Junit Tester", "1 Test Street", LocalDate.of(2000, 1, 1), Gender.MALE, UserRole.USER);
  }

  private static String newUsername() {
    return "junit_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
  }

  private static String newEmail() {
    return "junit_" + UUID.randomUUID().toString().replace("-", "").substring(0, 10) + "@example.com";
  }

  private static String env(String key, String fallback) {
    String value = System.getenv(key);
    return value == null || value.isBlank() ? fallback : value;
  }
}
