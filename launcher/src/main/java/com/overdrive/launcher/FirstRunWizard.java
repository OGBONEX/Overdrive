package com.overdrive.launcher;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;

final class FirstRunWizard {
    private static final Color BG = new Color(13, 13, 15);
    private static final Color PANEL = new Color(24, 24, 28);
    private static final Color TEXT = new Color(245, 242, 243);
    private static final Color MUTED = new Color(166, 158, 163);

    static void show(JFrame owner, Runnable completed) {
        List<String> titles = List.of("Welcome to AstraX", "Discover Minecraft content", "Organise your instances", "Manage your accounts", "You're ready to go");
        List<String> descriptions = List.of(
            "Your Minecraft Java companion. This quick tour introduces the main parts of the launcher.",
            "Discover mods, modpacks, resource packs and shaders from Modrinth. Search, filter, sort and save projects to your library.",
            "Create separate instances to keep Minecraft versions, mods, resource packs and configurations organised.",
            "Sign in to Minecraft Java Edition with Microsoft's official device-code flow. You can also create a separate AstraX account for shared skins and capes.",
            "You're all set. Explore Discover, create an instance, or configure your launcher settings whenever you're ready."
        );
        JDialog dialog = new JDialog(owner, "Welcome to AstraX", true);
        dialog.setSize(580, 360); dialog.setLocationRelativeTo(owner); dialog.setLayout(new BorderLayout()); dialog.getContentPane().setBackground(BG);
        JPanel content = new JPanel(new BorderLayout(12,12)); content.setBackground(BG); content.setBorder(new EmptyBorder(30,34,24,34));
        JLabel step = new JLabel(); step.setForeground(MUTED);
        JLabel title = new JLabel(); title.setForeground(TEXT); title.setFont(new Font("Dialog",Font.BOLD,23));
        JTextArea description = new JTextArea(); description.setWrapStyleWord(true); description.setLineWrap(true); description.setEditable(false); description.setOpaque(false); description.setForeground(MUTED); description.setFont(new Font("Dialog",Font.PLAIN,14));
        content.add(step,BorderLayout.NORTH); content.add(title,BorderLayout.CENTER); content.add(description,BorderLayout.SOUTH);
        JPanel footer = new JPanel(new BorderLayout()); footer.setBackground(PANEL); footer.setBorder(new EmptyBorder(14,22,14,22));
        JButton next = LauncherUi.button("Next", new Color(134, 24, 237), new Color(12,28,20));
        footer.add(new JLabel("  AstraX setup"),BorderLayout.WEST); footer.add(next,BorderLayout.EAST);
        final int[] index={0};
        Runnable render=()->{step.setText("STEP "+(index[0]+1)+" OF "+titles.size());title.setText(titles.get(index[0]));description.setText(descriptions.get(index[0]));next.setText(index[0]==titles.size()-1?"Finish":"Next");};
        next.addActionListener(e->{if(index[0]<titles.size()-1){index[0]++;render.run();}else{completed.run();dialog.dispose();}});
        dialog.add(content,BorderLayout.CENTER);dialog.add(footer,BorderLayout.SOUTH);render.run();dialog.setVisible(true);
    }
}
