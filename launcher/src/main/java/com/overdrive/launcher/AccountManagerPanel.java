package com.overdrive.launcher;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.util.UUID;
import java.util.prefs.Preferences;

final class AccountManagerPanel extends JPanel {
    private static final Preferences PREFS=Preferences.userRoot().node("com/overdrive/launcher");
    private static final Color BG=new Color(19,21,24), PANEL=new Color(30,34,38), BORDER=new Color(54,61,65), TEXT=new Color(235,239,237), MUTED=new Color(151,162,157), GREEN=new Color(30,190,115);
    AccountManagerPanel(){super(new BorderLayout(0,14));setOpaque(false);
        JPanel cards=new JPanel();cards.setOpaque(false);cards.setLayout(new BoxLayout(cards,BoxLayout.Y_AXIS));
        cards.add(accountCard("Local account","A local launcher profile stored on this computer. It does not authenticate you with Minecraft services.",true));
        cards.add(Box.createVerticalStrut(12));
        cards.add(accountCard("Microsoft account","Sign-in using Microsoft's official authentication flow. This option is shown here but is not enabled in this build.",false));
        add(cards,BorderLayout.NORTH);
        JPanel current=new JPanel(new BorderLayout());current.setBackground(PANEL);current.setBorder(new CompoundBorder(new LineBorder(BORDER),new EmptyBorder(16,18,16,18)));
        String username=PREFS.get("localAccountName","");
        current.add(new JLabel(username.isBlank()?"No local account created": "Current local profile: "+username),BorderLayout.CENTER);
        add(current,BorderLayout.CENTER);
    }
    private JPanel accountCard(String title,String text,boolean local){
        JPanel card=new JPanel(new BorderLayout(12,8));card.setBackground(PANEL);card.setBorder(new CompoundBorder(new LineBorder(BORDER),new EmptyBorder(18,18,18,18)));
        JLabel heading=new JLabel(title);heading.setForeground(TEXT);heading.setFont(new Font("Dialog",Font.BOLD,16));
        JTextArea desc=new JTextArea(text);desc.setWrapStyleWord(true);desc.setLineWrap(true);desc.setEditable(false);desc.setOpaque(false);desc.setForeground(MUTED);
        JButton action=new JButton(local?"Create local account":"Microsoft account");
        action.setBackground(local?GREEN:new Color(37,42,46));action.setForeground(local?Color.BLACK:TEXT);
        action.addActionListener(e->{if(local)createLocal();else JOptionPane.showMessageDialog(this,"Microsoft authentication is not implemented yet. No password or token is requested or stored.","Microsoft account",JOptionPane.INFORMATION_MESSAGE);});
        card.add(heading,BorderLayout.NORTH);card.add(desc,BorderLayout.CENTER);card.add(action,BorderLayout.SOUTH);card.setMaximumSize(new Dimension(Integer.MAX_VALUE,150));return card;
    }
    private void createLocal(){
        String name=JOptionPane.showInputDialog(this,"Choose a local profile name:","Create local account",JOptionPane.PLAIN_MESSAGE);
        if(name==null)return;name=name.trim();
        if(!name.matches("[A-Za-z0-9_]{3,16}")){JOptionPane.showMessageDialog(this,"Use 3–16 letters, numbers or underscores.","Invalid profile name",JOptionPane.WARNING_MESSAGE);return;}
        PREFS.put("localAccountName",name);PREFS.put("localAccountId",UUID.randomUUID().toString());PREFS.put("activeAccountType","local");
        JOptionPane.showMessageDialog(this,"Local profile created: "+name+"\nThis profile is for launcher organisation only; it is not a Minecraft login.","Account created",JOptionPane.INFORMATION_MESSAGE);
        removeAll();add(new AccountManagerPanel());revalidate();repaint();
    }
}
