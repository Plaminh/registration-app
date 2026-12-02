package com.chat.common.dto.auth;

import static com.chat.common.protocol.ContractChecks.text;

/** Result of a successful registration. */
public record RegisterResult(long userId, String username) {
  public RegisterResult {
    if (userId <= 0) {
      throw new IllegalArgumentException("userId must be positive");
    }
    username = text(username, "username");
  }
}
