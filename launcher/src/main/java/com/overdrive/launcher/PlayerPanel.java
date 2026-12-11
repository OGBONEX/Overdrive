package com.overdrive.launcher;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.util.concurrent.ExecutionException;

final class PlayerPanel extends JPanel {
    private static final Path FILES=Path.of(System.getProperty("user.home"),".overdrive","skins-and-capes");
    private static final Color PANEL=new Color(30,34,38),PANEL2=new Color(37,42,46),BORDER=new Color(54,61,65),TEXT=new Color(235,239,237),MUTED=new Color(151,162,157),GREEN=new Color(30,190,115);
    private final JLabel skinPreview=preview(),capePreview=preview(),accountState=new JLabel();
    PlayerPanel(){super(new BorderLayout(14,14));setOpaque(false);
        JPanel top=new JPanel(new BorderLayout(14,0));top.setOpaque(false);top.add(profileCard(),BorderLayout.CENTER);top.add(previews(),BorderLayout.EAST);add(top,BorderLayout.NORTH);
        JPanel directory=new JPanel();directory.setLayout(new BoxLayout(directory,BoxLayout.Y_AXIS));directory.setBackground(PANEL);directory.setBorder(new CompoundBorder(new LineBorder(BORDER),new EmptyBorder(18,18,18,18)));
        JLabel title=new JLabel("OverDrive players");title.setForeground(TEXT);title.setFont(new Font("Dialog",Font.BOLD,16));
        JLabel note=new JLabel("<html>Uploaded skins and capes are stored on the OverDrive service and can be looked up by OverDrive player ID. In-game player matching is still being integrated.</html>");note.setForeground(MUTED);
        directory.add(title);directory.add(Box.createVerticalStrut(8));directory.add(note);add(directory,BorderLayout.CENTER);refresh();
    }
    private JPanel profileCard(){JPanel card=new JPanel();card.setLayout(new BoxLayout(card,BoxLayout.Y_AXIS));card.setBackground(PANEL);card.setBorder(new CompoundBorder(new LineBorder(BORDER),new EmptyBorder(18,18,18,18)));
        JLabel heading=new JLabel("Your player profile");heading.setForeground(TEXT);heading.setFont(new Font("Dialog",Font.BOLD,17));
        accountState.setForeground(GREEN);JLabel help=new JLabel("<html>Upload a 64×64 or 64×32 PNG skin, or a 64×32 PNG cape. Sign in to an OverDrive account before uploading.</html>");help.setForeground(MUTED);
        JButton skin=button("Upload skin PNG"),cape=button("Upload cape PNG"),removeSkin=button("Remove skin"),removeCape=button("Remove cape");
        skin.addActionListener(e->choose("skin"));cape.addActionListener(e->choose("cape"));removeSkin.addActionListener(e->remove("skin"));removeCape.addActionListener(e->remove("cape"));
        JPanel a=new JPanel(new FlowLayout(FlowLayout.LEFT));a.setOpaque(false);a.add(skin);a.add(removeSkin);JPanel b=new JPanel(new FlowLayout(FlowLayout.LEFT));b.setOpaque(false);b.add(cape);b.add(removeCape);
        card.add(heading);card.add(Box.createVerticalStrut(8));card.add(accountState);card.add(Box.createVerticalStrut(8));card.add(help);card.add(a);card.add(b);return card;
    }
    private JPanel previews(){JPanel p=new JPanel();p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));p.setBackground(PANEL);p.setBorder(new CompoundBorder(new LineBorder(BORDER),new EmptyBorder(14,14,14,14)));
        JLabel title=new JLabel("Skins & Capes preview");title.setForeground(TEXT);title.setFont(new Font("Dialog",Font.BOLD,14));skinPreview.setAlignmentX(Component.CENTER_ALIGNMENT);capePreview.setAlignmentX(Component.CENTER_ALIGNMENT);
        p.add(title);p.add(Box.createVerticalStrut(10));p.add(skinPreview);p.add(Box.createVerticalStrut(10));p.add(capePreview);return p;
    }
    private void choose(String kind){JFileChooser chooser=new JFileChooser();chooser.setDialogTitle("Choose "+kind+" PNG");chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("PNG images","png"));if(chooser.showOpenDialog(this)!=JFileChooser.APPROVE_OPTION)return;
        try{BufferedImage image=ImageIO.read(chooser.getSelectedFile());if(image==null)throw new IOException("Not a valid PNG.");boolean valid=kind.equals("skin")?image.getWidth()==64&&(image.getHeight()==64||image.getHeight()==32):image.getWidth()==64&&image.getHeight()==32;if(!valid)throw new IOException(kind.equals("skin")?"Skin must be 64×64 or 64×32.":"Cape must be 64×32.");
            byte[] bytes=Files.readAllBytes(chooser.getSelectedFile().toPath());Files.createDirectories(FILES);Files.copy(chooser.getSelectedFile().toPath(),FILES.resolve(kind+".png"),StandardCopyOption.REPLACE_EXISTING);refresh();
            if(!OverDriveApi.signedIn()){JOptionPane.showMessageDialog(this,"Saved locally. Sign in on the Accounts page to upload it for sharing.");return;}
            runRequest("Uploading "+kind+"…",()->OverDriveApi.upload(kind,bytes),kind+" uploaded to your OverDrive account.");
        }catch(Exception ex){JOptionPane.showMessageDialog(this,ex.getMessage(),"Invalid "+kind,JOptionPane.WARNING_MESSAGE);}
    }
    private void remove(String kind){try{Files.deleteIfExists(FILES.resolve(kind+".png"));refresh();if(OverDriveApi.signedIn())runRequest("Removing "+kind+"…",()->OverDriveApi.remove(kind),kind+" removed from your OverDrive account.");}catch(IOException ex){JOptionPane.showMessageDialog(this,ex.getMessage(),"OverDrive",JOptionPane.ERROR_MESSAGE);}}
    private void runRequest(String message,IOAction action,String success){accountState.setText(message);new SwingWorker<Void,Void>(){String failure;protected Void doInBackground(){try{action.run();}catch(Exception ex){failure=ex.getMessage();}return null;}protected void done(){accountState.setText(failure==null?success:"Online request failed: "+failure);accountState.setForeground(failure==null?GREEN:new Color(235,120,110));}}.execute();}
    private void refresh(){accountState.setText(OverDriveApi.signedIn()?"Signed in as "+OverDriveApi.username():"Not signed in");accountState.setForeground(GREEN);load("skin",skinPreview,96,96);load("cape",capePreview,128,64);}
    private void load(String kind,JLabel label,int w,int h){Path file=FILES.resolve(kind+".png");try{if(Files.isRegularFile(file)){BufferedImage im=ImageIO.read(file.toFile());label.setIcon(new ImageIcon(im.getScaledInstance(w,h,Image.SCALE_REPLICATE)));label.setText("");}else{label.setIcon(null);label.setText("No "+kind+" uploaded");}}catch(IOException ex){label.setIcon(null);label.setText("Preview unavailable");}}
    private JLabel preview(){JLabel l=new JLabel();l.setPreferredSize(new Dimension(140,100));l.setHorizontalAlignment(SwingConstants.CENTER);l.setOpaque(true);l.setBackground(PANEL2);l.setForeground(MUTED);return l;}
    private JButton button(String text){JButton b=new JButton(text);b.setForeground(TEXT);b.setBackground(PANEL2);b.setBorder(new CompoundBorder(new LineBorder(BORDER),new EmptyBorder(7,10,7,10)));b.setFocusPainted(false);return b;}
    @FunctionalInterface private interface IOAction{void run()throws Exception;}
}
