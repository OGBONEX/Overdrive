package com.overdrive.launcher;

import com.google.gson.JsonObject;
import com.google.gson.JsonArray;
import com.google.gson.JsonParser;

import javax.swing.*;
import javax.swing.border.*;
import java.awt.*;
import java.awt.event.*;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import java.time.Duration;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicLong;
import java.util.regex.Pattern;

public final class OverdriveLauncher {
    private static final Color BG = new Color(19, 21, 24);
    private static final Color SIDEBAR = new Color(24, 27, 30);
    private static final Color PANEL = new Color(30, 34, 38);
    private static final Color PANEL2 = new Color(37, 42, 46);
    private static final Color BORDER = new Color(54, 61, 65);
    private static final Color TEXT = new Color(235, 239, 237);
    private static final Color MUTED = new Color(151, 162, 157);
    private static final Color GREEN = new Color(30, 190, 115);
    private static final Path ROOT = Path.of(System.getProperty("user.home"), ".overdrive");
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    private final JFrame frame = new JFrame("OverDrive");
    private final JPanel content = new JPanel(new BorderLayout(0, 18));
    private JPanel sidebarPanel;
    private JComboBox<String> gameVersionFilter, loaderFilter, sortFilter;
    private int searchOffset = 0;
    private final AtomicLong searchRequestCounter = new AtomicLong();
    private String currentSection = "Discover";
    private static final java.util.prefs.Preferences PREFS = java.util.prefs.Preferences.userRoot().node("com/overdrive/launcher");
    private final JLabel status = new JLabel("  Ready");
    private String page = "Discover";
    private String projectType = "mod";
    private String selectedInstance = "Default";
    private JTextField search;
    private JPanel results;

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new OverdriveLauncher().show());
    }

    private void show() {
        frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        frame.setMinimumSize(new Dimension(1050, 680));
        frame.setSize(1240, 800);
        frame.setLocationRelativeTo(null);
        frame.getContentPane().setBackground(BG);
        frame.setLayout(new BorderLayout());
        sidebarPanel = sidebar();
        frame.add(sidebarPanel, BorderLayout.WEST);
        frame.add(content, BorderLayout.CENTER);
        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(SIDEBAR);
        footer.setBorder(new EmptyBorder(9, 18, 9, 18));
        status.setForeground(MUTED);
        footer.add(status, BorderLayout.WEST);
        JLabel footerRight = label("OverDrive  •  MODRINTH-INSPIRED", 11, MUTED);
        footer.add(footerRight, BorderLayout.EAST);
        frame.add(footer, BorderLayout.SOUTH);
        openPage("Discover");
        frame.setVisible(true);
        if (PREFS.getBoolean("checkUpdates", true)) SwingUtilities.invokeLater(() -> LauncherUpdater.check(frame, true));
        if (!PREFS.getBoolean("onboardingComplete", false)) FirstRunWizard.show(frame, () -> { PREFS.putBoolean("onboardingComplete", true); });
    }

    private JPanel sidebar() {
        JPanel side = new JPanel();
        side.setBackground(SIDEBAR);
        side.setPreferredSize(new Dimension(220, 0));
        side.setBorder(new MatteBorder(0, 0, 0, 1, BORDER));
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));
        JLabel brand = label("  ◈  OverDrive", 21, TEXT);
        brand.setBorder(new EmptyBorder(24, 10, 5, 8));
        side.add(brand);
        JLabel sub = label("      MODDED MINECRAFT", 10, MUTED);
        sub.setBorder(new EmptyBorder(0, 10, 26, 8));
        side.add(sub);
        addNavGroup(side, "BROWSE", List.of("Discover", "Modpacks", "Mods", "Resource Packs", "Shaders"));
        addNavGroup(side, "LIBRARY", List.of("My Library", "Instances"));
        addNavGroup(side, "ACCOUNT", List.of("Accounts", "Player"));
        addNavGroup(side, "PREFERENCES", List.of("Settings"));
        side.add(Box.createVerticalGlue());
        JLabel account = label("  Local profile  •  Not signed in", 11, MUTED);
        account.setBorder(new EmptyBorder(14, 8, 20, 8));
        side.add(account);
        return side;
    }

    private void addNavGroup(JPanel side, String title, List<String> items) {
        JLabel heading = label("  " + title, 10, MUTED);
        heading.setBorder(new EmptyBorder(7, 12, 7, 8));
        side.add(heading);
        for (String item : items) {
            JButton button = new JButton(item);
            button.setHorizontalAlignment(SwingConstants.LEFT);
            button.setFont(new Font("Dialog", Font.PLAIN, 13));
            button.setForeground(item.equals(page) ? TEXT : MUTED);
            button.setBackground(item.equals(page) ? PANEL2 : SIDEBAR);
            button.setBorder(new EmptyBorder(10, 20, 10, 8));
            button.setFocusPainted(false);
            button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
            button.addActionListener(e -> openPage(item));
            side.add(button);
        }
        side.add(Box.createVerticalStrut(14));
    }

    private void openPage(String name) {
        searchRequestCounter.incrementAndGet();
        page = name;
        if (sidebarPanel != null) { frame.remove(sidebarPanel); sidebarPanel = sidebar(); frame.add(sidebarPanel, BorderLayout.WEST); }
        content.removeAll();
        JPanel top = new JPanel(new BorderLayout(12, 10));
        top.setOpaque(false);
        top.setBorder(new EmptyBorder(26, 30, 0, 30));
        JPanel titleBlock = new JPanel();
        titleBlock.setOpaque(false);
        titleBlock.setLayout(new BoxLayout(titleBlock, BoxLayout.Y_AXIS));
        titleBlock.add(label(name, 25, TEXT));
        titleBlock.add(Box.createVerticalStrut(6));
        titleBlock.add(label(pageDescription(name), 12, MUTED));
        top.add(titleBlock, BorderLayout.WEST);
        content.add(top, BorderLayout.NORTH);

        JPanel body = new JPanel(new BorderLayout(0, 16));
        body.setOpaque(false);
        body.setBorder(new EmptyBorder(0, 30, 24, 30));
        switch (name) {
            case "Discover", "Mods", "Modpacks", "Resource Packs", "Shaders" -> buildDiscover(body, name);
            case "Instances" -> buildInstances(body);
            case "My Library" -> buildLibrary(body);
            case "Settings" -> buildSettings(body);
            case "Accounts" -> body.add(new AccountManagerPanel(), BorderLayout.CENTER);
            case "Player" -> body.add(new PlayerPanel(), BorderLayout.CENTER);
            default -> buildDiscover(body, "Discover");
        }
        content.add(body, BorderLayout.CENTER);
        content.revalidate();
        content.repaint();
        frame.revalidate();
    }

    private String pageDescription(String name) {
        return switch (name) {
            case "Discover" -> "Explore community-made content for Minecraft.";
            case "Instances" -> "Separate game installations, versions, and mod collections.";
            case "My Library" -> "Your saved projects and recently viewed content.";
            case "Settings" -> "Configure game paths, memory, and launcher preferences.";
            case "Player" -> "Manage your player profile and local skin and cape files.";
            default -> "Find, organise, and manage " + name.toLowerCase(Locale.ROOT) + " for your game.";
        };
    }

    private void buildDiscover(JPanel body, String section) {
        JPanel searchBar = new JPanel(new BorderLayout(8, 0));
        searchBar.setOpaque(false);
        search = new JTextField();
        search.setFont(new Font("Dialog", Font.PLAIN, 14));
        search.setBackground(PANEL);
        search.setForeground(TEXT);
        search.setCaretColor(TEXT);
        LauncherUi.styleField(search, PANEL, TEXT, BORDER);
        search.setToolTipText("Search Modrinth projects");
        JButton go = actionButton("Search");
        go.addActionListener(e -> runSearch(section));
        searchBar.add(search, BorderLayout.CENTER);
        searchBar.add(go, BorderLayout.EAST);
        search.addActionListener(e -> runSearch(section));
        body.add(searchBar, BorderLayout.NORTH);

        JPanel tools = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        tools.setOpaque(false);
        gameVersionFilter = new JComboBox<>(new String[]{"All versions"});
        loaderFilter = new JComboBox<>(new String[]{"Any loader","Fabric","Forge","NeoForge","Quilt"});
        sortFilter = new JComboBox<>(new String[]{"Relevance","Downloads","Recently updated","Newest"});
        styleCombo(gameVersionFilter); styleCombo(loaderFilter); styleCombo(sortFilter);
        tools.add(label("Minecraft",12,MUTED)); tools.add(gameVersionFilter);
        tools.add(label("Loader",12,MUTED)); tools.add(loaderFilter);
        tools.add(label("Sort",12,MUTED)); tools.add(sortFilter);
        gameVersionFilter.addActionListener(e->{searchOffset=0;runSearch(currentSection);});
        loaderFilter.addActionListener(e->{searchOffset=0;runSearch(currentSection);});
        sortFilter.addActionListener(e->{searchOffset=0;runSearch(currentSection);});
        JButton featured = actionButton("Featured projects");
        featured.addActionListener(e -> { search.setText(""); runSearch(section); });
        tools.add(featured);

        results = new JPanel(new GridLayout(0, 2, 12, 12));
        results.setOpaque(false);
        JScrollPane scroll = new JScrollPane(results);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(BG);
        JPanel center = new JPanel(new BorderLayout(0, 14));
        center.setOpaque(false);
        center.add(tools, BorderLayout.NORTH);
        center.add(scroll, BorderLayout.CENTER);
        body.add(center, BorderLayout.CENTER);
        runSearch(section);
        loadMinecraftVersionsForFilter();
    }

    private void loadMinecraftVersionsForFilter() {
        JComboBox<String> targetFilter = gameVersionFilter;
        if (targetFilter == null) return;
        CompletableFuture.runAsync(() -> {
            try {
                HttpRequest request = HttpRequest.newBuilder(URI.create("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"))
                        .timeout(Duration.ofSeconds(20)).GET().build();
                HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() != 200) throw new IOException("Minecraft version manifest returned HTTP " + response.statusCode());
                JsonArray entries = JsonParser.parseString(response.body()).getAsJsonObject().getAsJsonArray("versions");
                List<String> versions = new ArrayList<>();
                for (var entry : entries) {
                    JsonObject version = entry.getAsJsonObject();
                    String id = value(version, "id", "");
                    if ("release".equals(value(version, "type", "")) && isMinecraft120OrNewer(id)) versions.add(id);
                }
                SwingUtilities.invokeLater(() -> {
                    if (gameVersionFilter != targetFilter) return;
                    Object selected = targetFilter.getSelectedItem();
                    targetFilter.removeAllItems();
                    targetFilter.addItem("All versions");
                    for (String version : versions) targetFilter.addItem(version);
                    if (selected != null) targetFilter.setSelectedItem(selected);
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    if (gameVersionFilter == targetFilter) status.setText("  Could not refresh Minecraft version filters: " + ex.getMessage());
                });
            }
        });
    }

    private static boolean isMinecraft120OrNewer(String version) {
        java.util.regex.Matcher matcher = Pattern.compile("^(\\d+)\\.(\\d+)").matcher(version);
        if (!matcher.find()) return false;
        try {
            int major = Integer.parseInt(matcher.group(1));
            int minor = Integer.parseInt(matcher.group(2));
            return major > 1 || (major == 1 && minor >= 20);
        } catch (NumberFormatException ex) {
            return false;
        }
    }

    private void runSearch(String section) {
        if (results == null || gameVersionFilter == null || loaderFilter == null || sortFilter == null) return;

        final JPanel targetResults = results;
        final long requestId = searchRequestCounter.incrementAndGet();
        final String query = search == null ? "" : search.getText().trim();
        final String type = switch (section) {
            case "Mods" -> "mod";
            case "Modpacks" -> "modpack";
            case "Resource Packs" -> "resourcepack";
            case "Shaders" -> "shader";
            default -> "mod";
        };
        final String version = String.valueOf(gameVersionFilter.getSelectedItem());
        final String loader = String.valueOf(loaderFilter.getSelectedItem());
        final String sortChoice = String.valueOf(sortFilter.getSelectedItem());
        final int offset = searchOffset;
        currentSection = section;

        targetResults.removeAll();
        targetResults.setLayout(new BorderLayout());
        targetResults.add(label("  Searching Modrinth…", 13, MUTED), BorderLayout.NORTH);
        targetResults.revalidate();
        targetResults.repaint();

        CompletableFuture.runAsync(() -> {
            try {
                String encoded = java.net.URLEncoder.encode(query, java.nio.charset.StandardCharsets.UTF_8);
                List<String> facets = new ArrayList<>();
                facets.add("project_type:" + type);
                if (!version.equals("All versions")) facets.add("versions:" + version);
                if (!loader.equals("Any loader") && type.equals("mod")) {
                    facets.add("categories:" + loader.toLowerCase(Locale.ROOT));
                }
                JsonArray facetGroups = new JsonArray();
                JsonArray facetGroup = new JsonArray();
                facets.forEach(facetGroup::add);
                facetGroups.add(facetGroup);
                String facetJson = facetGroups.toString();
                String sort = switch (sortChoice) {
                    case "Downloads" -> "downloads";
                    case "Recently updated" -> "updated";
                    case "Newest" -> "newest";
                    default -> "relevance";
                };
                String url = "https://api.modrinth.com/v2/search?query=" + encoded
                        + "&facets=" + java.net.URLEncoder.encode(facetJson, java.nio.charset.StandardCharsets.UTF_8)
                        + "&index=" + sort + "&offset=" + offset + "&limit=20";
                HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                        .timeout(Duration.ofSeconds(15))
                        .header("User-Agent", "OGBONEX/Overdrive/0.1.0 (launcher)")
                        .GET().build();
                HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() != 200) throw new IOException("Modrinth returned HTTP " + response.statusCode());
                JsonArray hits = JsonParser.parseString(response.body()).getAsJsonObject().getAsJsonArray("hits");
                SwingUtilities.invokeLater(() -> {
                    if (requestId != searchRequestCounter.get() || results != targetResults) return;
                    targetResults.removeAll();
                    targetResults.setLayout(new GridLayout(0, 2, 12, 12));
                    for (var hit : hits) {
                        JsonObject project = hit.getAsJsonObject();
                        String title = value(project, "title", "Untitled project");
                        String description = value(project, "description", "No description provided.");
                        String slug = value(project, "slug", "");
                        String author = value(project, "author", "Community");
                        String downloads = value(project, "downloads", "0");
                        targetResults.add(projectCard(title, description, author, downloads, slug, type,
                                value(project, "project_id", "")));
                    }
                    if (hits.isEmpty()) targetResults.add(label("No projects found. Try another search.", 13, MUTED));
                    JPanel paging = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 4));
                    paging.setOpaque(false);
                    JButton previous = actionButton("Previous");
                    previous.setEnabled(offset > 0);
                    previous.addActionListener(e -> {
                        searchOffset = Math.max(0, offset - 20);
                        runSearch(section);
                    });
                    JButton next = actionButton("Next");
                    next.setEnabled(hits.size() == 20);
                    next.addActionListener(e -> {
                        searchOffset = offset + 20;
                        runSearch(section);
                    });
                    paging.add(previous);
                    paging.add(label("Page " + (offset / 20 + 1), 11, MUTED));
                    paging.add(next);
                    targetResults.add(paging);
                    targetResults.revalidate();
                    targetResults.repaint();
                    status.setText("  Loaded " + hits.size() + " projects from Modrinth");
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    if (requestId != searchRequestCounter.get() || results != targetResults) return;
                    targetResults.removeAll();
                    targetResults.setLayout(new BorderLayout());
                    targetResults.add(label("  Could not load projects: " + ex.getMessage(), 12, MUTED), BorderLayout.NORTH);
                    targetResults.revalidate();
                    targetResults.repaint();
                    status.setText("  Modrinth search unavailable");
                });
            }
        });
    }

    private JPanel projectCard(String title, String description, String author, String downloads, String slug, String type, String projectId) {
        JPanel card = new JPanel(new BorderLayout(8, 10));
        card.setBackground(PANEL);
        card.setBorder(new CompoundBorder(LauncherUi.roundedBorder(BORDER, 14), new EmptyBorder(14, 14, 14, 14)));
        JLabel name = label(title, 15, TEXT);
        JLabel meta = label(author + "   •   " + downloads + " downloads", 10, MUTED);
        JTextArea desc = new JTextArea(description);
        desc.setWrapStyleWord(true); desc.setLineWrap(true); desc.setEditable(false);
        desc.setOpaque(false); desc.setForeground(MUTED); desc.setFont(new Font("Dialog", Font.PLAIN, 11));
        JPanel heading = new JPanel(new BorderLayout()); heading.setOpaque(false);
        heading.add(name, BorderLayout.NORTH); heading.add(meta, BorderLayout.SOUTH);
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0)); actions.setOpaque(false);
        JButton save=actionButton(isSaved(projectId)?"★ Saved":"☆ Save");
        save.addActionListener(e->{toggleSaved(projectId,title,slug,type);save.setText(isSaved(projectId)?"★ Saved":"☆ Save");});
        JButton open=actionButton("Details"); open.addActionListener(e->showProjectDetails(title,description,author,downloads,slug,type,projectId));
        actions.add(save); actions.add(open);
        card.add(heading,BorderLayout.NORTH); card.add(desc,BorderLayout.CENTER); card.add(actions,BorderLayout.SOUTH);
        return card;
    }


    private void showProjectDetails(String title,String description,String author,String downloads,String slug,String type,String projectId) {
        JTextArea info=new JTextArea(title+"\\nBy "+author+"  •  "+downloads+" downloads\\n\\n"+description);
        info.setWrapStyleWord(true);info.setLineWrap(true);info.setEditable(false);info.setBackground(PANEL);info.setForeground(TEXT);
        DefaultListModel<String> model=new DefaultListModel<>();
        JList<String> versions=new JList<>(model);versions.setBackground(PANEL2);versions.setForeground(TEXT);
        JButton load=actionButton("Load versions");
        JButton install=actionButton("Install selected version");
        JPanel panel=new JPanel(new BorderLayout(8,8));panel.setBackground(BG);
        panel.add(new JScrollPane(info),BorderLayout.NORTH);panel.add(new JScrollPane(versions),BorderLayout.CENTER);
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT));actions.setOpaque(false);actions.add(load);actions.add(install);panel.add(actions,BorderLayout.SOUTH);
        panel.setPreferredSize(new Dimension(540,390));
        final java.util.List<JsonObject> versionData=new java.util.ArrayList<>();
        load.addActionListener(e->{
            load.setEnabled(false);load.setText("Loading…");
            CompletableFuture.runAsync(()->{
                try {
                    String api="https://api.modrinth.com/v2/project/"+projectId+"/version";
                    HttpRequest req=HttpRequest.newBuilder(URI.create(api)).timeout(Duration.ofSeconds(20)).header("User-Agent","OGBONEX/Overdrive/0.1.0").GET().build();
                    HttpResponse<String> res=HTTP.send(req,HttpResponse.BodyHandlers.ofString());
                    if(res.statusCode()!=200)throw new IOException("Modrinth HTTP "+res.statusCode());
                    var arr=JsonParser.parseString(res.body()).getAsJsonArray();
                    SwingUtilities.invokeLater(()->{
                        model.clear();versionData.clear();
                        for(var item:arr){JsonObject v=item.getAsJsonObject();String ver=value(v,"version_number","unknown");
                            String mc=v.has("game_versions")?v.get("game_versions").toString():"";
                            String loaders=v.has("loaders")?v.get("loaders").toString():"";
                            versionData.add(v);model.addElement(ver+"   •   "+mc+"   •   "+loaders);}
                        load.setText("Reload versions");load.setEnabled(true);
                        if(arr.isEmpty())model.addElement("No published versions found.");
                    });
                }catch(Exception ex){SwingUtilities.invokeLater(()->{load.setText("Retry versions");load.setEnabled(true);error("Could not load versions: "+ex.getMessage());});}
            });
        });
        install.addActionListener(e->{
            int idx=versions.getSelectedIndex();if(idx<0||idx>=versionData.size()){error("Select a version first.");return;}
            JsonObject v=versionData.get(idx);JsonArray files=v.getAsJsonArray("files");
            if(files==null||files.isEmpty()){error("This version has no downloadable file.");return;}
            JsonObject chosen=null;for(var item:files){JsonObject file=item.getAsJsonObject();if(file.has("primary")&&file.get("primary").getAsBoolean()){chosen=file;break;}}
            if(chosen==null)chosen=files.get(0).getAsJsonObject();
            String download=value(chosen,"url",""),filename=value(chosen,"filename","content.jar");
            if(download.isBlank()){error("Modrinth did not provide a download URL.");return;}
            install.setEnabled(false);install.setText("Installing…");
            String targetInstance = selectedInstance;
            CompletableFuture.runAsync(()->{
                try{
                    URI downloadUri = URI.create(download);
                    if (!"https".equalsIgnoreCase(downloadUri.getScheme()) || downloadUri.getHost() == null)
                        throw new IOException("Mod downloads must use a valid HTTPS URL.");
                    if (!Path.of(filename).getFileName().toString().equals(filename)
                            || filename.contains("/") || filename.contains("\\") || filename.equals(".") || filename.equals(".."))
                        throw new IOException("Unsafe file name from project metadata.");
                    String folder=switch(type){case "resourcepack"->"resourcepacks";case "shader"->"shaderpacks";default->"mods";};
                    Path destination=ROOT.resolve("instances").resolve(safeName(targetInstance)).resolve(folder).normalize();
                    Files.createDirectories(destination);
                    Path output = destination.resolve(filename).normalize();
                    if (!output.startsWith(destination)) throw new IOException("Unsafe download destination.");
                    HttpRequest req=HttpRequest.newBuilder(downloadUri).timeout(Duration.ofMinutes(2)).header("User-Agent","OGBONEX/Overdrive/0.1.0").GET().build();
                    HttpResponse<Path> res=HTTP.send(req,HttpResponse.BodyHandlers.ofFile(output));
                    if(res.statusCode()!=200) {
                        Files.deleteIfExists(output);
                        throw new IOException("Download failed with HTTP "+res.statusCode());
                    }
                    SwingUtilities.invokeLater(()->{install.setEnabled(true);install.setText("Install selected version");status.setText("  Installed "+filename+" into "+targetInstance);});
                }catch(Exception ex){SwingUtilities.invokeLater(()->{install.setEnabled(true);install.setText("Install selected version");error("Install failed: "+ex.getMessage());});}
            });
        });
        load.doClick();
        JOptionPane.showMessageDialog(frame,panel,"Project details — "+title,JOptionPane.PLAIN_MESSAGE);
    }

    private void manageInstance(String instance) {
        Path folder=ROOT.resolve("instances").resolve(safeName(instance));
        JPanel panel=new JPanel(new GridLayout(0,1,8,8));panel.setBackground(BG);
        JButton mods=actionButton("Open mods folder"), packs=actionButton("Open resource packs folder"), shaders=actionButton("Open shader packs folder");
        JButton diagnose=actionButton("Diagnose / repair…"), duplicate=actionButton("Duplicate instance…"), importFile=actionButton("Import local content…"), importPack=actionButton("Import .mrpack modpack…"), importBackup=actionButton("Import backup as new instance…"), installFabric=actionButton("Install Fabric"), exportBackup=actionButton("Export instance backup…"), launch=actionButton("Launch"), delete=actionButton("Delete instance");
        diagnose.addActionListener(e->diagnoseInstance(instance));
        duplicate.addActionListener(e->duplicateInstance(instance));
        mods.addActionListener(e->openPath(folder.resolve("mods")));
        packs.addActionListener(e->openPath(folder.resolve("resourcepacks")));
        shaders.addActionListener(e->openPath(folder.resolve("shaderpacks")));
        importFile.addActionListener(e->importIntoInstance(instance));
        importPack.addActionListener(e->importMrpack(instance));
        importBackup.addActionListener(e->importInstanceBackup());
        installFabric.addActionListener(e->installFabric(instance));
        exportBackup.addActionListener(e->exportInstanceBackup(instance));
        launch.addActionListener(e->error("Minecraft launching requires an authenticated Minecraft account. Local profiles are launcher profiles only; Microsoft sign-in is not included in this build."));
        delete.addActionListener(e->{if(instance.equals("Default")){error("The Default instance cannot be deleted.");return;}
            if(JOptionPane.showConfirmDialog(frame,"Delete instance '"+instance+"' and its files?","Confirm deletion",JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION){
                try{deleteTree(folder);if(selectedInstance.equals(instance))selectedInstance="Default";openPage("Instances");}catch(IOException ex){error("Could not delete instance: "+ex.getMessage());}
            }});
        for(JButton b:List.of(diagnose,duplicate,mods,packs,shaders,importFile,importPack,importBackup,installFabric,exportBackup,launch,delete))panel.add(b);
        JOptionPane.showMessageDialog(frame,panel,"Manage "+instance,JOptionPane.PLAIN_MESSAGE);
    }
    private void diagnoseInstance(String instance) {
        Path instances = ROOT.resolve("instances").toAbsolutePath().normalize();
        Path folder = instances.resolve(safeName(instance)).normalize();
        if (!folder.startsWith(instances) || !Files.isDirectory(folder, LinkOption.NOFOLLOW_LINKS)
                || Files.isSymbolicLink(folder)) {
            error("The instance folder is missing, unsafe, or is a symbolic link.");
            return;
        }

        List<Path> missingFolders = new ArrayList<>();
        List<String> findings = new ArrayList<>();
        for (String name : List.of("mods", "config", "resourcepacks", "shaderpacks", "minecraft")) {
            Path expected = folder.resolve(name);
            if (Files.isSymbolicLink(expected)) findings.add("Unsafe symbolic link: " + name + " (not changed)");
            else if (Files.exists(expected, LinkOption.NOFOLLOW_LINKS)) {
                if (!Files.isDirectory(expected, LinkOption.NOFOLLOW_LINKS))
                    findings.add("Expected folder is a file: " + name + " (not changed)");
            } else {
                missingFolders.add(expected);
                findings.add("Missing folder: " + name);
            }
        }

        Path metadata = folder.resolve("instance.json");
        boolean metadataValid = false;
        if (Files.isSymbolicLink(metadata)) findings.add("instance.json is a symbolic link (not changed)");
        else if (!Files.isRegularFile(metadata, LinkOption.NOFOLLOW_LINKS))
            findings.add("Missing instance.json metadata (not recreated automatically)");
        else {
            try {
                if (Files.size(metadata) > 100_000) throw new IOException("metadata file is unexpectedly large");
                JsonObject json = JsonParser.parseString(Files.readString(metadata)).getAsJsonObject();
                if (!json.has("name") || !json.get("name").isJsonPrimitive()
                        || !json.has("gameVersion") || !json.get("gameVersion").isJsonPrimitive())
                    findings.add("instance.json is missing required name/gameVersion fields");
                else { metadataValid = true; findings.add("Instance metadata: valid"); }
            } catch (Exception ex) {
                findings.add("instance.json cannot be read: " + ex.getMessage() + " (not overwritten)");
            }
        }
        if (findings.isEmpty()) findings.add("No issues found.");
        String report = String.join("\n", findings);
        if (missingFolders.isEmpty()) {
            JOptionPane.showMessageDialog(frame, report, "Instance diagnostics — " + instance, JOptionPane.INFORMATION_MESSAGE);
            return;
        }
        int choice = JOptionPane.showConfirmDialog(frame,
                report + "\n\nCreate only the missing standard folders? Existing files and metadata will not be changed.",
                "Instance diagnostics — " + instance, JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice != JOptionPane.YES_OPTION) return;
        try {
            for (Path path : missingFolders) {
                Path normalized = path.toAbsolutePath().normalize();
                if (!normalized.startsWith(folder) || Files.exists(normalized, LinkOption.NOFOLLOW_LINKS))
                    throw new IOException("An expected folder changed during repair; no further changes were made.");
                Files.createDirectory(normalized);
            }
            status.setText("  Repaired " + missingFolders.size() + " missing folder(s) in " + instance
                    + (metadataValid ? "" : " — metadata still needs attention"));
            JOptionPane.showMessageDialog(frame,
                    "Created " + missingFolders.size() + " missing standard folder(s).\n"
                            + "No existing files were deleted or overwritten.\n"
                            + (metadataValid ? "Instance metadata is valid." : "Review the metadata warning above."),
                    "Repair complete", JOptionPane.INFORMATION_MESSAGE);
        } catch (IOException ex) { error("Repair stopped safely: " + ex.getMessage()); }
    }

    private void duplicateInstance(String sourceName) {
        Path instances = ROOT.resolve("instances").toAbsolutePath().normalize();
        Path source = instances.resolve(safeName(sourceName)).normalize();
        if (!source.startsWith(instances) || !Files.isDirectory(source)) {
            error("The source instance folder is missing or invalid.");
            return;
        }
        JTextField name = new JTextField(sourceName + " Copy", 22);
        if (JOptionPane.showConfirmDialog(frame, new Object[]{"New instance name", name},
                "Duplicate instance", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        String folderName = safeName(name.getText().trim());
        if (folderName.isBlank() || folderName.equals(".") || folderName.equals("..")) {
            error("Enter a valid instance name.");
            return;
        }
        Path destination = instances.resolve(folderName).normalize();
        if (!destination.startsWith(instances) || Files.exists(destination)) {
            error("An instance with that name already exists.");
            return;
        }
        Path staging = instances.resolve("." + folderName + ".copy-" + UUID.randomUUID()).normalize();
        status.setText("  Duplicating " + sourceName + "…");
        CompletableFuture.runAsync(() -> {
            try {
                Files.createDirectories(staging);
                try (var walk = Files.walk(source)) {
                    for (Path item : walk.sorted().toList()) {
                        if (Files.isSymbolicLink(item)) continue;
                        Path relative = source.relativize(item).normalize();
                        if (relative.isAbsolute() || relative.startsWith(".."))
                            throw new IOException("Instance contains an unsafe path.");
                        Path target = staging.resolve(relative).normalize();
                        if (!target.startsWith(staging)) throw new IOException("Instance contains an unsafe path.");
                        if (Files.isDirectory(item, LinkOption.NOFOLLOW_LINKS)) {
                            Files.createDirectories(target);
                        } else if (Files.isRegularFile(item, LinkOption.NOFOLLOW_LINKS)) {
                            Files.createDirectories(target.getParent());
                            Files.copy(item, target, StandardCopyOption.COPY_ATTRIBUTES);
                        }
                    }
                }
                try {
                    Files.move(staging, destination, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException ignored) {
                    Files.move(staging, destination);
                }
                SwingUtilities.invokeLater(() -> {
                    status.setText("  Instance duplicated: " + folderName);
                    openPage("Instances");
                });
            } catch (Exception ex) {
                try { deleteTree(staging); } catch (IOException ignored) { }
                SwingUtilities.invokeLater(() -> error("Could not duplicate instance: " + ex.getMessage()));
            }
        });
    }

    private void exportInstanceBackup(String instance) {
        Path source = ROOT.resolve("instances").resolve(safeName(instance)).toAbsolutePath().normalize();
        if (!Files.isDirectory(source)) { error("Instance folder does not exist."); return; }
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Export " + instance + " backup");
        chooser.setSelectedFile(Path.of(safeName(instance) + "-overdrive-backup.zip").toFile());
        if (chooser.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) return;
        Path destination = chooser.getSelectedFile().toPath().toAbsolutePath().normalize();
        if (!destination.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".zip"))
            destination = destination.resolveSibling(destination.getFileName() + ".zip");
        if (destination.startsWith(source)) { error("Choose a backup location outside the instance folder."); return; }
        Path output = destination;
        status.setText("  Exporting " + instance + " backup…");
        CompletableFuture.runAsync(() -> {
            Path temporary = output.resolveSibling(output.getFileName() + ".tmp");
            try {
                Files.createDirectories(output.getParent());
                try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(temporary))) {
                    try (var paths = Files.walk(source)) {
                        for (Path file : paths.filter(Files::isRegularFile).sorted().toList()) {
                            if (Files.isSymbolicLink(file)) continue;
                            Path relative = source.relativize(file).normalize();
                            if (relative.isAbsolute() || relative.startsWith(".."))
                                throw new IOException("Instance contains an unsafe file path.");
                            String entryName = relative.toString().replace(java.io.File.separatorChar, '/');
                            zip.putNextEntry(new ZipEntry(entryName));
                            try (var input = Files.newInputStream(file)) { input.transferTo(zip); }
                            zip.closeEntry();
                        }
                    }
                }
                try {
                    Files.move(temporary, output, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException ignored) {
                    Files.move(temporary, output, StandardCopyOption.REPLACE_EXISTING);
                }
                SwingUtilities.invokeLater(() -> status.setText("  Backup exported: " + output));
            } catch (Exception ex) {
                try { Files.deleteIfExists(temporary); } catch (IOException ignored) { }
                SwingUtilities.invokeLater(() -> error("Could not export instance backup: " + ex.getMessage()));
            }
        });
    }

    private void importInstanceBackup() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("Choose an OverDrive instance backup");
        chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("OverDrive ZIP backup (*.zip)", "zip"));
        if (chooser.showOpenDialog(frame) != JFileChooser.APPROVE_OPTION) return;
        Path archive = chooser.getSelectedFile().toPath();
        String suggested = archive.getFileName().toString().replaceFirst("(?i)\\.zip$", "").replaceFirst("-overdrive-backup$", "");
        JTextField name = new JTextField(safeName(suggested), 22);
        if (JOptionPane.showConfirmDialog(frame, new Object[]{"New instance name", name}, "Import backup", JOptionPane.OK_CANCEL_OPTION) != JOptionPane.OK_OPTION) return;
        String instanceName = name.getText().trim();
        if (instanceName.isBlank()) { error("Enter a name for the imported instance."); return; }
        String folderName = safeName(instanceName);
        if (folderName.isBlank() || folderName.equals(".") || folderName.equals("..")) { error("That instance name is not valid."); return; }
        Path instances = ROOT.resolve("instances").toAbsolutePath().normalize();
        Path destination = instances.resolve(folderName).normalize();
        if (!destination.startsWith(instances) || Files.exists(destination)) { error("An instance with that name already exists."); return; }
        Path staging = instances.resolve("." + folderName + ".import-" + UUID.randomUUID()).normalize();
        status.setText("  Importing instance backup…");
        CompletableFuture.runAsync(() -> {
            try {
                Files.createDirectories(staging);
                long total = 0;
                int entries = 0;
                try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(archive))) {
                    ZipEntry entry;
                    while ((entry = zip.getNextEntry()) != null) {
                        if (++entries > 20000) throw new IOException("Backup contains too many files.");
                        String entryName = entry.getName();
                        if (entryName.isBlank() || entryName.startsWith("/") || entryName.startsWith("\\") || entryName.contains("\\") || entryName.matches("^[A-Za-z]:.*"))
                            throw new IOException("Backup contains an unsafe file path.");
                        Path relative = Path.of(entryName).normalize();
                        if (relative.isAbsolute() || relative.startsWith("..")) throw new IOException("Backup contains an unsafe file path.");
                        Path output = staging.resolve(relative).normalize();
                        if (!output.startsWith(staging)) throw new IOException("Backup contains an unsafe file path.");
                        if (entry.isDirectory()) Files.createDirectories(output);
                        else {
                            Files.createDirectories(output.getParent());
                            try (var out = Files.newOutputStream(output, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
                                byte[] buffer = new byte[8192];
                                int count;
                                while ((count = zip.read(buffer)) != -1) {
                                    total += count;
                                    if (total > 1_000_000_000L) throw new IOException("Backup exceeds the 1 GB expanded-size limit.");
                                    out.write(buffer, 0, count);
                                }
                            }
                        }
                        zip.closeEntry();
                    }
                }
                Path metadataPath = staging.resolve("instance.json");
                if (!Files.isRegularFile(metadataPath) || Files.size(metadataPath) > 100_000)
                    throw new IOException("This ZIP is not a valid OverDrive instance backup.");
                JsonObject metadata = JsonParser.parseString(Files.readString(metadataPath)).getAsJsonObject();
                metadata.addProperty("name", instanceName);
                Files.writeString(metadataPath, metadata.toString());
                try { Files.move(staging, destination, StandardCopyOption.ATOMIC_MOVE); }
                catch (AtomicMoveNotSupportedException ignored) { Files.move(staging, destination); }
                SwingUtilities.invokeLater(() -> {
                    selectedInstance = folderName;
                    status.setText("  Imported instance backup: " + folderName);
                    openPage("Instances");
                });
            } catch (Exception ex) {
                try { deleteTree(staging); } catch (IOException ignored) { }
                SwingUtilities.invokeLater(() -> error("Could not import instance backup: " + ex.getMessage()));
            }
        });
    }

    private void importIntoInstance(String instance){
        JFileChooser chooser=new JFileChooser();if(chooser.showOpenDialog(frame)!=JFileChooser.APPROVE_OPTION)return;
        Path source=chooser.getSelectedFile().toPath();String name=source.getFileName().toString().toLowerCase(Locale.ROOT);
        String target=name.endsWith(".zip")?"resourcepacks":name.endsWith(".jar")?"mods":null;
        if(target==null){error("Choose a .jar mod or .zip resource pack. Shader packs can be placed in the shaderpacks folder.");return;}
        try{Path dest=ROOT.resolve("instances").resolve(safeName(instance)).resolve(target);Files.createDirectories(dest);Files.copy(source,dest.resolve(source.getFileName()),StandardCopyOption.REPLACE_EXISTING);status.setText("  Imported "+source.getFileName());}
        catch(IOException ex){error("Import failed: "+ex.getMessage());}
    }
    private void installFabric(String instance) {
        String mcVersion = instanceVersion(instance);
        int choose = JOptionPane.showConfirmDialog(frame, "Install Fabric for Minecraft " + mcVersion + "?", "Fabric installation", JOptionPane.OK_CANCEL_OPTION);
        if (choose != JOptionPane.OK_OPTION) return;
        if (mcVersion == null || !mcVersion.matches("^[0-9]+\\.[0-9]+(?:\\.[0-9]+)?(?:[-+][A-Za-z0-9._-]+)?$") || !isMinecraft120OrNewer(mcVersion)) { error("OverDrive supports Fabric installation for Minecraft 1.20 and newer releases. Check the selected version."); return; }
        String loaderVersion = JOptionPane.showInputDialog(frame, "Fabric Loader version (blank = latest):", "");
        if (loaderVersion == null) return;
        Path gameDir = ROOT.resolve("instances").resolve(safeName(instance)).resolve("minecraft");
        status.setText("  Installing Fabric for " + instance + "…");
        CompletableFuture.runAsync(() -> {
            try {
                HttpRequest metaRequest = HttpRequest.newBuilder(URI.create("https://meta.fabricmc.net/v2/versions/installer")).timeout(Duration.ofSeconds(20)).GET().build();
                HttpResponse<String> metaResponse = HTTP.send(metaRequest, HttpResponse.BodyHandlers.ofString());
                if (metaResponse.statusCode() != 200) throw new IOException("Could not retrieve Fabric installer metadata.");
                JsonArray installers = JsonParser.parseString(metaResponse.body()).getAsJsonArray();
                if (installers.isEmpty()) throw new IOException("No Fabric installer release is available.");
                HttpRequest loaderCheck = HttpRequest.newBuilder(URI.create("https://meta.fabricmc.net/v2/versions/loader/" + mcVersion))
                        .timeout(Duration.ofSeconds(20)).GET().build();
                HttpResponse<String> loaderResponse = HTTP.send(loaderCheck, HttpResponse.BodyHandlers.ofString());
                if (loaderResponse.statusCode() != 200 || JsonParser.parseString(loaderResponse.body()).getAsJsonArray().isEmpty()) {
                    throw new IOException("Fabric does not currently publish a compatible loader for Minecraft " + mcVersion + ".");
                }
                String installerVersion = value(installers.get(0).getAsJsonObject(), "version", "");
                if (installerVersion.isBlank()) throw new IOException("Fabric installer metadata was incomplete.");
                String installerUrl = "https://maven.fabricmc.net/net/fabricmc/fabric-installer/" + installerVersion + "/fabric-installer-" + installerVersion + ".jar";
                Path installer = ROOT.resolve("cache").resolve("fabric-installer-" + installerVersion + ".jar");
                Files.createDirectories(installer.getParent());
                HttpRequest download = HttpRequest.newBuilder(URI.create(installerUrl)).timeout(Duration.ofMinutes(2)).GET().build();
                HttpResponse<Path> downloaded = HTTP.send(download, HttpResponse.BodyHandlers.ofFile(installer));
                if (downloaded.statusCode() != 200) throw new IOException("Fabric installer download failed.");
                Files.createDirectories(gameDir);
                String javaExecutable = PREFS.get("javaPath", "").isBlank() ? "java" : PREFS.get("javaPath", "");
                List<String> command = new ArrayList<>(List.of(javaExecutable, "-jar", installer.toString(), "client", "-dir", gameDir.toString(), "-mcversion", mcVersion, "-noprofile"));
                if (!loaderVersion.isBlank()) { command.add("-loader"); command.add(loaderVersion.trim()); }
                Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
                String output;
                try (var reader = new java.io.BufferedReader(new java.io.InputStreamReader(process.getInputStream()))) { output = reader.lines().limit(100).collect(java.util.stream.Collectors.joining("\\n")); }
                int exit = process.waitFor();
                if (exit != 0) throw new IOException("Fabric installer exited with code " + exit + ": " + output);
                SwingUtilities.invokeLater(() -> status.setText("  Fabric installed for " + instance + " (" + mcVersion + ")"));
            } catch (Exception ex) { SwingUtilities.invokeLater(() -> error("Fabric installation failed: " + ex.getMessage())); }
        });
    }

    private void importMrpack(String instance) {
        JFileChooser chooser=new JFileChooser();
        chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("Modrinth modpack (*.mrpack)","mrpack"));
        if(chooser.showOpenDialog(frame)!=JFileChooser.APPROVE_OPTION)return;
        Path archive=chooser.getSelectedFile().toPath();
        Path root=ROOT.resolve("instances").resolve(safeName(instance)).toAbsolutePath().normalize();
        status.setText("  Importing modpack…");
        CompletableFuture.runAsync(()->{
            try(ZipFile zip=new ZipFile(archive.toFile())){
                ZipEntry manifestEntry=zip.getEntry("modrinth.index.json");
                if(manifestEntry==null||manifestEntry.getSize()>2_000_000)throw new IOException("Invalid Modrinth modpack manifest.");
                JsonObject manifest;
                try(var in=zip.getInputStream(manifestEntry)){manifest=JsonParser.parseReader(new java.io.InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();}
                if(!"1".equals(value(manifest,"formatVersion","")))throw new IOException("Unsupported Modrinth pack format.");
                JsonArray files=manifest.getAsJsonArray("files");
                if(files==null||files.size()>5000)throw new IOException("Modpack file list is invalid or too large.");
                int count=0;
                for(var item:files){
                    JsonObject f=item.getAsJsonObject();
                    String relative=value(f,"path","");
                    Path target=root.resolve(relative).normalize();
                    if(relative.isBlank()||relative.startsWith("/")||relative.contains("\\\\")||!target.startsWith(root))throw new IOException("Unsafe path in modpack manifest.");
                    if(f.has("env")&&"unsupported".equals(value(f.getAsJsonObject("env"),"client","")))continue;
                    JsonArray urls=f.getAsJsonArray("downloads");if(urls==null||urls.isEmpty())continue;
                    URI uri=URI.create(urls.get(0).getAsString());
                    if(!"https".equalsIgnoreCase(uri.getScheme())||uri.getHost()==null||!(uri.getHost().equals("cdn.modrinth.com")||uri.getHost().equals("modrinth.com")||uri.getHost().endsWith(".modrinth.com")))throw new IOException("Blocked external modpack download host.");
                    HttpRequest request=HttpRequest.newBuilder(uri).timeout(Duration.ofMinutes(3)).header("User-Agent","OGBONEX/Overdrive/0.1.0").GET().build();
                    HttpResponse<byte[]> response=HTTP.send(request,HttpResponse.BodyHandlers.ofByteArray());
                    if(response.statusCode()!=200||response.body().length>100_000_000)throw new IOException("Modpack download failed or exceeded the 100 MB per-file limit.");
                    if(f.has("hashes")&&f.getAsJsonObject("hashes").has("sha1")){
                        byte[] digest=MessageDigest.getInstance("SHA-1").digest(response.body());StringBuilder hex=new StringBuilder();
                        for(byte v:digest)hex.append(String.format("%02x",v));
                        if(!hex.toString().equalsIgnoreCase(f.getAsJsonObject("hashes").get("sha1").getAsString()))throw new IOException("A modpack file failed its SHA-1 check.");
                    }
                    Files.createDirectories(target.getParent());Files.write(target,response.body());count++;
                }
                int overrides=0;var entries=zip.entries();
                while(entries.hasMoreElements()){
                    ZipEntry entry=entries.nextElement();if(entry.isDirectory()||!entry.getName().startsWith("overrides/"))continue;
                    String relative=entry.getName().substring("overrides/".length());Path target=root.resolve(relative).normalize();
                    if(relative.isBlank()||!target.startsWith(root)||entry.getSize()>100_000_000)throw new IOException("Unsafe or oversized override file.");
                    Files.createDirectories(target.getParent());
                    try(var in=zip.getInputStream(entry)){byte[] bytes=in.readNBytes(100_000_001);if(bytes.length>100_000_000)throw new IOException("Override exceeds 100 MB.");Files.write(target,bytes);}
                    overrides++;
                }
                int total=count,overrideCount=overrides;
                SwingUtilities.invokeLater(()->status.setText("  Modpack imported: "+total+" downloads and "+overrideCount+" overrides"));
            }catch(Exception ex){SwingUtilities.invokeLater(()->error("Modpack import failed: "+ex.getMessage()));}
        });
    }

    private void openPath(Path path){try{Files.createDirectories(path);if(Desktop.isDesktopSupported())Desktop.getDesktop().open(path.toFile());}catch(Exception ex){error("Could not open folder: "+ex.getMessage());}}
    private void deleteTree(Path root)throws IOException{if(!Files.exists(root))return;try(var walk=Files.walk(root)){for(Path p:walk.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}}

    private void buildInstances(JPanel body) {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0)); bar.setOpaque(false);
        JButton create = actionButton("＋  New instance");
        create.addActionListener(e -> createInstance());
        bar.add(create);
        body.add(bar, BorderLayout.NORTH);
        JPanel list = new JPanel(); list.setOpaque(false); list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        for (String instance : listInstances()) {
            JPanel row = new JPanel(new BorderLayout(12, 0)); row.setBackground(PANEL);
            row.setBorder(new CompoundBorder(LauncherUi.roundedBorder(BORDER, 14), new EmptyBorder(16, 16, 16, 16)));
            row.add(label("▣   " + instance, 15, TEXT), BorderLayout.CENTER);
            JButton select = actionButton(instance.equals(selectedInstance) ? "Selected" : "Select");
            select.addActionListener(e -> { selectedInstance = instance; status.setText("  Active instance: " + instance); openPage("Instances"); });
            JButton manage=actionButton("Manage"); manage.addActionListener(e->manageInstance(instance));
            JPanel controls=new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0));controls.setOpaque(false);controls.add(select);controls.add(manage);
            row.add(controls,BorderLayout.EAST);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 62));
            list.add(row); list.add(Box.createVerticalStrut(8));
        }
        body.add(list, BorderLayout.CENTER);
    }

    private void createInstance() {
        JTextField name = new JTextField("My instance", 18);
        JComboBox<String> versions = new JComboBox<>(new String[]{PREFS.get("defaultVersion", "1.20.1")});
        versions.setEditable(true);
        JLabel loading = label("Loading official Minecraft versions…", 11, MUTED);
        JButton reload = actionButton("Refresh versions");
        JPanel form = new JPanel(new GridLayout(0,1,7,7));
        form.add(new JLabel("Instance name")); form.add(name);
        form.add(new JLabel("Minecraft Java version (releases and snapshots)")); form.add(versions);
        form.add(loading); form.add(reload);
        reload.addActionListener(e -> {
            reload.setEnabled(false); loading.setText("Loading version manifest…");
            CompletableFuture.runAsync(() -> {
                try {
                    HttpRequest req=HttpRequest.newBuilder(URI.create("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json")).timeout(Duration.ofSeconds(20)).GET().build();
                    HttpResponse<String> res=HTTP.send(req,HttpResponse.BodyHandlers.ofString());
                    if(res.statusCode()!=200)throw new IOException("Mojang version manifest returned HTTP "+res.statusCode());
                    JsonArray list=JsonParser.parseString(res.body()).getAsJsonObject().getAsJsonArray("versions");
                    List<String> ids=new ArrayList<>();for(var item:list){JsonObject entry=item.getAsJsonObject();String id=value(entry,"id","");if("release".equals(value(entry,"type",""))&&isMinecraft120OrNewer(id))ids.add(id);}
                    SwingUtilities.invokeLater(()->{Object current=versions.getSelectedItem();versions.removeAllItems();for(String id:ids)versions.addItem(id);if(current!=null)versions.setSelectedItem(current);loading.setText("Loaded "+ids.size()+" official versions, including snapshots.");reload.setEnabled(true);});
                } catch(Exception ex){SwingUtilities.invokeLater(()->{loading.setText("Could not load versions: "+ex.getMessage());reload.setEnabled(true);});}
            });
        });
        reload.doClick();
        if(JOptionPane.showConfirmDialog(frame,form,"Create Minecraft instance",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
        String instanceName=name.getText().trim(), version=String.valueOf(versions.getEditor().getItem()).trim();
        if(instanceName.isBlank()||version.isBlank()){error("Enter an instance name and Minecraft version.");return;}
        if(!isMinecraft120OrNewer(version)){error("Choose an official Minecraft Java release from 1.20 or newer.");return;}
        try {
            Path folder=ROOT.resolve("instances").resolve(safeName(instanceName));
            Files.createDirectories(folder.resolve("mods"));Files.createDirectories(folder.resolve("resourcepacks"));Files.createDirectories(folder.resolve("config"));
            JsonObject metadata=new JsonObject();metadata.addProperty("name",instanceName);metadata.addProperty("gameVersion",version);metadata.addProperty("loader","Fabric");
            Files.writeString(folder.resolve("instance.json"),metadata.toString());
            selectedInstance=folder.getFileName().toString();PREFS.put("defaultVersion",version);
            status.setText("  Created "+selectedInstance+" for Minecraft "+version);openPage("Instances");
        } catch(IOException ex){error("Could not create instance: "+ex.getMessage());}
    }

    private String instanceVersion(String instance) {
        Path metadata=ROOT.resolve("instances").resolve(safeName(instance)).resolve("instance.json");
        try { if(Files.isRegularFile(metadata)) return value(JsonParser.parseString(Files.readString(metadata)).getAsJsonObject(),"gameVersion","1.20.1"); }
        catch(Exception ignored) {}
        return PREFS.get("defaultVersion","1.20.1");
    }

    private List<String> listInstances() {
        Path dir = ROOT.resolve("instances");
        try {
            Files.createDirectories(dir);
            try (var paths = Files.list(dir)) {
                List<String> names = paths.filter(Files::isDirectory).map(p -> p.getFileName().toString()).sorted().toList();
                if (names.isEmpty()) { Files.createDirectories(dir.resolve("Default/mods")); Files.createDirectories(dir.resolve("Default/resourcepacks")); return List.of("Default"); }
                return names;
            }
        } catch (IOException ex) { return List.of("Default"); }
    }


    private JsonObject savedProjects(){try{return JsonParser.parseString(PREFS.get("savedProjects","{}")).getAsJsonObject();}catch(Exception ex){return new JsonObject();}}
    private boolean isSaved(String id){return id!=null&&!id.isBlank()&&savedProjects().has(id);}
    private void toggleSaved(String id,String title,String slug,String type){
        if(id==null||id.isBlank())return;JsonObject all=savedProjects();
        if(all.has(id))all.remove(id);else{JsonObject p=new JsonObject();p.addProperty("title",title);p.addProperty("slug",slug);p.addProperty("type",type);all.add(id,p);}
        PREFS.put("savedProjects",all.toString());status.setText(all.has(id)?"  Saved "+title+" to library":"  Removed "+title+" from library");
    }
    private void browse(String url){try{Desktop.getDesktop().browse(URI.create(url));}catch(Exception ex){status.setText("  Could not open link");}}

    private void buildLibrary(JPanel body) {
        JPanel list=new JPanel(); list.setOpaque(false); list.setLayout(new BoxLayout(list,BoxLayout.Y_AXIS));
        JsonObject saved=savedProjects();
        for(String id:saved.keySet()){
            JsonObject p=saved.getAsJsonObject(id);
            JPanel row=new JPanel(new BorderLayout(10,0)); row.setBackground(PANEL);
            row.setBorder(new CompoundBorder(new LineBorder(BORDER),new EmptyBorder(12,14,12,14)));
            row.add(label(value(p,"title","Saved project"),14,TEXT),BorderLayout.CENTER);
            JButton open=actionButton("Open"); open.addActionListener(e->browse("https://modrinth.com/"+value(p,"type","mod")+"/"+value(p,"slug","")));
            JButton remove=actionButton("Remove"); remove.addActionListener(e->{saved.remove(id);PREFS.put("savedProjects",saved.toString());openPage("My Library");});
            JPanel buttons=new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0));buttons.setOpaque(false);buttons.add(open);buttons.add(remove);row.add(buttons,BorderLayout.EAST);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE,60));list.add(row);list.add(Box.createVerticalStrut(8));
        }
        if(saved.size()==0)list.add(simpleCard("Your library is empty","Save projects from Discover to keep them here."));
        JScrollPane pane=new JScrollPane(list);pane.setBorder(null);pane.getViewport().setBackground(BG);body.add(pane,BorderLayout.CENTER);
    }

    private void buildSettings(JPanel body) {
        body.add(new LauncherSettingsPanel(() -> {}), BorderLayout.CENTER);
    }

    private JPanel simpleCard(String title, String description) {
        JPanel p = new JPanel(); p.setBackground(PANEL); p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(new CompoundBorder(new LineBorder(BORDER), new EmptyBorder(16, 18, 16, 18)));
        p.add(label(title, 15, TEXT)); p.add(Box.createVerticalStrut(8));
        p.add(label("<html>" + description.replace("&", "&amp;").replace("<", "&lt;").replace("\n", "<br>") + "</html>", 12, MUTED));
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        return p;
    }

    private void styleCombo(JComboBox<?> combo) {
        combo.setBackground(PANEL); combo.setForeground(TEXT); combo.setFont(new Font("Dialog", Font.PLAIN, 12));
    }

    private JButton actionButton(String text) {
        return LauncherUi.button(text, PANEL2, TEXT);
    }

    private JLabel label(String text, int size, Color color) {
        JLabel l = new JLabel(text); l.setFont(new Font("Dialog", Font.PLAIN, size)); l.setForeground(color); return l;
    }

    private String value(JsonObject obj, String key, String fallback) {
        return obj.has(key) && !obj.get(key).isJsonNull() ? obj.get(key).getAsString() : fallback;
    }

    private String safeName(String name) {
        return name.trim().replaceAll("[^a-zA-Z0-9 _.-]", "_");
    }

    private void error(String message) {
        JOptionPane.showMessageDialog(frame, message, "OverDrive", JOptionPane.ERROR_MESSAGE);
    }
}
