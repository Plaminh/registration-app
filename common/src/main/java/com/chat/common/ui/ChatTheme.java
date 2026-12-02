package com.chat.common.ui;

import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JTextField;
import javax.swing.UIManager;

/** Shared colours, spacing, fonts and factories used by the Swing client. */
public final class ChatTheme {
  // Background and text colours
  public static final Color SURFACE_WHITE = new Color(0xFFFFFF);
  public static final Color CANVAS_BG = new Color(0xF8FAFC);

  // Accent colours
  public static final Color PRIMARY = new Color(0x2563EB);
  public static final Color PRIMARY_HOVER = new Color(0x1D4ED8);
  public static final Color SUCCESS = new Color(0x10B981);
  public static final Color SUCCESS_TEXT = new Color(0x065F46);
  public static final Color SUCCESS_BG = new Color(0xECFDF5);
  public static final Color DANGER = new Color(0xDC2626);
  public static final Color DANGER_TEXT = new Color(0x991B1B);
  public static final Color DANGER_BG = new Color(0xFEF2F2);

  // Text and border colours
  public static final Color TEXT_PRIMARY = new Color(0x0F172A);
  public static final Color TEXT_SECONDARY = new Color(0x475569);
  public static final Color TEXT_MUTED = new Color(0x64748B);
  public static final Color BORDER = new Color(0xE2E8F0);

  // Spacing and sizes
  public static final int SPACE_XS = 4;
  public static final int SPACE_SM = 8;
  public static final int SPACE_MD = 16;
  public static final int SPACE_LG = 24;
  public static final int BUTTON_HEIGHT = 36;

  // Fonts
  public static final Font FONT_TITLE = new Font("SansSerif", Font.BOLD, 18);
  public static final Font FONT_SUBTITLE = new Font("SansSerif", Font.BOLD, 15);
  public static final Font FONT_BODY = new Font("SansSerif", Font.PLAIN, 13);
  public static final Font FONT_BODY_BOLD = new Font("SansSerif", Font.BOLD, 13);
  public static final Font FONT_SMALL = new Font("SansSerif", Font.PLAIN, 12);

  private ChatTheme() {}

  /** Applies the FlatLaf defaults shared by every window. */
  public static void applyGlobalDefaults() {
    UIManager.put("Button.arc", 8);
    UIManager.put("Component.arc", 8);
    UIManager.put("TextComponent.arc", 8);
    UIManager.put("ScrollBar.width", 10);
    UIManager.put("ScrollBar.thumbArc", 999);
  }

  public static JButton createPrimaryButton(String text) {
    return createButton(text, PRIMARY, Color.WHITE);
  }

  public static JButton createSecondaryButton(String text) {
    return createButton(text, SURFACE_WHITE, TEXT_PRIMARY);
  }

  public static JTextField createTextField(int columns) {
    JTextField field = new JTextField(columns);
    field.setFont(FONT_BODY);
    field.setPreferredSize(new Dimension(field.getPreferredSize().width, BUTTON_HEIGHT));
    return field;
  }

  public static <T> JComboBox<T> createComboBox(T[] items) {
    JComboBox<T> combo = new JComboBox<>(items);
    combo.setFont(FONT_BODY);
    combo.setBackground(SURFACE_WHITE);
    combo.setPreferredSize(new Dimension(combo.getPreferredSize().width + 16, BUTTON_HEIGHT));
    return combo;
  }

  private static JButton createButton(String text, Color background, Color foreground) {
    JButton button = new JButton(text);
    button.setFont(FONT_BODY_BOLD);
    button.setBackground(background);
    button.setForeground(foreground);
    button.setFocusPainted(false);
    button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
    button.setPreferredSize(new Dimension(button.getPreferredSize().width, BUTTON_HEIGHT));
    return button;
  }
}
