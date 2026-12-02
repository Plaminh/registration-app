package com.chat.user.view;

import com.chat.common.dto.ResponseEnvelope;
import com.chat.common.dto.auth.RegisterRequest;
import com.chat.common.enums.ActionType;
import com.chat.common.enums.Gender;
import com.chat.common.ui.ChatTheme;
import com.chat.user.network.SocketClient;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.text.ParseException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import java.util.function.Function;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTextField;
import javax.swing.SpinnerDateModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.WindowConstants;

/** Registration form with per-field client-side validation. */
public final class RegistrationDialog extends JPanel {
  /** Form fields that can carry their own validation message. */
  enum Field {
    FULL_NAME,
    USERNAME,
    EMAIL,
    ADDRESS,
    DATE_OF_BIRTH,
    GENDER,
    PASSWORD,
    CONFIRM_PASSWORD
  }

  private static final String[] GENDER_OPTIONS = {"Male", "Female", "Other"};

  private final JTextField fullNameField = ChatTheme.createTextField(28);
  private final JTextField usernameField = ChatTheme.createTextField(28);
  private final JTextField emailField = ChatTheme.createTextField(28);
  private final JTextField addressField = ChatTheme.createTextField(28);
  private final JSpinner dateOfBirthField = createDateOfBirthSpinner();
  private final JComboBox<String> genderField = ChatTheme.createComboBox(GENDER_OPTIONS);
  private final JPasswordField passwordField = createPasswordField();
  private final JPasswordField confirmPasswordField = createPasswordField();

  private final JLabel fullNameErrorLabel = createErrorLabel();
  private final JLabel usernameErrorLabel = createErrorLabel();
  private final JLabel emailErrorLabel = createErrorLabel();
  private final JLabel addressErrorLabel = createErrorLabel();
  private final JLabel dateOfBirthErrorLabel = createErrorLabel();
  private final JLabel genderErrorLabel = createErrorLabel();
  private final JLabel passwordErrorLabel = createErrorLabel();
  private final JLabel confirmPasswordErrorLabel = createErrorLabel();

  private final JLabel feedbackLabel = new JLabel(" ", SwingConstants.CENTER);
  private final Function<RegisterRequest, CompletableFuture<ResponseEnvelope>>
      registrationSender;

  private JButton submitButton;
  private JDialog dialog;
  private String usernameFromLastSubmit;
  private Consumer<String> registeredHandler = username -> {};

  public RegistrationDialog(SocketClient socketClient) {
    this(
        request ->
            socketClient == null
                ? CompletableFuture.failedFuture(
                    new IllegalStateException("Socket client is not configured"))
                : socketClient.sendAsyncConnecting(ActionType.REGISTER, request));
  }

  RegistrationDialog(
      Function<RegisterRequest, CompletableFuture<ResponseEnvelope>> registrationSender) {
    super(new BorderLayout());
    this.registrationSender =
        Objects.requireNonNull(registrationSender, "registrationSender");
    genderField.setSelectedIndex(-1);
    buildContent();
  }

  public RegistrationDialog onRegistered(Consumer<String> handler) {
    this.registeredHandler = handler == null ? username -> {} : handler;
    return this;
  }

  public JDialog createDialog(Window owner) {
    dialog = new JDialog(owner, "Create Account", JDialog.ModalityType.APPLICATION_MODAL);
    dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
    dialog.setContentPane(this);
    dialog.pack();
    dialog.setMinimumSize(new Dimension(560, 740));
    dialog.setSize(560, 760);
    dialog.setLocationRelativeTo(owner);
    return dialog;
  }

