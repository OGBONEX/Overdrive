package com.overdrive.launcher;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.nio.file.*;
import java.util.prefs.Preferences;

final class LauncherSettingsPanel extends JPanel {
    private static final Color BG = new Color(19, 21, 24);
    private static final Color PANEL = new Color(30, 34, 38);
    private static final Color PANEL2 = new Color(37, 42, 46);
    private static final Color BORDER = new Color(54, 61, 65);
    private static final Color TEXT = new Color(235, 239, 237);
    private static final Color MUTED = new Color(151, 162, 157);
    private static final Color GREEN = new Color(30, 190, 115);
    private static final Preferences PREFS = Preferences.userRoot().node("com/overdrive/launcher");
    private final JTextField gameDirectory = field();
    private final JTextField javaPath = field();
    private final JTextField customArgs = field();
    private final JComboBox<String> theme = combo("Dark", "Light", "System");
    private final JComboBox<String> defaultVersion = combo("Latest release", "1.21.1", "1.20.1");
    private final JComboBox<String> defaultLoader = combo("Fabric", "Quilt", "Forge", "NeoForge", "Vanilla");
    private final JComboBox<String> language = combo("English");
    private final JSpinner memory = new JSpinner(new SpinnerNumberModel(4, 2, 32, 1));
    private final JCheckBox closeAfterLaunch = check("Close launcher after starting Minecraft");
    private final JCheckBox reopenAfterCrash = check("Keep launcher open if the game closes");
    private final JCheckBox checkUpdates = check("Automatically check for launcher updates");
    private final JCheckBox prerelease = check("Include preview releases");
    private final JCheckBox telemetry = check("Share anonymous usage diagnostics");
    private final JCheckBox rememberInstance = check("Remember the last selected instance");
    private final JLabel message = label("Changes are stored on this computer.", 11, MUTED);

    private final Runnable themeChanged;

    LauncherSettingsPanel(Runnable themeChanged) {
        super(new BorderLayout(0, 12));
        this.themeChanged = themeChanged;
        setOpaque(false);
        JTabbedPane tabs = new JTabbedPane();
        tabs.setBackground(BG);
        tabs.setForeground(TEXT);
        tabs.addTab("General", scroll(form(
                row("Language", language),
                row("Default game version", defaultVersion),
                row("Default mod loader", defaultLoader),
                row("Startup", rememberInstance, closeAfterLaunch, reopenAfterCrash)
        )));
        tabs.addTab("Appearance", scroll(form(
                row("Theme", theme),
                note("OverDrive currently uses a dark interface. Theme selection is saved; additional theme rendering will be added with the appearance system.")
        )));
        tabs.addTab("Minecraft", scroll(form(
                row("Game directory", withBrowse(gameDirectory, false)),
                row("Memory allocation (GB)", memory),
                note("Memory is a per-instance launch preference. It does not reserve RAM until a game is launched.")
        )));
        tabs.addTab("Java", scroll(form(
                row("Java executable", withBrowse(javaPath, true)),
                row("Additional JVM arguments", customArgs),
                note("Leave Java executable blank to use the Java runtime selected by the launcher.")
        )));
        tabs.addTab("Accounts", scroll(form(
                note("Microsoft account sign-in is not available in this build."),
                note("When implemented, sign-in will use Microsoft's official authentication flow. Never enter your Microsoft password into this settings page.")
        )));
        tabs.addTab("Updates", scroll(form(
                row("Update preferences", checkUpdates, prerelease),
                note("Automatic downloading and installation of launcher updates is not implemented yet.")
        )));
        tabs.addTab("Privacy", scroll(form(
                row("Diagnostics", telemetry),
                note("Diagnostics are disabled by default. No telemetry is currently sent by this launcher.")
        )));
        load();
        add(tabs, BorderLayout.CENTER);
        JPanel bottom = new JPanel(new BorderLayout(10, 0));
        bottom.setOpaque(false);
        bottom.add(message, BorderLayout.CENTER);
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        JButton reset = button("Reset");
        reset.addActionListener(e -> { resetValues(); save(); });
        JButton save = button("Save changes");
        save.setBackground(GREEN);
        save.setForeground(new Color(15, 25, 20));
        save.addActionListener(e -> save());
        actions.add(reset);
        actions.add(save);
        bottom.add(actions, BorderLayout.EAST);
        add(bottom, BorderLayout.SOUTH);
    }

    private void load() {
        gameDirectory.setText(PREFS.get("gameDirectory", Path.of(System.getProperty("user.home"), ".overdrive", "game").toString()));
        javaPath.setText(PREFS.get("javaPath", ""));
        customArgs.setText(PREFS.get("jvmArgs", ""));
        theme.setSelectedItem(PREFS.get("theme", "Dark"));
        defaultVersion.setSelectedItem(PREFS.get("defaultVersion", "Latest release"));
        defaultLoader.setSelectedItem(PREFS.get("defaultLoader", "Fabric"));
        language.setSelectedItem(PREFS.get("language", "English"));
        memory.setValue(PREFS.getInt("memoryGb", 4));
        closeAfterLaunch.setSelected(PREFS.getBoolean("closeAfterLaunch", false));
        reopenAfterCrash.setSelected(PREFS.getBoolean("reopenAfterCrash", true));
        checkUpdates.setSelected(PREFS.getBoolean("checkUpdates", true));
        prerelease.setSelected(PREFS.getBoolean("prerelease", false));
        telemetry.setSelected(PREFS.getBoolean("telemetry", false));
        rememberInstance.setSelected(PREFS.getBoolean("rememberInstance", true));
    }

