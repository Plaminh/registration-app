package com.chat.user.view;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.auth.RegisterRequest;
import com.chat.common.enums.ErrorCode;
import com.chat.common.enums.Gender;
import java.io.IOException;
import java.lang.reflect.Field;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.Test;

/**
 * Headless tests for {@link RegistrationDialog}, using the package-private constructor that takes
 * a {@link Function} instead of a socket.
 *
 * <p>Dialog disposal after a successful response cannot be observed headless because {@code
 * JDialog} cannot be constructed with {@code java.awt.headless=true}; that behaviour is covered by
 * the phase 6 GUI run and by inspection of {@code handleRegistrationResponse}.
 */
class RegistrationDialogTest {
  private static final String ALL_FIELDS_EXCEPT_DOB =
      "fullNameErrorLabel,usernameErrorLabel,emailErrorLabel,addressErrorLabel,"
          + "genderErrorLabel,passwordErrorLabel,confirmPasswordErrorLabel";

  private final AtomicInteger sendCount = new AtomicInteger();
  private final AtomicReference<RegisterRequest> lastRequest = new AtomicReference<>();
  private RegistrationDialog dialog;

  @Test
  void emptyFormShowsPerFieldErrorsAndDoesNotSend() throws Exception {
    dialog = new RegistrationDialog(recordingPendingSender());

    runOnEdt(dialog::submitRegistration);
    flushEdt();

    assertEquals(0, sendCount.get());
    for (String labelName : ALL_FIELDS_EXCEPT_DOB.split(",")) {
      assertFalse(
          label(dialog, labelName).getText().isBlank(), labelName + " should show an error");
    }
    // The date spinner always holds a valid value (2000-01-01 by default), so it is not empty.
    assertTrue(label(dialog, "dateOfBirthErrorLabel").getText().isBlank());
  }

  @Test
  void invalidUsernameShowsUsernameErrorOnly() throws Exception {
    dialog = new RegistrationDialog(recordingPendingSender());

    runOnEdt(
        () -> {
          fillValidFields(dialog, LocalDate.of(2000, 1, 1));
          setText(dialog, "usernameField", "ab");
          dialog.submitRegistration();
        });
    flushEdt();

    assertEquals(0, sendCount.get());
    assertFalse(label(dialog, "usernameErrorLabel").getText().isBlank());
    assertOtherLabelsBlank("usernameErrorLabel");
  }

  @Test
  void sevenCharacterPasswordShowsPasswordErrorOnly() throws Exception {
    dialog = new RegistrationDialog(recordingPendingSender());

    runOnEdt(
        () -> {
          fillValidFields(dialog, LocalDate.of(2000, 1, 1));
          setText(dialog, "passwordField", "1234567");
          setText(dialog, "confirmPasswordField", "1234567");
          dialog.submitRegistration();
        });
    flushEdt();

    assertEquals(0, sendCount.get());
    assertFalse(label(dialog, "passwordErrorLabel").getText().isBlank());
    assertTrue(label(dialog, "confirmPasswordErrorLabel").getText().isBlank());
    assertOtherLabelsBlank("passwordErrorLabel");
  }

  @Test
  void mismatchedPasswordsShowConfirmationError() throws Exception {
    dialog = new RegistrationDialog(recordingPendingSender());

    runOnEdt(
        () -> {
          fillValidFields(dialog, LocalDate.of(2000, 1, 1));
          setText(dialog, "confirmPasswordField", "Secret124");
          dialog.submitRegistration();
        });
    flushEdt();

    assertEquals(0, sendCount.get());
    assertEquals(
        "The passwords do not match.", label(dialog, "confirmPasswordErrorLabel").getText());
    assertTrue(label(dialog, "passwordErrorLabel").getText().isBlank());
  }

  @Test
  void dateOfBirthTodayShowsDateErrorOnly() throws Exception {
    dialog = new RegistrationDialog(recordingPendingSender());

    runOnEdt(
        () -> {
          fillValidFields(dialog, LocalDate.now());
          dialog.submitRegistration();
        });
    flushEdt();

    assertEquals(0, sendCount.get());
    assertFalse(label(dialog, "dateOfBirthErrorLabel").getText().isBlank());
    assertOtherLabelsBlank("dateOfBirthErrorLabel");
  }

  @Test
  void validDataSendsPayloadOnce() throws Exception {
    dialog = new RegistrationDialog(recordingPendingSender());

    runOnEdt(
        () -> {
          fillValidFields(dialog, LocalDate.of(2000, 1, 1));
          dialog.submitRegistration();
        });

    assertEquals(1, sendCount.get());
    RegisterRequest request = lastRequest.get();
    assertEquals("alice_01", request.username());
    assertEquals(Gender.MALE, request.gender());
    assertEquals(LocalDate.of(2000, 1, 1), request.dateOfBirth());
    assertEquals("alice@example.com", request.email());
    assertEquals("Secret123", request.password());
  }

