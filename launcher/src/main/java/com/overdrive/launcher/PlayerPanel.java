package com.overdrive.launcher;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;

final class PlayerPanel extends JPanel {
    private static final Path SKINS_AND_CAPES = Path.of(System.getProperty("user.home"), ".overdrive", "skins-and-capes");
    private static final java.util.prefs.Preferences PREFS =
            java.util.prefs.Preferences.userRoot().node("com/overdrive/launcher");
    private static final Color PANEL = new Color(30, 34, 38);
    private static final Color PANEL2 = new Color(37, 42, 46);
    private static final Color BORDER = new Color(54, 61, 65);
    private static final Color TEXT = new Color(235, 239, 237);
    private static final Color MUTED = new Color(151, 162, 157);
    private static final Color GREEN = new Color(30, 190, 115);

    private final JLabel skinPreview = previewLabel();
    private final JLabel capePreview = previewLabel();
    private final JLabel skinState = new JLabel();
    private final JLabel capeState = new JLabel();

    PlayerPanel() {
        super(new BorderLayout(14, 14));
        setOpaque(false);
        JPanel top = new JPanel(new BorderLayout(14, 0));
        top.setOpaque(false);
        top.add(profileCard(), BorderLayout.CENTER);
        top.add(previewCard(), BorderLayout.EAST);
        add(top, BorderLayout.NORTH);

        JPanel directory = new JPanel();
        directory.setLayout(new BoxLayout(directory, BoxLayout.Y_AXIS));
        directory.setBackground(PANEL);
        directory.setBorder(new CompoundBorder(new LineBorder(BORDER), new EmptyBorder(18, 18, 18, 18)));
        JLabel title = new JLabel("OverDrive players");
        title.setForeground(TEXT);
        title.setFont(new Font("Dialog", Font.BOLD, 16));
        JLabel note = new JLabel("<html>Player discovery and shared in-game skins and capes require the OverDrive online profile service. "
                + "It is not connected yet, so this page will not show invented or local-only players as online.</html>");
        note.setForeground(MUTED);
        note.setFont(new Font("Dialog", Font.PLAIN, 12));
        note.setBorder(new EmptyBorder(10, 0, 0, 0));
        directory.add(title);
        directory.add(note);
        add(directory, BorderLayout.CENTER);
        refreshPreviews();
    }

    private JPanel profileCard() {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(PANEL);
        card.setBorder(new CompoundBorder(new LineBorder(BORDER), new EmptyBorder(18, 18, 18, 18)));
        String username = PREFS.get("localAccountName", "No local profile");
        JLabel heading = new JLabel("Your player profile");
        heading.setForeground(TEXT);
        heading.setFont(new Font("Dialog", Font.BOLD, 17));
        JLabel name = new JLabel(username);
        name.setForeground(GREEN);
        name.setFont(new Font("Dialog", Font.BOLD, 14));
        JLabel help = new JLabel("<html>PNG skins and capes are saved to this computer. They are not yet published to other players "
                + "or applied by the in-game renderer.</html>");
        help.setForeground(MUTED);
        help.setFont(new Font("Dialog", Font.PLAIN, 12));
        help.setBorder(new EmptyBorder(10, 0, 14, 0));
        card.add(heading);
        card.add(Box.createVerticalStrut(8));
        card.add(name);
        card.add(help);

        JButton uploadSkin = actionButton("Upload skin PNG");
        uploadSkin.addActionListener(e -> chooseSkinOrCape("skin"));
        JButton removeSkin = actionButton("Remove skin");
        removeSkin.addActionListener(e -> removeSkinOrCape("skin"));
        JButton uploadCape = actionButton("Upload cape PNG");
        uploadCape.addActionListener(e -> chooseSkinOrCape("cape"));
        JButton removeCape = actionButton("Remove cape");
        removeCape.addActionListener(e -> removeSkinOrCape("cape"));
        JPanel skinActions = new JPanel(new FlowLayout(FlowLayout.LEFT, 7, 0));
        skinActions.setOpaque(false);
        skinActions.add(uploadSkin);
        skinActions.add(removeSkin);
        JPanel capeActions = new JPanel(new FlowLayout(FlowLayout.LEFT, 7, 0));
        capeActions.setOpaque(false);
        capeActions.add(uploadCape);
        capeActions.add(removeCape);
        card.add(skinActions);
        card.add(Box.createVerticalStrut(8));
        card.add(capeActions);
        return card;
    }

