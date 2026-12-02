package com.chat.server.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.server.handler.impl.RegisterHandler;
import java.lang.reflect.Field;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * Compares the email regex used by {@link RegisterHandler} with the POSIX regex stored in the
 * database CHECK constraint. A database is optional; without one the comparison is skipped.
 */
class RegexParityTest {
  private static final String DEFAULT_URL = "jdbc:postgresql://localhost:55433/registration_app";
  private static final String DEFAULT_USER = "registration_app";
  private static final String DATABASE_REGEX =
      "^[^@[:space:]]+@[^@[:space:]]+\\.[^@[:space:]]+$";

  private static final List<String> EMAILS =
      List.of("a@b.c", "a@@b.co", "a b@c.de", "a@b", "user.name+tag@example.co.uk");

  @Test
  void javaRegexMatchesBoundaryCases() throws Exception {
    Pattern pattern = handlerEmailPattern();

    boolean[] expected = {true, false, false, false, true};
    for (int index = 0; index < EMAILS.size(); index++) {
      String email = EMAILS.get(index);
      boolean matched = pattern.matcher(email).matches();
      System.out.println("java regex: '" + email + "' -> " + matched);
      assertEquals(expected[index], matched, "unexpected Java result for " + email);
    }
  }

  @Test
  void javaAndPostgresRegexAgree() throws Exception {
    String password = System.getenv("TEST_DB_PASSWORD");
    if (password == null || password.isBlank()) {
      Assumptions.assumeTrue(false, "TEST_DB_PASSWORD is not set; skipping database comparison");
      return;
    }

    DriverManagerDataSource dataSource =
        new DriverManagerDataSource(
            env("TEST_DB_URL", DEFAULT_URL), env("TEST_DB_USER", DEFAULT_USER), password);
    dataSource.setDriverClassName("org.postgresql.Driver");

    try (Connection connection = dataSource.getConnection()) {
      assertTrue(connection.isValid(2));
    } catch (SQLException | RuntimeException exception) {
      Assumptions.assumeTrue(
          false,
          "PostgreSQL is not reachable; skipping database comparison: " + exception.getMessage());
      return;
    }

    JdbcTemplate jdbc = new JdbcTemplate(dataSource);
    Pattern pattern = handlerEmailPattern();
    System.out.println("email | java | postgres");

    for (String email : EMAILS) {
      boolean javaMatches = pattern.matcher(email).matches();
      Boolean postgresMatches =
          jdbc.queryForObject("SELECT ?::text ~ ?", Boolean.class, email, DATABASE_REGEX);
      System.out.println(email + " | " + javaMatches + " | " + postgresMatches);
      assertEquals(
          javaMatches,
          Boolean.TRUE.equals(postgresMatches),
          "Java/PostgreSQL regex disagreement for '" + email + "'");
    }
  }

  private static Pattern handlerEmailPattern() throws Exception {
    Field field = RegisterHandler.class.getDeclaredField("EMAIL_PATTERN");
    field.setAccessible(true);
    return (Pattern) field.get(null);
  }

  private static String env(String key, String fallback) {
    String value = System.getenv(key);
    return value == null || value.isBlank() ? fallback : value;
  }
}
