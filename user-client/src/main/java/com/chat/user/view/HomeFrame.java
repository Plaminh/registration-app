package com.chat.user.view;

import com.chat.common.ui.ChatTheme;
import com.chat.user.network.SocketClient;
import java.awt.BorderLayout;
import java.awt.Component;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

/** Minimal home screen that only opens the registration dialog in this phase. */
public final class HomeFrame extends JPanel {
  private final SocketClient socketClient;
  private final JLabel registeredUserLabel =
      new JLabel("No account registered in this session.", SwingConstants.CENTER);

  public HomeFrame(SocketClient socketClient) {
    super(new BorderLayout());
    this.socketClient = socketClient;
    setBackground(ChatTheme.CANVAS_BG);
    setBorder(
        BorderFactory.createEmptyBorder(
            ChatTheme.SPACE_LG, ChatTheme.SPACE_LG, ChatTheme.SPACE_LG, ChatTheme.SPACE_LG));

    JLabel title = new JLabel("Chat System", SwingConstants.CENTER);
    title.setFont(ChatTheme.FONT_TITLE);
    title.setForeground(ChatTheme.TEXT_PRIMARY);
    title.setAlignmentX(Component.CENTER_ALIGNMENT);

    JLabel subtitle = new JLabel("Create an account to get started", SwingConstants.CENTER);
    subtitle.setFont(ChatTheme.FONT_BODY);
    subtitle.setForeground(ChatTheme.TEXT_MUTED);
    subtitle.setAlignmentX(Component.CENTER_ALIGNMENT);

    registeredUserLabel.setFont(ChatTheme.FONT_BODY);
    registeredUserLabel.setForeground(ChatTheme.TEXT_SECONDARY);
    registeredUserLabel.setAlignmentX(Component.CENTER_ALIGNMENT);

    JButton createAccountButton = ChatTheme.createPrimaryButton("Create Account");
    createAccountButton.setAlignmentX(Component.CENTER_ALIGNMENT);
    createAccountButton.addActionListener(event -> openRegistrationDialog());

    JPanel center = new JPanel();
    center.setOpaque(false);
    center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
    center.add(title);
    center.add(Box.createVerticalStrut(ChatTheme.SPACE_SM));
    center.add(subtitle);
    center.add(Box.createVerticalStrut(ChatTheme.SPACE_LG));
    center.add(createAccountButton);
    center.add(Box.createVerticalStrut(ChatTheme.SPACE_MD));
    center.add(registeredUserLabel);

    add(center, BorderLayout.CENTER);
  }

  /** Updates the session label after a successful registration (wired in phase 6). */
  public void showRegisteredUser(String username) {
    registeredUserLabel.setText("Account created: " + username);
  }

  private void openRegistrationDialog() {
    RegistrationDialog registrationDialog = new RegistrationDialog(socketClient);
    // onRegistered is intentionally not wired in phase 5; phase 6 connects HomeFrame.
    JDialog dialog = registrationDialog.createDialog(SwingUtilities.getWindowAncestor(this));
    dialog.setVisible(true);
  }
}