  void submitRegistration() {
    clearErrors();

    char[] password = passwordField.getPassword();
    char[] confirmation = confirmPasswordField.getPassword();
    boolean passwordsMatch = Arrays.equals(password, confirmation);
    boolean passwordBlank = isBlank(password);
    boolean confirmationEmpty = confirmation.length == 0;
    char[] passwordCopy = Arrays.copyOf(password, password.length);
    Arrays.fill(password, '\0');
    Arrays.fill(confirmation, '\0');
    passwordField.setText("");
    confirmPasswordField.setText("");

    String fullName = fullNameField.getText().trim();
    String username = usernameField.getText().trim();
    String email = emailField.getText().trim();
    String address = addressField.getText().trim();
    String gender = (String) genderField.getSelectedItem();

    LocalDate dateOfBirth = null;
    boolean dateOfBirthParsed = false;
    try {
      dateOfBirthField.commitEdit();
      Object value = dateOfBirthField.getValue();
      if (value instanceof Date date) {
        dateOfBirth = date.toInstant().atZone(ZoneId.systemDefault()).toLocalDate();
        dateOfBirthParsed = true;
      }
    } catch (ParseException exception) {
      // parse failures are reported by validateInputs through dateOfBirthParsed
    }

    Map<Field, String> errors =
        validateInputs(
            fullName,
            username,
            email,
            address,
            dateOfBirth,
            dateOfBirthParsed,
            gender,
            passwordCopy,
            passwordsMatch,
            confirmationEmpty);
    if (!errors.isEmpty()) {
      Arrays.fill(passwordCopy, '\0');
      displayErrors(errors);
      return;
    }

    String passwordValue = new String(passwordCopy);
    Arrays.fill(passwordCopy, '\0');
    Gender parsedGender = Gender.valueOf(gender.toUpperCase(Locale.ROOT));
    RegisterRequest payload =
        new RegisterRequest(
            username, passwordValue, email, fullName, address, dateOfBirth, parsedGender);

    usernameFromLastSubmit = username;
    submitButtonDisable(true);
    registrationSender
        .apply(payload)
        .whenComplete(
            (response, error) ->
                SwingUtilities.invokeLater(
                    () -> handleRegistrationResponse(response, error)));
  }

  Map<Field, String> validateInputs(
      String fullName,
      String username,
      String email,
      String address,
      LocalDate dateOfBirth,
      boolean dateOfBirthParsed,
      String gender,
      char[] password,
      boolean passwordsMatch,
      boolean confirmationEmpty) {
    EnumMap<Field, String> errors = new EnumMap<>(Field.class);

    if (fullName.isEmpty()) {
      errors.put(Field.FULL_NAME, "Full name is required.");
    } else if (fullName.length() < 2 || fullName.length() > 100) {
      errors.put(Field.FULL_NAME, "Full name must contain 2-100 characters.");
    }

    if (!username.matches("[A-Za-z0-9_]{3,30}")) {
      errors.put(
          Field.USERNAME, "Username must contain 3-30 letters, digits, or underscores.");
    }

    if (!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")) {
      errors.put(Field.EMAIL, "Enter a valid email address.");
    }

    if (address.isEmpty()) {
      errors.put(Field.ADDRESS, "Address is required.");
    }

    LocalDate earliest = LocalDate.of(1900, 1, 1);
    LocalDate latest = LocalDate.now(ZoneId.systemDefault()).minusDays(1);
    if (!dateOfBirthParsed
        || dateOfBirth == null
        || dateOfBirth.isBefore(earliest)
        || dateOfBirth.isAfter(latest)) {
      errors.put(
          Field.DATE_OF_BIRTH, "Date of birth must be between 1900-01-01 and yesterday.");
    }

    if (gender == null || gender.isBlank()) {
      errors.put(Field.GENDER, "Select a gender.");
    }

    if (password.length < 8 || isBlank(password)) {
      errors.put(Field.PASSWORD, "Password must contain at least 8 characters.");
    }

    if (confirmationEmpty || !passwordsMatch) {
      errors.put(Field.CONFIRM_PASSWORD, "The passwords do not match.");
    }

    return errors;
  }