  @Test
  void successfulResponseInvokesOnRegisteredWithUsername() throws Exception {
    AtomicReference<String> registeredUsername = new AtomicReference<>();
    ResponseEnvelope success = new ResponseEnvelope("req-1", true, null, null, null);
    dialog =
        new RegistrationDialog(request -> CompletableFuture.completedFuture(success))
            .onRegistered(registeredUsername::set);

    runOnEdt(
        () -> {
          fillValidFields(dialog, LocalDate.of(2000, 1, 1));
          dialog.submitRegistration();
        });
    flushEdt();

    assertEquals("alice_01", registeredUsername.get());
    assertEquals("Account created successfully.", feedback(dialog));
  }

  @Test
  void failedResponseShowsServerMessage() throws Exception {
    ResponseEnvelope failure =
        new ResponseEnvelope(
            "req-1", false, null, ErrorCode.ALREADY_EXISTS, "Username already exists");
    dialog = new RegistrationDialog(request -> CompletableFuture.completedFuture(failure));

    runOnEdt(
        () -> {
          fillValidFields(dialog, LocalDate.of(2000, 1, 1));
          dialog.submitRegistration();
        });
    flushEdt();

    assertEquals("Username already exists", feedback(dialog));
  }

  @Test
  void exceptionalFutureShowsConnectionError() throws Exception {
    dialog =
        new RegistrationDialog(
            request -> CompletableFuture.failedFuture(new IOException("connection refused")));

    runOnEdt(
        () -> {
          fillValidFields(dialog, LocalDate.of(2000, 1, 1));
          dialog.submitRegistration();
        });
    flushEdt();

    assertEquals("Could not connect to the server.", feedback(dialog));
  }

  private Function<RegisterRequest, CompletableFuture<ResponseEnvelope>> recordingPendingSender() {
    return request -> {
      sendCount.incrementAndGet();
      lastRequest.set(request);
      return new CompletableFuture<>();
    };
  }

  private static void fillValidFields(RegistrationDialog dialog, LocalDate dateOfBirth)
      throws Exception {
    setText(dialog, "fullNameField", "Alice Example");
    setText(dialog, "usernameField", "alice_01");
    setText(dialog, "emailField", "alice@example.com");
    setText(dialog, "addressField", "1 Example Street");
    setDate(dialog, dateOfBirth);
    JComboBox<String> genderField = get(dialog, "genderField");
    genderField.setSelectedItem("Male");
    setText(dialog, "passwordField", "Secret123");
    setText(dialog, "confirmPasswordField", "Secret123");
  }

  private static void setText(RegistrationDialog dialog, String fieldName, String value)
      throws Exception {
    JTextField field = get(dialog, fieldName);
    field.setText(value);
  }

  private static void setDate(RegistrationDialog dialog, LocalDate date) throws Exception {
    JSpinner spinner = get(dialog, "dateOfBirthField");
    Date value = Date.from(date.atStartOfDay(ZoneId.systemDefault()).toInstant());
    spinner.setValue(value);
  }

  private static JLabel label(RegistrationDialog dialog, String fieldName) throws Exception {
    return get(dialog, fieldName);
  }

  private static String feedback(RegistrationDialog dialog) throws Exception {
    return get(dialog, "feedbackLabel", JLabel.class).getText().trim();
  }

  private void assertOtherLabelsBlank(String expectedErrorLabel) throws Exception {
    List<String> labels =
        List.of(
            "fullNameErrorLabel",
            "usernameErrorLabel",
            "emailErrorLabel",
            "addressErrorLabel",
            "dateOfBirthErrorLabel",
            "genderErrorLabel",
            "passwordErrorLabel",
            "confirmPasswordErrorLabel");
    for (String labelName : labels) {
      if (!labelName.equals(expectedErrorLabel)) {
        assertTrue(
            label(dialog, labelName).getText().isBlank(),
            labelName + " should be blank but was: " + label(dialog, labelName).getText());
      }
    }
  }

  @SuppressWarnings("unchecked")
  private static <T> T get(RegistrationDialog dialog, String fieldName) throws Exception {
    Field field = RegistrationDialog.class.getDeclaredField(fieldName);
    field.setAccessible(true);
    return (T) field.get(dialog);
  }

  private static <T> T get(RegistrationDialog dialog, String fieldName, Class<T> type)
      throws Exception {
    return type.cast(get(dialog, fieldName));
  }

  private static void flushEdt() throws Exception {
    SwingUtilities.invokeAndWait(() -> {});
  }

  private static void runOnEdt(ThrowingRunnable action) throws Exception {
    AtomicReference<Throwable> failure = new AtomicReference<>();
    SwingUtilities.invokeAndWait(
        () -> {
          try {
            action.run();
          } catch (Throwable throwable) {
            failure.set(throwable);
          }
        });
    Throwable throwable = failure.get();
    if (throwable instanceof Exception exception) {
      throw exception;
    }
    if (throwable != null) {
      throw new RuntimeException(throwable);
    }
  }

  @FunctionalInterface
  private interface ThrowingRunnable {
    void run() throws Exception;
  }
}
