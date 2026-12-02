package com.chat.common.protocol;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.chat.common.dto.RequestEnvelope;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.ErrorCode;
import com.chat.common.exception.ProtocolValidationException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;

class ProtocolValidatorTest {
  private final ObjectMapper mapper =
      JsonMapper.builder()
          .addModule(new JavaTimeModule())
          .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
          .build();

  @Test
  void malformedJsonIsRejectedAsInvalidJson() {
    ProtocolValidationException exception =
        assertThrows(
            ProtocolValidationException.class,
            () -> ProtocolValidator.parseRequest(mapper, "{not json"));

    assertEquals(ErrorCode.INVALID_JSON, exception.errorCode());
  }

  @Test
  void missingRequestIdIsRejectedAsInvalidRequest() {
    ProtocolValidationException exception =
        assertThrows(
            ProtocolValidationException.class,
            () ->
                ProtocolValidator.parseRequest(
                    mapper, "{\"action\":\"REGISTER\",\"data\":{}}"));

    assertEquals(ErrorCode.INVALID_REQUEST, exception.errorCode());
  }

  @Test
  void unknownActionIsRejectedAsUnknownAction() {
    ProtocolValidationException exception =
        assertThrows(
            ProtocolValidationException.class,
            () ->
                ProtocolValidator.parseRequest(
                    mapper, "{\"requestId\":\"req-1\",\"action\":\"LOGIN\",\"data\":{}}"));

    assertEquals(ErrorCode.UNKNOWN_ACTION, exception.errorCode());
    assertEquals("req-1", exception.requestId());
  }

  @Test
  void missingDataIsRejectedAsInvalidPayload() {
    ProtocolValidationException exception =
        assertThrows(
            ProtocolValidationException.class,
            () ->
                ProtocolValidator.parseRequest(
                    mapper, "{\"requestId\":\"req-1\",\"action\":\"REGISTER\"}"));

    assertEquals(ErrorCode.INVALID_PAYLOAD, exception.errorCode());
  }

  @Test
  void nonObjectDataIsRejectedAsInvalidPayload() {
    ProtocolValidationException exception =
        assertThrows(
            ProtocolValidationException.class,
            () ->
                ProtocolValidator.parseRequest(
                    mapper, "{\"requestId\":\"req-1\",\"action\":\"REGISTER\",\"data\":[]}"));

    assertEquals(ErrorCode.INVALID_PAYLOAD, exception.errorCode());
  }

  @Test
  void validLineProducesRequestEnvelope() throws Exception {
    RequestEnvelope request =
        ProtocolValidator.parseRequest(
            mapper,
            "{\"requestId\":\"req-42\",\"action\":\"REGISTER\","
                + "\"data\":{\"username\":\"alice\"}}");

    assertEquals("req-42", request.requestId());
    assertEquals(ActionType.REGISTER, request.action());
    assertEquals("alice", request.data().get("username").asText());
  }
}