    private JPanel previewCard() {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(PANEL);
        card.setBorder(new CompoundBorder(new LineBorder(BORDER), new EmptyBorder(14, 14, 14, 14)));
        JLabel title = new JLabel("Skins & Capes preview");
        title.setForeground(TEXT);
        title.setFont(new Font("Dialog", Font.BOLD, 14));
        skinPreview.setAlignmentX(Component.CENTER_ALIGNMENT);
        capePreview.setAlignmentX(Component.CENTER_ALIGNMENT);
        skinState.setForeground(MUTED);
        capeState.setForeground(MUTED);
        skinState.setFont(new Font("Dialog", Font.PLAIN, 11));
        capeState.setFont(new Font("Dialog", Font.PLAIN, 11));
        card.add(title);
        card.add(Box.createVerticalStrut(10));
        card.add(skinPreview);
        card.add(skinState);
        card.add(Box.createVerticalStrut(12));
        card.add(capePreview);
        card.add(capeState);
        return card;
    }

    private void chooseSkinOrCape(String type) {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Choose " + type + " PNG");
        chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("PNG images", "png"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        try {
            BufferedImage image = ImageIO.read(chooser.getSelectedFile());
            if (image == null) throw new IOException("The selected file is not a valid PNG image.");
            boolean valid = type.equals("skin")
                    ? (image.getWidth() == 64 && (image.getHeight() == 64 || image.getHeight() == 32))
                    : (image.getWidth() == 64 && image.getHeight() == 32);
            if (!valid) {
                throw new IOException(type.equals("skin")
                        ? "Skin must be 64×64 (modern) or 64×32 (legacy)."
                        : "Cape must be 64×32 pixels.");
            }
            Files.createDirectories(SKINS_AND_CAPES);
            Path destination = SKINS_AND_CAPES.resolve(type + ".png");
            Files.copy(chooser.getSelectedFile().toPath(), destination, StandardCopyOption.REPLACE_EXISTING);
            refreshPreviews();
            JOptionPane.showMessageDialog(this,
                    type.substring(0, 1).toUpperCase() + type.substring(1)
                            + " saved locally. Online sharing and in-game rendering are not enabled yet.",
                    "OverDrive Player", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, ex.getMessage(), "Invalid " + type, JOptionPane.WARNING_MESSAGE);
        }
    }

    private void removeSkinOrCape(String type) {
        try {
            Files.deleteIfExists(SKINS_AND_CAPES.resolve(type + ".png"));
            refreshPreviews();
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(this, "Could not remove " + type + ": " + ex.getMessage(),
                    "OverDrive Player", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void refreshPreviews() {
        loadPreview("skin", skinPreview, skinState, 96, 96);
        loadPreview("cape", capePreview, capeState, 128, 64);
    }

    private void loadPreview(String type, JLabel target, JLabel state, int width, int height) {
        Path file = SKINS_AND_CAPES.resolve(type + ".png");
        try {
            if (Files.isRegularFile(file)) {
                BufferedImage image = ImageIO.read(file.toFile());
                target.setIcon(new ImageIcon(image.getScaledInstance(width, height, Image.SCALE_REPLICATE)));
                target.setText("");
                state.setText(type.equals("skin") ? "Skin saved" : "Cape saved");
            } else {
                target.setIcon(null);
                target.setText(type.equals("skin") ? "No skin uploaded" : "No cape uploaded");
                target.setForeground(MUTED);
                state.setText("Not set");
            }
        } catch (IOException ex) {
            target.setIcon(null);
            target.setText("Preview unavailable");
            state.setText("Could not read PNG");
        }
    }

    private JLabel previewLabel() {
        JLabel label = new JLabel();
        label.setPreferredSize(new Dimension(140, 100));
        label.setHorizontalAlignment(SwingConstants.CENTER);
        label.setOpaque(true);
        label.setBackground(PANEL2);
        label.setForeground(MUTED);
        return label;
    }

    private JButton actionButton(String text) {
        JButton button = new JButton(text);
        button.setForeground(TEXT);
        button.setBackground(PANEL2);
        button.setBorder(new CompoundBorder(new LineBorder(BORDER), new EmptyBorder(7, 10, 7, 10)));
        button.setFocusPainted(false);
        button.setFont(new Font("Dialog", Font.BOLD, 11));
        return button;
    }
}
