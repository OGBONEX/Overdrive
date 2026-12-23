package com.overdrive.launcher;

import javax.swing.*;
import javax.swing.border.AbstractBorder;
import javax.swing.border.Border;
import java.awt.*;
import java.awt.geom.RoundRectangle2D;

final class LauncherUi {
    private static final Color SYSTEM_PANEL_BACKGROUND = UIManager.getColor("Panel.background");
    private LauncherUi() {}


    /** Apply the selected appearance to both standard Swing widgets and the launcher's custom panels. */
    static void applyTheme(Component root, String selected) {
        Color systemPanel = SYSTEM_PANEL_BACKGROUND;
        boolean light = "Light".equalsIgnoreCase(selected) || ("System".equalsIgnoreCase(selected) && systemPanel != null && luminance(systemPanel) >= 128);
        UIManager.put("Panel.background", light ? new Color(246, 247, 249) : new Color(13, 13, 15));
        UIManager.put("OptionPane.background", light ? new Color(246, 247, 249) : new Color(24, 24, 28));
        UIManager.put("OptionPane.messageForeground", light ? new Color(35, 35, 40) : new Color(245, 242, 243));
        UIManager.put("TabbedPane.background", light ? new Color(246, 247, 249) : new Color(13, 13, 15));
        UIManager.put("TabbedPane.foreground", light ? new Color(35, 35, 40) : new Color(245, 242, 243));
        applyThemeTree(root, light);
        SwingUtilities.updateComponentTreeUI(SwingUtilities.getWindowAncestor(root) == null ? root : SwingUtilities.getWindowAncestor(root));
        applyThemeTree(root, light);
    }

    private static void applyThemeTree(Component component, boolean light) {
        if (component instanceof JComponent jc) {
            Color bg = jc.getBackground();
            if (bg != null && !isAccent(bg)) {
                if (saturation(bg) < .30f && luminance(bg) < 100) {
                    int lift = bg.getRed() < 20 ? 0 : bg.getRed() < 32 ? 8 : 16;
                    if (light) jc.setBackground(new Color(255-lift, 255-lift, 255-lift));
                } else if (light && luminance(bg) < 150 && saturation(bg) < .30f) {
                    jc.setBackground(new Color(238, 240, 243));
                } else if (!light && luminance(bg) > 220 && saturation(bg) < .30f) {
                    int shade = luminance(bg) > 250 ? 13 : luminance(bg) > 243 ? 18 : luminance(bg) > 235 ? 24 : 35;
                    jc.setBackground(new Color(shade, shade, shade));
                }
            }
            Color fg = jc.getForeground();
            if (fg != null && !isAccent(fg)) {
                if (light && luminance(fg) > 155 && saturation(fg) < .28f)
                    jc.setForeground(luminance(fg) > 210 ? new Color(32, 34, 39) : new Color(105, 108, 115));
                else if (!light && luminance(fg) < 115 && saturation(fg) < .28f)
                    jc.setForeground(new Color(235, 235, 238));
            }
        }
        if (component instanceof Container container)
            for (Component child : container.getComponents()) applyThemeTree(child, light);
    }

    private static int luminance(Color c) { return (int)(.2126*c.getRed()+.7152*c.getGreen()+.0722*c.getBlue()); }
    private static float saturation(Color c) {
        float max=Math.max(c.getRed(),Math.max(c.getGreen(),c.getBlue()))/255f;
        float min=Math.min(c.getRed(),Math.min(c.getGreen(),c.getBlue()))/255f;
        return max==0?0:(max-min)/max;
    }
    private static boolean isAccent(Color c) { return saturation(c)>.38f; }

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

    /** Fade newly mounted page content without changing its layout. */
    static JPanel pageTransition(JComponent child) {
        JPanel wrapper = new JPanel(new BorderLayout()) {
            float opacity = 0f;
            @Override protected void paintChildren(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setComposite(AlphaComposite.SrcOver.derive(opacity));
                g.translate(0, Math.round((1f - opacity) * 16f));
                super.paintChildren(g);
                g.dispose();
            }
            void progress(float value) { opacity = value; repaint(); }
            @Override public void addNotify() {
                super.addNotify();
                final long start = System.nanoTime();
                javax.swing.Timer timer = new javax.swing.Timer(16, null);
                timer.addActionListener(e -> {
                    if (!isDisplayable()) { timer.stop(); return; }
                    float t = Math.min(1f, (System.nanoTime() - start) / 180_000_000f);
                    progress(t * t * (3f - 2f * t));
                    if (t >= 1f) timer.stop();
                });
                timer.start();
            }
        };
        wrapper.setOpaque(false);
        wrapper.add(child, BorderLayout.CENTER);
        return wrapper;
    }

