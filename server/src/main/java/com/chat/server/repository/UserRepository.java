package com.chat.server.repository;

import static com.chat.server.repository.SqlSupport.dbValue;

import com.chat.server.model.NewUser;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class UserRepository {

  private final NamedParameterJdbcTemplate jdbc;

  public UserRepository(JdbcTemplate jdbcTemplate) {
    this.jdbc = new NamedParameterJdbcTemplate(jdbcTemplate);
  }

  /** Inserts an active account and returns its generated ID. */
  public long insert(NewUser user) {
    return jdbc.queryForObject(
        "INSERT INTO users (username, password_hash, email, full_name, address, date_of_birth,"
            + " gender, role) VALUES (:username, :passwordHash, :email, :fullName, :address,"
            + " :dateOfBirth, :gender, :role) RETURNING user_id",
        new MapSqlParameterSource()
            .addValue("username", user.username())
            .addValue("passwordHash", user.passwordHash())
            .addValue("email", user.email())
            .addValue("fullName", user.fullName())
            .addValue("address", user.address())
            .addValue("dateOfBirth", user.dateOfBirth())
            .addValue("gender", dbValue(user.gender()))
            .addValue("role", dbValue(user.role())),
        Long.class);
  }

  public boolean existsByUsername(String username) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM users WHERE lower(username) = lower(:username))",
            Map.of("username", username),
            Boolean.class));
  }

  public boolean existsByEmail(String email) {
    return Boolean.TRUE.equals(
        jdbc.queryForObject(
            "SELECT EXISTS (SELECT 1 FROM users WHERE lower(email) = lower(:email))",
            Map.of("email", email),
            Boolean.class));
  }
}
