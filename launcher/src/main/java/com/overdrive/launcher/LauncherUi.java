package com.overdrive.launcher;

import javax.swing.*;
import javax.swing.border.AbstractBorder;
import javax.swing.border.Border;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

final class LauncherUi {
    private LauncherUi() {}

    static Border roundedBorder(Color color, int radius) {
        return new AbstractBorder() {
            @Override public Insets getBorderInsets(Component c) { return new Insets(1, 1, 1, 1); }
            @Override public Insets getBorderInsets(Component c, Insets insets) {
                insets.set(1, 1, 1, 1);
                return insets;
            }
            @Override public void paintBorder(Component c, Graphics graphics, int x, int y, int width, int height) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(color);
                g.draw(new RoundRectangle2D.Float(x + .5f, y + .5f, width - 1f, height - 1f, radius, radius));
                g.dispose();
            }
        };
    }

    static JPanel card(LayoutManager layout, Color background, int radius) {
        JPanel panel = new JPanel(layout) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(getBackground());
                g.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), radius, radius));
                g.dispose();
                super.paintComponent(graphics);
            }
        };
        panel.setOpaque(false);
        panel.setBackground(background);
        panel.setBorder(roundedBorder(new Color(54, 61, 65), radius));
        return panel;
    }

    static JButton button(String text, Color background, Color foreground) {
        JButton button = new JButton(text) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                Color fill = isEnabled() ? getBackground() : new Color(48, 52, 55);
                if (getModel().isPressed()) fill = fill.darker();
                else if (getModel().isRollover()) fill = fill.brighter();
                g.setColor(fill);
                g.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 12, 12));
                g.setColor(new Color(255, 255, 255, 24));
                g.draw(new RoundRectangle2D.Float(.5f, .5f, getWidth()-1f, getHeight()-1f, 12, 12));
                g.dispose();
                super.paintComponent(graphics);
            }
        };
        button.setBackground(background);
        button.setForeground(foreground);
        button.setFont(new Font("Dialog", Font.BOLD, 12));
        button.setBorder(BorderFactory.createEmptyBorder(8, 14, 8, 14));
        button.setFocusPainted(false);
        button.setContentAreaFilled(false);
        button.setOpaque(false);
        button.setRolloverEnabled(true);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        animateHover(button);
        return button;
    }

    /** Short, eased transitions; timers stop as soon as the target is reached. */
    static void animateHover(AbstractButton button) {
        Color base = button.getBackground();
        Color hover = blend(base, Color.WHITE, 0.12f);
        final Color[] from = {base}, target = {base};
        final long[] start = {0L};
        javax.swing.Timer timer = new javax.swing.Timer(16, null);
        timer.addActionListener(e -> {
            if (!button.isDisplayable()) { timer.stop(); return; }
            float t = Math.min(1f, (System.nanoTime() - start[0]) / 150_000_000f);
            float eased = t * t * (3f - 2f * t);
            button.setBackground(blend(from[0], target[0], eased));
            if (t >= 1f) timer.stop();
        });
        button.getModel().addChangeListener(e -> {
            Color next = button.isEnabled() && button.getModel().isRollover() ? hover : base;
            if (next.equals(target[0])) return;
            from[0] = button.getBackground();
            target[0] = next;
            start[0] = System.nanoTime();
            timer.restart();
        });
        button.addHierarchyListener(e -> { if (!button.isDisplayable()) timer.stop(); });
    }

    private static Color blend(Color a, Color b, float t) {
        return new Color(Math.round(a.getRed() + (b.getRed() - a.getRed()) * t),
                Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }

    static void styleField(JTextField field, Color background, Color foreground, Color border) {
        field.setBackground(background);
        field.setForeground(foreground);
        field.setCaretColor(foreground);
        field.setBorder(BorderFactory.createCompoundBorder(
                roundedBorder(border, 10), BorderFactory.createEmptyBorder(7, 10, 7, 10)));
    }
}
