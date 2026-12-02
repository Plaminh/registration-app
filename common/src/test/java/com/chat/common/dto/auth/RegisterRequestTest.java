package com.chat.common.dto.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.Gender;
import com.chat.common.exception.ProtocolValidationException;
import com.chat.common.protocol.ProtocolValidator;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class RegisterRequestTest {
  private final ObjectMapper mapper =
      JsonMapper.builder()
          .addModule(new JavaTimeModule())
          .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
          .build();

  @Test
  void nullPasswordFailsContractValidation() {
    ProtocolValidationException exception =
        assertThrows(
            ProtocolValidationException.class, () -> decode("null", "\"2000-01-01\""));

    assertEquals(ErrorCode.VALIDATION_FAILED, exception.errorCode());
  }

  @Test
  void emptyPasswordFailsContractValidation() {
    ProtocolValidationException exception =
        assertThrows(
            ProtocolValidationException.class, () -> decode("\"\"", "\"2000-01-01\""));

    assertEquals(ErrorCode.VALIDATION_FAILED, exception.errorCode());
  }

  @Test
  void malformedDateOfBirthIsReportedAsPayloadError() {
    ProtocolValidationException exception =
        assertThrows(
            ProtocolValidationException.class,
            () -> decode("\"Secret123\"", "\"2000/01/01\""));

    // The phase file accepts either code here; record the measured one for the report.
    System.out.println("dateOfBirth malformed -> " + exception.errorCode());
    assertTrue(
        exception.errorCode() == ErrorCode.INVALID_PAYLOAD
            || exception.errorCode() == ErrorCode.VALIDATION_FAILED,
        "unexpected error code: " + exception.errorCode());
  }

  @Test
  void toStringRedactsPassword() {
    RegisterRequest request =
        new RegisterRequest(
            "alice",
            "SuperSecret123",
            "alice@example.com",
            "Alice Example",
            "1 Example Street",
            LocalDate.of(2000, 1, 1),
            Gender.FEMALE);

    String rendered = request.toString();

    assertFalse(rendered.contains("SuperSecret123"));
    assertTrue(rendered.contains("<redacted>"));
  }

  @Test
  void registerResultRejectsNonPositiveUserId() {
    assertThrows(IllegalArgumentException.class, () -> new RegisterResult(0, "alice"));
  }

  private RegisterRequest decode(String passwordJson, String dateOfBirthJson) throws Exception {
    String line =
        "{\"requestId\":\"req-1\",\"action\":\"REGISTER\",\"data\":{"
            + "\"username\":\"alice\","
            + "\"password\":"
            + passwordJson
            + ","
            + "\"email\":\"alice@example.com\","
            + "\"fullName\":\"Alice Example\","
            + "\"address\":\"1 Example Street\","
            + "\"dateOfBirth\":"
            + dateOfBirthJson
            + ","
            + "\"gender\":\"FEMALE\""
            + "}}";
    RequestEnvelope request = ProtocolValidator.parseRequest(mapper, line);
    return ProtocolValidator.decodePayload(mapper, request, RegisterRequest.class);
  }
}