  private void handleRegistrationResponse(ResponseEnvelope response, Throwable error) {
    submitButtonDisable(false);
    if (error != null) {
      showFeedback("Could not connect to the server.", ChatTheme.DANGER);
      return;
    }
    if (response != null && response.success()) {
      showFeedback("Account created successfully.", ChatTheme.SUCCESS);
      registeredHandler.accept(usernameFromLastSubmit);
      if (dialog != null) {
        dialog.dispose();
      }
      return;
    }
    if (response != null && response.errorCode() != null) {
      showFeedback(response.message(), ChatTheme.DANGER);
    } else {
      showFeedback("Registration failed.", ChatTheme.DANGER);
    }
  }

  private void submitButtonDisable(boolean disabled) {
    if (submitButton != null) {
      submitButton.setEnabled(!disabled);
    }
  }

  private void buildContent() {
    setBackground(ChatTheme.SURFACE_WHITE);
    setBorder(
        BorderFactory.createEmptyBorder(
            ChatTheme.SPACE_MD, ChatTheme.SPACE_LG, ChatTheme.SPACE_MD, ChatTheme.SPACE_LG));

    JPanel form = new JPanel();
    form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
    form.setBackground(ChatTheme.SURFACE_WHITE);
    form.setBorder(
        BorderFactory.createEmptyBorder(
            ChatTheme.SPACE_SM, ChatTheme.SPACE_MD, ChatTheme.SPACE_SM, ChatTheme.SPACE_MD));

    addField(form, "Full name", fullNameField, fullNameErrorLabel);
    addField(form, "Username", usernameField, usernameErrorLabel);
    addField(form, "Email address", emailField, emailErrorLabel);
    addField(form, "Address", addressField, addressErrorLabel);
    addField(form, "Date of birth (YYYY-MM-DD)", dateOfBirthField, dateOfBirthErrorLabel);
    addField(form, "Gender", genderField, genderErrorLabel);
    addField(form, "Password", passwordField, passwordErrorLabel);
    addField(form, "Confirm password", confirmPasswordField, confirmPasswordErrorLabel);

    feedbackLabel.setFont(ChatTheme.FONT_SMALL);
    feedbackLabel.setForeground(ChatTheme.DANGER);
    feedbackLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
    feedbackLabel.setMaximumSize(
        new Dimension(Integer.MAX_VALUE, feedbackLabel.getPreferredSize().height));
    form.add(feedbackLabel);

    submitButton = ChatTheme.createPrimaryButton("Create Account");
    submitButton.addActionListener(event -> submitRegistration());
    JButton cancelButton = ChatTheme.createSecondaryButton("Cancel");
    cancelButton.addActionListener(event -> cancelRegistration());

    JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT));
    actions.setOpaque(false);
    actions.add(cancelButton);
    actions.add(submitButton);

    JLabel title = new JLabel("Create a New Account", SwingConstants.CENTER);
    title.setFont(ChatTheme.FONT_TITLE);
    title.setForeground(ChatTheme.TEXT_PRIMARY);
    JLabel subtitle = new JLabel("Enter the required account details", SwingConstants.CENTER);
    subtitle.setFont(ChatTheme.FONT_BODY);
    subtitle.setForeground(ChatTheme.TEXT_MUTED);
    JPanel heading = new JPanel(new BorderLayout(0, ChatTheme.SPACE_XS));
    heading.setOpaque(false);
    heading.add(title, BorderLayout.NORTH);
    heading.add(subtitle, BorderLayout.SOUTH);

    JPanel content = new JPanel(new BorderLayout(ChatTheme.SPACE_MD, ChatTheme.SPACE_MD));
    content.setBackground(ChatTheme.SURFACE_WHITE);
    content.add(heading, BorderLayout.NORTH);
    content.add(new JScrollPane(form), BorderLayout.CENTER);
    content.add(actions, BorderLayout.SOUTH);
    add(content, BorderLayout.CENTER);
  }

  private void addField(JPanel form, String labelText, JComponent field, JLabel errorLabel) {
    JLabel label = new JLabel(labelText);
    label.setFont(ChatTheme.FONT_BODY_BOLD);
    label.setForeground(ChatTheme.TEXT_SECONDARY);
    label.setAlignmentX(Component.LEFT_ALIGNMENT);
    field.setAlignmentX(Component.LEFT_ALIGNMENT);
    field.setPreferredSize(
        new Dimension(field.getPreferredSize().width, ChatTheme.BUTTON_HEIGHT));
    field.setMaximumSize(new Dimension(Integer.MAX_VALUE, ChatTheme.BUTTON_HEIGHT));
    errorLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
    form.add(label);
    form.add(field);
    form.add(errorLabel);
    form.add(Box.createVerticalStrut(ChatTheme.SPACE_SM));
  }

  private void clearErrors() {
    for (Field field : Field.values()) {
      errorLabelFor(field).setText("");
    }
    feedbackLabel.setText(" ");
  }

  private void displayErrors(Map<Field, String> errors) {
    for (Field field : Field.values()) {
      errorLabelFor(field).setText(errors.getOrDefault(field, ""));
    }
  }

  private JLabel errorLabelFor(Field field) {
    return switch (field) {
      case FULL_NAME -> fullNameErrorLabel;
      case USERNAME -> usernameErrorLabel;
      case EMAIL -> emailErrorLabel;
      case ADDRESS -> addressErrorLabel;
      case DATE_OF_BIRTH -> dateOfBirthErrorLabel;
      case GENDER -> genderErrorLabel;
      case PASSWORD -> passwordErrorLabel;
      case CONFIRM_PASSWORD -> confirmPasswordErrorLabel;
    };
  }

  private void cancelRegistration() {
    if (dialog != null) {
      dialog.dispose();
    }
  }

  private void showFeedback(String message, Color color) {
    feedbackLabel.setText(message);
    feedbackLabel.setForeground(color);
  }

  private static boolean isBlank(char[] value) {
    for (char character : value) {
      if (!Character.isWhitespace(character)) {
        return false;
      }
    }
    return true;
  }

  private static JPasswordField createPasswordField() {
    JPasswordField field = new JPasswordField(28);
    field.setFont(ChatTheme.FONT_BODY);
    return field;
  }

  private static JLabel createErrorLabel() {
    JLabel label = new JLabel();
    label.setFont(ChatTheme.FONT_SMALL);
    label.setForeground(ChatTheme.DANGER);
    label.setAlignmentX(Component.LEFT_ALIGNMENT);
    return label;
  }

  private static JSpinner createDateOfBirthSpinner() {
    Calendar earliest = Calendar.getInstance();
    earliest.set(1900, Calendar.JANUARY, 1, 0, 0, 0);
    earliest.set(Calendar.MILLISECOND, 0);
    Calendar initial = Calendar.getInstance();
    initial.set(2000, Calendar.JANUARY, 1, 0, 0, 0);
    initial.set(Calendar.MILLISECOND, 0);

    // Improvement (a): the server rejects today, so the selectable range ends yesterday.
    Calendar latest = Calendar.getInstance();
    latest.add(Calendar.DAY_OF_MONTH, -1);
    latest.set(Calendar.HOUR_OF_DAY, 23);
    latest.set(Calendar.MINUTE, 59);
    latest.set(Calendar.SECOND, 59);
    latest.set(Calendar.MILLISECOND, 999);

    SpinnerDateModel model =
        new SpinnerDateModel(
            initial.getTime(),
            earliest.getTime(),
            latest.getTime(),
            Calendar.DAY_OF_MONTH);
    JSpinner spinner = new JSpinner(model);
    JSpinner.DateEditor editor = new JSpinner.DateEditor(spinner, "yyyy-MM-dd");
    spinner.setEditor(editor);
    editor.getTextField().setFont(ChatTheme.FONT_BODY);
    spinner.setPreferredSize(
        new Dimension(spinner.getPreferredSize().width, ChatTheme.BUTTON_HEIGHT));
    return spinner;
  }
}
