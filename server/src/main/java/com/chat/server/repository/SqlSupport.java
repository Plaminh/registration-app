package com.chat.server.repository;

import java.util.Locale;

/** Shared helpers for the Spring JDBC repositories. */
final class SqlSupport {
  private SqlSupport() {}

  /** Converts a Java enum to the lowercase value stored by the schema CHECK constraints. */
  static String dbValue(Enum<?> value) {
    return value == null ? null : value.name().toLowerCase(Locale.ROOT);
  }
}
