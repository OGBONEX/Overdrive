package com.overdrive.launcher;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.util.prefs.Preferences;

final class AccountManagerPanel extends JPanel {
    private static final Preferences PREFS=Preferences.userRoot().node("com/overdrive/launcher");
    private static final Color PANEL=new Color(30,34,38), BORDER=new Color(54,61,65), TEXT=new Color(235,239,237), MUTED=new Color(151,162,157), GREEN=new Color(30,190,115);
    private final JLabel state=new JLabel();
    AccountManagerPanel(){super(new BorderLayout(0,14));setOpaque(false);
        JPanel card=new JPanel();card.setOpaque(true);card.setBackground(PANEL);card.setBorder(new CompoundBorder(LauncherUi.roundedBorder(BORDER,16),new EmptyBorder(20,20,20,20)));card.setLayout(new BoxLayout(card,BoxLayout.Y_AXIS));
        JLabel title=new JLabel("OverDrive account");title.setForeground(TEXT);title.setFont(new Font("Dialog",Font.BOLD,18));
        JLabel description=new JLabel("<html>Create an OverDrive identity to share your skins and capes with other OverDrive players. This is separate from your Minecraft account.</html>");
        description.setForeground(MUTED);description.setFont(new Font("Dialog",Font.PLAIN,12));
        state.setForeground(GREEN);state.setFont(new Font("Dialog",Font.BOLD,13));
        JButton create=button("Create OverDrive account"),signIn=button("Sign in"),signOut=button("Sign out");
        create.addActionListener(e->credentials(true));signIn.addActionListener(e->credentials(false));signOut.addActionListener(e->logout());
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.LEFT,8,0));actions.setOpaque(false);actions.add(create);actions.add(signIn);actions.add(signOut);
        card.add(title);card.add(Box.createVerticalStrut(10));card.add(description);card.add(Box.createVerticalStrut(18));card.add(state);card.add(Box.createVerticalStrut(12));card.add(actions);
        JPanel endpoint=new JPanel(new BorderLayout(8,8));endpoint.setBackground(PANEL);endpoint.setBorder(new CompoundBorder(LauncherUi.roundedBorder(BORDER,16),new EmptyBorder(16,18,16,18)));
        endpoint.add(new JLabel("Player service URL"),BorderLayout.NORTH);
        JTextField url=new JTextField(OverDriveApi.baseUrlValue());LauncherUi.styleField(url,new Color(37,42,46),TEXT,BORDER);JButton save=button("Save URL");
        save.addActionListener(e->{try{OverDriveApi.setBaseUrl(url.getText());JOptionPane.showMessageDialog(this,"Service URL saved. Sign in again if you changed services.");}catch(Exception ex){JOptionPane.showMessageDialog(this,ex.getMessage(),"Invalid URL",JOptionPane.WARNING_MESSAGE);}});
        JPanel row=new JPanel(new BorderLayout(8,0));row.setOpaque(false);row.add(url,BorderLayout.CENTER);row.add(save,BorderLayout.EAST);endpoint.add(row,BorderLayout.CENTER);
        JLabel warning=new JLabel("<html>Online features require a deployed HTTPS OverDrive service. The default address is for local development only.</html>");warning.setForeground(MUTED);endpoint.add(warning,BorderLayout.SOUTH);
        add(card,BorderLayout.NORTH);add(endpoint,BorderLayout.CENTER);refresh();
    }
    private void credentials(boolean create){
        JTextField user=new JTextField(18);JPasswordField pass=new JPasswordField(18);
        JPanel form=new JPanel(new GridLayout(0,1,6,6));form.add(new JLabel("OverDrive username"));form.add(user);form.add(new JLabel("Password (at least 12 characters for new accounts)"));form.add(pass);
        if(JOptionPane.showConfirmDialog(this,form,create?"Create OverDrive account":"Sign in to OverDrive",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
        String name=user.getText().trim();char[] chars=pass.getPassword();String password=new String(chars);java.util.Arrays.fill(chars,'\0');
        if(name.isBlank()||password.isBlank())return;
        state.setText(create?"Creating account…":"Signing in…");
        new SwingWorker<Void,Void>(){String failure;
            protected Void doInBackground(){try{if(create)OverDriveApi.register(name,password);else OverDriveApi.login(name,password);}catch(Exception ex){failure=ex.getMessage();}return null;}
            protected void done(){state.setText(failure==null?"Signed in as "+OverDriveApi.username():"Sign-in failed: "+failure);state.setForeground(failure==null?GREEN:new Color(235,120,110));}
        }.execute();
    }
    private void logout(){new SwingWorker<Void,Void>(){String failure;protected Void doInBackground(){try{OverDriveApi.logout();}catch(Exception ex){failure=ex.getMessage();}return null;}protected void done(){state.setText(failure==null?"Signed out":"Sign-out failed: "+failure);refresh();}}.execute();}
    private void refresh(){state.setText(OverDriveApi.signedIn()?"Signed in as "+OverDriveApi.username():"Not signed in to an OverDrive account");}
    private JButton button(String text){return LauncherUi.button(text,GREEN,new Color(12,28,20));}
}
