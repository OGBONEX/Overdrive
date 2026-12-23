package com.overdrive.launcher;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.Desktop;
import java.net.URI;
import java.util.Arrays;
import java.util.prefs.Preferences;

final class AccountManagerPanel extends JPanel {
    private static final Preferences PREFS=Preferences.userRoot().node("com/overdrive/launcher");
    private static final Color PANEL=new Color(24, 24, 28), BORDER=new Color(49, 45, 48), TEXT=new Color(245, 242, 243), MUTED=new Color(166, 158, 163), GREEN=new Color(134, 24, 237);
    private final JLabel overdriveState=new JLabel();
    private final JLabel minecraftState=new JLabel();
    private final JTextField microsoftClientId=new JTextField(36);
    private final JProgressBar signInProgress=new JProgressBar();
    private boolean signingIn;

    AccountManagerPanel(){
        super(new BorderLayout(0,14));setOpaque(false);
        JPanel stack=new JPanel();stack.setOpaque(false);stack.setLayout(new BoxLayout(stack,BoxLayout.Y_AXIS));

        JPanel minecraft=card();
        JLabel minecraftTitle=heading("Minecraft account");
        JLabel minecraftDescription=muted("<html>Sign in with your Microsoft account using Microsoft's official device-code page. AstraX never asks for your Microsoft password.</html>");
        minecraftState.setForeground(GREEN);minecraftState.setFont(new Font("Dialog",Font.BOLD,13));
        microsoftClientId.setText(PREFS.get("microsoftClientId",System.getenv().getOrDefault("OVERDRIVE_MICROSOFT_CLIENT_ID","")));
        LauncherUi.styleField(microsoftClientId,new Color(35, 32, 35),TEXT,BORDER);
        microsoftClientId.setMaximumSize(new Dimension(560,34));
        JButton saveClient=button("Save client ID");
        saveClient.addActionListener(e->{String id=microsoftClientId.getText().trim();if(id.isBlank()){JOptionPane.showMessageDialog(this,"Enter the Microsoft application client ID.","Missing client ID",JOptionPane.WARNING_MESSAGE);return;}PREFS.put("microsoftClientId",id);minecraftState.setText("Client ID saved. Ready to sign in.");});
        JButton signInMinecraft=button("Sign in with Microsoft");
        signInMinecraft.addActionListener(e->signInMinecraft());
        JButton signOutMinecraft=button("Sign out");
        signOutMinecraft.addActionListener(e->{MicrosoftAuth.signOut();minecraftState.setText("Signed out of Minecraft");});
        minecraft.add(minecraftTitle);minecraft.add(Box.createVerticalStrut(8));minecraft.add(minecraftDescription);
        minecraft.add(Box.createVerticalStrut(12));minecraft.add(muted("Microsoft application client ID (configure once for this launcher)"));
        minecraft.add(microsoftClientId);minecraft.add(Box.createVerticalStrut(6));minecraft.add(muted("<html>Use a Microsoft Entra app registration with personal Microsoft accounts enabled and public client flows allowed. No client secret is needed. See docs/MICROSOFT_AUTH_SETUP.md.</html>"));minecraft.add(Box.createVerticalStrut(8));
        JPanel microsoftActions=new JPanel(new FlowLayout(FlowLayout.LEFT,8,0));microsoftActions.setOpaque(false);microsoftActions.add(saveClient);microsoftActions.add(signInMinecraft);microsoftActions.add(signOutMinecraft);
        minecraft.add(microsoftActions);minecraft.add(Box.createVerticalStrut(10));minecraft.add(minecraftState);
        signInProgress.setIndeterminate(true);signInProgress.setForeground(GREEN);signInProgress.setBackground(BORDER);signInProgress.setVisible(false);minecraft.add(signInProgress);

        JPanel overdrive=card();
        JLabel title=heading("AstraX account");
        JLabel description=muted("<html>Create an AstraX identity to share your skins and capes with other AstraX players. This is separate from your Minecraft account.</html>");
        overdriveState.setForeground(GREEN);overdriveState.setFont(new Font("Dialog",Font.BOLD,13));
        JButton create=button("Create AstraX account"),signIn=button("Sign in"),signOut=button("Sign out");
        create.addActionListener(e->credentials(true));signIn.addActionListener(e->credentials(false));signOut.addActionListener(e->logout());
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.LEFT,8,0));actions.setOpaque(false);actions.add(create);actions.add(signIn);actions.add(signOut);
        overdrive.add(title);overdrive.add(Box.createVerticalStrut(8));overdrive.add(description);overdrive.add(Box.createVerticalStrut(14));overdrive.add(overdriveState);overdrive.add(Box.createVerticalStrut(10));overdrive.add(actions);

        JPanel endpoint=card();
        endpoint.add(heading("AstraX player service"));
        JTextField url=new JTextField(OverDriveApi.baseUrlValue());LauncherUi.styleField(url,new Color(35, 32, 35),TEXT,BORDER);
        JButton saveUrl=button("Save URL");
        saveUrl.addActionListener(e->{try{OverDriveApi.setBaseUrl(url.getText());JOptionPane.showMessageDialog(this,"Service URL saved. Sign in again if you changed services.");}catch(Exception ex){JOptionPane.showMessageDialog(this,ex.getMessage(),"Invalid URL",JOptionPane.WARNING_MESSAGE);}});
        JPanel urlRow=new JPanel(new BorderLayout(8,0));urlRow.setOpaque(false);urlRow.add(url,BorderLayout.CENTER);urlRow.add(saveUrl,BorderLayout.EAST);
        endpoint.add(urlRow);endpoint.add(muted("<html>Online skins and capes require a deployed HTTPS AstraX service. This account is not a replacement for Minecraft ownership.</html>"));

        stack.add(minecraft);stack.add(Box.createVerticalStrut(10));stack.add(overdrive);stack.add(Box.createVerticalStrut(10));stack.add(endpoint);
        add(stack,BorderLayout.NORTH);
        refreshOverdrive();
        refreshMinecraft();
    }

    private JPanel card(){
        JPanel p=new JPanel();p.setOpaque(true);p.setBackground(PANEL);p.setBorder(new CompoundBorder(LauncherUi.roundedBorder(BORDER,16),new EmptyBorder(16,18,16,18)));p.setLayout(new BoxLayout(p,BoxLayout.Y_AXIS));p.setAlignmentX(Component.LEFT_ALIGNMENT);p.setMaximumSize(new Dimension(Integer.MAX_VALUE,300));return p;
    }
    private JLabel heading(String text){JLabel l=new JLabel(text);l.setForeground(TEXT);l.setFont(new Font("Dialog",Font.BOLD,17));return l;}
    private JLabel muted(String text){JLabel l=new JLabel(text);l.setForeground(MUTED);l.setFont(new Font("Dialog",Font.PLAIN,12));return l;}

    private void signInMinecraft(){
        String clientId=microsoftClientId.getText().trim();
        if(clientId.isBlank()){JOptionPane.showMessageDialog(this,"Add the Microsoft application client ID first. It is configured by the AstraX app owner.","Microsoft sign-in setup",JOptionPane.INFORMATION_MESSAGE);return;}
        PREFS.put("microsoftClientId",clientId);
        if(signingIn)return;
        signingIn=true;signInProgress.setVisible(true);minecraftState.setText("Waiting for Microsoft sign-in…");
        new SwingWorker<MicrosoftAuth.MinecraftAccount,String>(){
            String failure;
            protected MicrosoftAuth.MinecraftAccount doInBackground()throws Exception{
                return MicrosoftAuth.signIn(clientId,code->{
                    try{
                        SwingUtilities.invokeAndWait(()->{
                            String text="Open "+code.verificationUri()+" and enter this code:\n\n"+code.userCode()+"\n\nApprove the sign-in in your browser. Do not share this code.";
                            JOptionPane.showMessageDialog(AccountManagerPanel.this,text,"Microsoft device sign-in",JOptionPane.INFORMATION_MESSAGE);
                            try{if(Desktop.isDesktopSupported())Desktop.getDesktop().browse(URI.create(code.verificationUri()));}catch(Exception ignored){}
                        });
                    }catch(Exception ex){throw new IllegalStateException("Could not display Microsoft sign-in instructions.",ex);}
                }, this::publish);
            }
            protected void process(java.util.List<String> stages){if(!stages.isEmpty())minecraftState.setText(stages.get(stages.size()-1)+"…");}
            protected void done(){
                signingIn=false;signInProgress.setVisible(false);
                try{MicrosoftAuth.MinecraftAccount account=get();minecraftState.setText("Signed in as "+account.username()+" ("+account.uuid()+")");}
                catch(Exception ex){Throwable cause=ex.getCause();minecraftState.setText("Sign-in failed: "+(cause==null?ex.getMessage():cause.getMessage()));}
            }
        }.execute();
    }

    private void refreshMinecraft(){MicrosoftAuth.MinecraftAccount account=MicrosoftAuth.currentAccount();minecraftState.setText(account!=null?"Signed in as "+account.username():"Not signed in to Minecraft");}

    private void credentials(boolean create){
        JTextField user=new JTextField(18);JPasswordField pass=new JPasswordField(18);
        JPanel form=new JPanel(new GridLayout(0,1,6,6));form.add(new JLabel("AstraX username"));form.add(user);form.add(new JLabel("Password (at least 12 characters for new accounts)"));form.add(pass);
        if(JOptionPane.showConfirmDialog(this,form,create?"Create AstraX account":"Sign in to AstraX",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
        String name = user.getText().trim();
        char[] chars = pass.getPassword();
        String password = new String(chars);
        Arrays.fill(chars, '\0');
        if(name.isBlank()||password.isBlank())return;
        overdriveState.setText(create?"Creating account…":"Signing in…");
        new SwingWorker<Void,Void>(){String failure;
            protected Void doInBackground(){try{if(create)OverDriveApi.register(name,password);else OverDriveApi.login(name,password);}catch(Exception ex){failure=ex.getMessage();}return null;}
            protected void done(){overdriveState.setText(failure==null?"Signed in as "+OverDriveApi.username():"Sign-in failed: "+failure);overdriveState.setForeground(failure==null?GREEN:new Color(235,120,110));}
        }.execute();
    }
    private void logout(){new SwingWorker<Void,Void>(){String failure;protected Void doInBackground(){try{OverDriveApi.logout();}catch(Exception ex){failure=ex.getMessage();}return null;}protected void done(){overdriveState.setText(failure==null?"Signed out":"Sign-out failed: "+failure);refreshOverdrive();}}.execute();}
    private void refreshOverdrive(){overdriveState.setText(OverDriveApi.signedIn()?"Signed in as "+OverDriveApi.username():"Not signed in to an AstraX account");}
    private JButton button(String text){return LauncherUi.button(text,GREEN,new Color(12,28,20));}
}
