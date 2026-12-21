package com.overdrive.launcher;

import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.net.URI;
import java.nio.file.*;
import java.awt.image.BufferedImage;

/** Read-only launcher view. Player customization belongs on the website. */
final class PlayerPanel extends JPanel {
    private static final Path FILES=Path.of(System.getProperty("user.home"),".overdrive","skins-and-capes");
    private static final Color PANEL=new Color(24,24,28), PANEL2=new Color(35,32,35),
            BORDER=new Color(49,45,48), TEXT=new Color(245,242,243), MUTED=new Color(166,158,163), ACCENT=new Color(222,42,55);
    private final JLabel skin=preview(), cape=preview(), identity=new JLabel();
    private static final String MANAGE_URL="https://overdriveclient.pages.dev/account?settings=1";

    PlayerPanel(){
        super(new BorderLayout(14,14));setOpaque(false);
        JPanel card=new JPanel();card.setLayout(new BoxLayout(card,BoxLayout.Y_AXIS));card.setBackground(PANEL);
        card.setBorder(new CompoundBorder(LauncherUi.roundedBorder(BORDER,16),new EmptyBorder(18,18,18,18)));
        JLabel title=new JLabel("Your player");title.setForeground(TEXT);title.setFont(new Font("Dialog",Font.BOLD,18));
        identity.setForeground(ACCENT);
        JLabel description=new JLabel("<html>View your skin and cape here. Upload, replace or remove them on the OverDrive website.</html>");
        description.setForeground(MUTED);
        JButton manage=LauncherUi.button("Manage Player",ACCENT,TEXT);
        manage.addActionListener(e->openWebsite());
        JButton refresh=LauncherUi.button("Refresh preview",PANEL2,TEXT);
        refresh.addActionListener(e->refresh());
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.LEFT));actions.setOpaque(false);actions.add(manage);actions.add(refresh);
        card.add(title);card.add(Box.createVerticalStrut(8));card.add(identity);card.add(Box.createVerticalStrut(8));card.add(description);card.add(actions);
        JPanel previews=new JPanel();previews.setLayout(new BoxLayout(previews,BoxLayout.Y_AXIS));previews.setBackground(PANEL);
        previews.setBorder(new CompoundBorder(LauncherUi.roundedBorder(BORDER,16),new EmptyBorder(14,14,14,14)));
        JLabel heading=new JLabel("Skin & cape preview");heading.setForeground(TEXT);heading.setFont(new Font("Dialog",Font.BOLD,14));
        previews.add(heading);previews.add(Box.createVerticalStrut(10));previews.add(skin);previews.add(Box.createVerticalStrut(8));previews.add(cape);
        JPanel top=new JPanel(new BorderLayout(14,0));top.setOpaque(false);top.add(card,BorderLayout.CENTER);top.add(previews,BorderLayout.EAST);add(top,BorderLayout.NORTH);
        JPanel info=new JPanel(new BorderLayout());info.setBackground(PANEL);
        info.setBorder(new CompoundBorder(LauncherUi.roundedBorder(BORDER,16),new EmptyBorder(18,18,18,18)));
        JLabel note=new JLabel("<html>Player cosmetics are managed on the website. In-game visibility requires compatible OverDrive client integration; other clients do not automatically display custom cosmetics.</html>");
        note.setForeground(MUTED);info.add(note,BorderLayout.NORTH);add(info,BorderLayout.CENTER);refresh();
    }
    private void openWebsite(){
        try{
            if(!Desktop.isDesktopSupported()||!Desktop.getDesktop().isSupported(Desktop.Action.BROWSE))throw new UnsupportedOperationException();
            Desktop.getDesktop().browse(URI.create(MANAGE_URL));
        }catch(Exception ex){JOptionPane.showMessageDialog(this,"Open this page in your browser:\n"+MANAGE_URL,"Manage Player",JOptionPane.INFORMATION_MESSAGE);}
    }
    private void refresh(){
        identity.setText(OverDriveApi.signedIn()?"OverDrive: "+OverDriveApi.username():"Local preview");
        load("skin",skin,96,96);load("cape",cape,128,64);
    }
    private void load(String kind,JLabel label,int w,int h){
        Path file=FILES.resolve(kind+".png");
        try{
            if(!Files.isRegularFile(file)){label.setIcon(null);label.setText("No "+kind+" cached");return;}
            BufferedImage im=ImageIO.read(file.toFile());
            if(im==null)throw new java.io.IOException("Invalid image");
            label.setIcon(new ImageIcon(im.getScaledInstance(w,h,Image.SCALE_REPLICATE)));label.setText("");
        }catch(Exception ex){label.setIcon(null);label.setText("Preview unavailable");}
    }
    private JLabel preview(){JLabel l=new JLabel();l.setPreferredSize(new Dimension(140,100));l.setHorizontalAlignment(SwingConstants.CENTER);l.setOpaque(true);l.setBackground(PANEL2);l.setForeground(MUTED);return l;}
}