    /** Highlight a card only while the pointer is over it or its children. */
    static void animateCard(JPanel card, Color normal, Color highlight) {
        final float[] amount = {0f}, from = {0f}, target = {0f};
        final long[] start = {0L};
        javax.swing.Timer timer = new javax.swing.Timer(16, null);
        timer.addActionListener(e -> {
            if (!card.isDisplayable()) { timer.stop(); return; }
            float t = Math.min(1f, (System.nanoTime() - start[0]) / 160_000_000f);
            float eased = t * t * (3f - 2f * t);
            amount[0] = from[0] + (target[0] - from[0]) * eased;
            card.setBorder(BorderFactory.createCompoundBorder(
                    roundedBorder(blend(normal, highlight, amount[0]), 14),
                    BorderFactory.createEmptyBorder(14, 14, 14, 14)));
            if (t >= 1f) timer.stop();
        });
        java.awt.event.MouseAdapter listener = new java.awt.event.MouseAdapter() {
            private void move(float value) {
                if (target[0] == value) return;
                from[0] = amount[0]; target[0] = value;
                start[0] = System.nanoTime(); timer.restart();
            }
            @Override public void mouseEntered(java.awt.event.MouseEvent e) { move(1f); }
            @Override public void mouseExited(java.awt.event.MouseEvent e) {
                Point p = SwingUtilities.convertPoint(e.getComponent(), e.getPoint(), card);
                if (!card.contains(p)) move(0f);
            }
        };
        installCardListener(card, listener);
        card.addHierarchyListener(e -> { if (!card.isDisplayable()) timer.stop(); });
    }

    private static void installCardListener(Component component, java.awt.event.MouseListener listener) {
        component.addMouseListener(listener);
        if (component instanceof Container container)
            for (Component child : container.getComponents()) installCardListener(child, listener);
    }

    /** Animated placeholder while search results are being fetched. */
    static JComponent loadingSkeleton(Color base, Color shine) {
        return new JComponent() {
            private final long start = System.nanoTime();
            private final javax.swing.Timer timer = new javax.swing.Timer(30, e -> repaint());
            { setPreferredSize(new Dimension(320, 210)); }
            @Override public void addNotify() { super.addNotify(); timer.start(); }
            @Override public void removeNotify() { timer.stop(); super.removeNotify(); }
            @Override protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                float phase = (float)((System.nanoTime()-start)%1400000000L)/1400000000f;
                int w = Math.max(40, (getWidth()-16)/2);
                for (int i=0; i<4; i++) {
                    int x=(i%2)*(w+16), y=(i/2)*104;
                    g.setColor(base); g.fillRoundRect(x,y,w,88,14,14);
                    g.setColor(blend(base,shine,(float)(0.25+0.25*Math.sin(phase*Math.PI*2))));
                    g.fillRoundRect(x+12,y+12,38,38,9,9);
                    g.fillRoundRect(x+60,y+15,Math.max(8,w-78),9,6,6);
                    g.fillRoundRect(x+60,y+33,Math.max(8,(w-78)/2),7,5,5);
                    g.fillRoundRect(x+12,y+61,Math.max(8,w-24),7,5,5);
                }
                g.dispose();
            }
        };
    }

    /** Animate the combo's outline while its popup opens and closes. */
    static void animateCombo(JComboBox<?> combo, Color normal, Color highlight) {
        final float[] amount={0}, from={0}, target={0};
        final long[] start={0};
        javax.swing.Timer timer=new javax.swing.Timer(16,null);
        timer.addActionListener(e->{
            if (!combo.isDisplayable()) { timer.stop(); return; }
            float t=Math.min(1f,(System.nanoTime()-start[0])/140_000_000f);
            float eased=t*t*(3f-2f*t);
            amount[0]=from[0]+(target[0]-from[0])*eased;
            combo.setBorder(roundedBorder(blend(normal,highlight,amount[0]),10));
            if(t>=1f) timer.stop();
        });
        combo.addPopupMenuListener(new javax.swing.event.PopupMenuListener() {
            private void move(float value) {
                from[0]=amount[0]; target[0]=value; start[0]=System.nanoTime(); timer.restart();
            }
            public void popupMenuWillBecomeVisible(javax.swing.event.PopupMenuEvent e) { move(1f); }
            public void popupMenuWillBecomeInvisible(javax.swing.event.PopupMenuEvent e) { move(0f); }
            public void popupMenuCanceled(javax.swing.event.PopupMenuEvent e) { move(0f); }
        });
        combo.addHierarchyListener(e->{ if(!combo.isDisplayable()) timer.stop(); });
    }

    static void styleField(JTextField field, Color background, Color foreground, Color border) {
        field.setBackground(background);
        field.setForeground(foreground);
        field.setCaretColor(foreground);
        field.setBorder(BorderFactory.createCompoundBorder(
                roundedBorder(border, 10), BorderFactory.createEmptyBorder(7, 10, 7, 10)));
    }
}
