package com.overdrive.launcher;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;

/** Transient launcher feedback. All UI mutations run on the EDT. */
final class LauncherFeedback {
    private final JFrame frame;
    private JWindow toast;
    private javax.swing.Timer animation;

    LauncherFeedback(JFrame frame) { this.frame = frame; }

    void notify(String message) {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(() -> notify(message)); return;
        }
        if (toast != null) toast.dispose();
        if (animation != null) animation.stop();
        JWindow window = new JWindow(frame);
        toast = window;
        window.setBackground(new Color(0, 0, 0, 0));
        JPanel panel = new JPanel(new BorderLayout(10, 0)) {
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(new Color(28, 22, 38));
                g.fill(new RoundRectangle2D.Float(0, 0, getWidth(), getHeight(), 16, 16));
                g.setColor(new Color(134, 24, 237));
                g.fillRoundRect(0, 9, 4, Math.max(1, getHeight()-18), 4, 4);
                g.dispose();
            }
        };
        panel.setOpaque(false);
        panel.setBorder(BorderFactory.createEmptyBorder(13, 18, 13, 18));
        JLabel label = new JLabel(message);
        label.setForeground(new Color(245, 242, 243));
        label.setFont(new Font("Dialog", Font.PLAIN, 13));
        panel.add(label);
        window.setContentPane(panel);
        window.pack();
        int width = Math.min(Math.max(240, window.getWidth()), Math.max(240, frame.getWidth()-40));
        window.setSize(width, window.getHeight());
        position(window, 12);
        window.setVisible(true);
        long start = System.nanoTime();
        javax.swing.Timer timer = new javax.swing.Timer(16, null);
        animation = timer;
        timer.addActionListener(e -> {
            if (!frame.isShowing() || toast != window) { timer.stop(); window.dispose(); return; }
            long ms = (System.nanoTime()-start)/1_000_000;
            if (ms < 180) position(window, Math.round(12*(1-ease(ms/180f))));
            else if (ms > 2600) position(window, Math.round(12*ease(Math.min(1f,(ms-2600)/180f))));
            else position(window, 0);
            if (ms >= 2780) { timer.stop(); window.dispose(); if (toast == window) toast = null; }
        });
        timer.start();
    }

    private static float ease(float t) { return t*t*(3-2*t); }
    private void position(JWindow window, int offset) {
        window.setLocation(frame.getX()+frame.getWidth()-window.getWidth()-22,
                frame.getY()+frame.getHeight()-window.getHeight()-48+offset);
    }
}
