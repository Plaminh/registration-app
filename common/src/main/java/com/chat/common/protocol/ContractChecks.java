package com.chat.common.protocol;

public final class ContractChecks {
  private ContractChecks() {}

  public static String text(String value, String field) {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException(field + " must not be blank");
    }
    return value;
  }
}