    private void save() {
        PREFS.put("gameDirectory", gameDirectory.getText().trim());
        PREFS.put("javaPath", javaPath.getText().trim());
        PREFS.put("jvmArgs", customArgs.getText().trim());
        PREFS.put("theme", String.valueOf(theme.getSelectedItem()));
        PREFS.put("defaultVersion", String.valueOf(defaultVersion.getSelectedItem()));
        PREFS.put("defaultLoader", String.valueOf(defaultLoader.getSelectedItem()));
        PREFS.put("language", String.valueOf(language.getSelectedItem()));
        PREFS.putInt("memoryGb", (Integer) memory.getValue());
        PREFS.putBoolean("closeAfterLaunch", closeAfterLaunch.isSelected());
        PREFS.putBoolean("reopenAfterCrash", reopenAfterCrash.isSelected());
        PREFS.putBoolean("checkUpdates", checkUpdates.isSelected());
        PREFS.putBoolean("prerelease", prerelease.isSelected());
        PREFS.putBoolean("telemetry", telemetry.isSelected());
        PREFS.putBoolean("rememberInstance", rememberInstance.isSelected());
        try { PREFS.flush(); message.setText("Saved. Your preferences will be available next time."); themeChanged.run(); }
        catch (Exception ex) { message.setText("Could not save settings: " + ex.getMessage()); }
    }

    private void resetValues() {
        try { PREFS.clear(); } catch (Exception ignored) { }
        load();
        message.setText("Default settings restored."); themeChanged.run();
    }

    private JPanel form(Component... components) {
        JPanel p = new JPanel();
        p.setOpaque(false);
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(new EmptyBorder(14, 4, 14, 4));
        for (Component component : components) {
            JPanel card = new JPanel(new BorderLayout(12, 6));
            card.setBackground(PANEL);
            card.setBorder(new CompoundBorder(LauncherUi.roundedBorder(BORDER, 14), new EmptyBorder(14, 15, 14, 15)));
            card.add(component, BorderLayout.CENTER);
            card.setAlignmentX(Component.LEFT_ALIGNMENT);
            card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 100));
            p.add(card);
            p.add(Box.createVerticalStrut(9));
        }
        return p;
    }

    private Component row(String title, Component... controls) {
        JPanel p = new JPanel(new BorderLayout(12, 8));
        p.setOpaque(false);
        p.add(label(title, 13, TEXT), BorderLayout.NORTH);
        JPanel line = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        line.setOpaque(false);
        for (Component control : controls) line.add(control);
        p.add(line, BorderLayout.CENTER);
        return p;
    }

    private Component note(String text) {
        return label("<html><div style='width:620px'>" + text.replace("&", "&amp;").replace("<", "&lt;") + "</div></html>", 12, MUTED);
    }

    private JScrollPane scroll(Component component) {
        JScrollPane pane = new JScrollPane(component);
        pane.setBorder(null);
        pane.getViewport().setBackground(BG);
        pane.setBackground(BG);
        return pane;
    }

    private JPanel withBrowse(JTextField target, boolean file) {
        JPanel p = new JPanel(new BorderLayout(8, 0));
        p.setOpaque(false);
        p.add(target, BorderLayout.CENTER);
        JButton browse = button("Browse…");
        browse.addActionListener(e -> {
            JFileChooser chooser = new JFileChooser();
            chooser.setFileSelectionMode(file ? JFileChooser.FILES_ONLY : JFileChooser.DIRECTORIES_ONLY);
            if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION)
                target.setText(chooser.getSelectedFile().toPath().toString());
        });
        p.add(browse, BorderLayout.EAST);
        p.setPreferredSize(new Dimension(650, 34));
        return p;
    }

    private JTextField field() {
        JTextField f = new JTextField();
        f.setBackground(PANEL2); f.setForeground(TEXT); f.setCaretColor(TEXT);
        f.setBorder(new CompoundBorder(new LineBorder(BORDER), new EmptyBorder(7, 9, 7, 9)));
        f.setPreferredSize(new Dimension(450, 34));
        return f;
    }

    private JComboBox<String> combo(String... values) {
        JComboBox<String> c = new JComboBox<>(values);
        c.setBackground(PANEL2); c.setForeground(TEXT);
        return c;
    }

    private JCheckBox check(String text) {
        JCheckBox c = new JCheckBox(text);
        c.setOpaque(false); c.setForeground(TEXT);
        return c;
    }

    private JButton button(String text) {
        JButton b = new JButton(text);
        b.setForeground(TEXT); b.setBackground(PANEL2);
        b.setBorder(new CompoundBorder(new LineBorder(BORDER), new EmptyBorder(7, 12, 7, 12)));
        b.setFocusPainted(false);
        return b;
    }

    private JLabel label(String text, int size, Color color) {
        JLabel l = new JLabel(text);
        l.setFont(new Font("Dialog", Font.PLAIN, size)); l.setForeground(color);
        return l;
    }
}
