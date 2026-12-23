package com.overdrive.launcher;

import com.google.gson.JsonObject;
import com.google.gson.JsonElement;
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
    private static final Color BG = new Color(13, 13, 15);
    private static final Color SIDEBAR = new Color(19, 19, 22);
    private static final Color PANEL = new Color(24, 24, 28);
    private static final Color PANEL2 = new Color(35, 32, 35);
    private static final Color BORDER = new Color(49, 45, 48);
    private static final Color TEXT = new Color(245, 242, 243);
    private static final Color MUTED = new Color(166, 158, 163);
    private static final Color GREEN = new Color(134, 24, 237);
    private static final Path ROOT = Path.of(System.getProperty("user.home"), ".overdrive");
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    private final JFrame frame = new JFrame("AstraX");
    private final LauncherFeedback feedback = new LauncherFeedback(frame);
    private final JProgressBar transferProgress = new JProgressBar(0, 100);
    private final AtomicLong transferId = new AtomicLong();
    private final JPanel content = new JPanel(new BorderLayout(0, 18));
    private JPanel sidebarPanel;
    private boolean sidebarExpanded = true;
    private final Map<String, JButton> navigationButtons = new LinkedHashMap<>();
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
    private final LauncherDiscordPresence discordPresence = new LauncherDiscordPresence();

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new OverdriveLauncher().show());
    }

    private void show() {
        frame.setIconImages(List.of(BrandIcon.image(32), BrandIcon.image(64), BrandIcon.image(128), BrandIcon.image(256)));
        frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        frame.addWindowListener(new WindowAdapter() { @Override public void windowClosed(WindowEvent e) { discordPresence.close(); } });
        discordPresence.start();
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
        transferProgress.setPreferredSize(new Dimension(160, 5));
        transferProgress.setForeground(GREEN);
        transferProgress.setBorderPainted(false);
        transferProgress.setVisible(false);
        footer.add(transferProgress, BorderLayout.CENTER);
        JLabel footerRight = label("AstraX", 11, MUTED);
        footer.add(footerRight, BorderLayout.EAST);
        frame.add(footer, BorderLayout.SOUTH);
        LauncherUi.applyTheme(frame, PREFS.get("theme", "Dark"));
        openPage("Home");
        frame.setVisible(true);
        if (PREFS.getBoolean("checkUpdates", true)) SwingUtilities.invokeLater(() -> LauncherUpdater.check(frame, true));
        if (!PREFS.getBoolean("onboardingComplete", false)) FirstRunWizard.show(frame, () -> { PREFS.putBoolean("onboardingComplete", true); });
    }

    private JPanel sidebar() {
        navigationButtons.clear();
        JPanel side = new JPanel();
        side.setBackground(SIDEBAR);
        side.setPreferredSize(new Dimension(sidebarExpanded ? 232 : 76, 0));
        side.setBorder(new MatteBorder(0, 0, 0, 1, BORDER));
        side.setLayout(new BoxLayout(side, BoxLayout.Y_AXIS));

        JPanel brandRow = new JPanel(new BorderLayout(4, 0));
        brandRow.setOpaque(false);
        brandRow.setBorder(new EmptyBorder(18, sidebarExpanded ? 16 : 10, 8, sidebarExpanded ? 12 : 10));
        JLabel brand = label(sidebarExpanded ? "AstraX" : "", sidebarExpanded ? 21 : 15, TEXT);
        brand.setIcon(new ImageIcon(BrandIcon.image(32)));
        brand.setIconTextGap(9);
        brandRow.add(brand, BorderLayout.CENTER);
        JButton collapse = new JButton(sidebarExpanded ? "‹" : "›");
        collapse.setFont(new Font("Dialog", Font.BOLD, 20));
        collapse.setForeground(MUTED);
        collapse.setBackground(SIDEBAR);
        collapse.setBorder(BorderFactory.createEmptyBorder(2, 7, 2, 7));
        collapse.setFocusPainted(false);
        collapse.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        collapse.setToolTipText(sidebarExpanded ? "Collapse sidebar" : "Expand sidebar");
        collapse.addActionListener(e -> animateSidebarToggle());
        brandRow.add(collapse, BorderLayout.EAST);
        side.add(brandRow);

        if (sidebarExpanded) {
            JLabel sub = label("Minecraft launcher", 11, MUTED);
            sub.setBorder(new EmptyBorder(0, 19, 22, 8));
            side.add(sub);
        } else {
            side.add(Box.createVerticalStrut(12));
        }

        addNavGroup(side, "PLAY", List.of("Home", "Create"));
        addNavGroup(side, "BROWSE", List.of("Discover", "Modpacks", "Mods", "Resource Packs", "Shaders", "Data Packs"));
        addNavGroup(side, "LIBRARY", List.of("My Library", "Instances"));
        addNavGroup(side, "ACCOUNT", List.of("Accounts", "Player"));
        addNavGroup(side, "PREFERENCES", List.of("Settings"));
        side.add(Box.createVerticalGlue());
        if (sidebarExpanded) {
            JLabel account = label("Local profile  •  Not signed in", 11, MUTED);
            account.setBorder(new EmptyBorder(14, 18, 20, 8));
            side.add(account);
        } else {
            JLabel profile = label("●", 12, GREEN);
            profile.setAlignmentX(Component.CENTER_ALIGNMENT);
            profile.setBorder(new EmptyBorder(14, 0, 20, 0));
            profile.setToolTipText("Local profile");
            side.add(profile);
        }
        return side;
    }

    private void addNavGroup(JPanel side, String title, List<String> items) {
        if (sidebarExpanded) {
            JLabel heading = label("  " + title, 10, MUTED);
            heading.setBorder(new EmptyBorder(7, 12, 7, 8));
            side.add(heading);
        } else {
            side.add(Box.createVerticalStrut(7));
        }
        for (String item : items) {
            boolean active = item.equals(page);
            JButton button = new JButton(sidebarExpanded ? item : "");
            button.setIcon(NavigationIcons.forPage(item, active ? TEXT : MUTED));
            button.setIconTextGap(sidebarExpanded ? 12 : 0);
            button.setToolTipText(item);
            button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            button.setRolloverEnabled(true);
            button.setHorizontalAlignment(sidebarExpanded ? SwingConstants.LEFT : SwingConstants.CENTER);
            button.setFont(new Font("Dialog", Font.PLAIN, 14));
            button.setForeground(active ? TEXT : MUTED);
            button.setBackground(active ? new Color(47, 20, 68) : SIDEBAR);
            button.setBorder(BorderFactory.createCompoundBorder(
                    new MatteBorder(0, active ? 3 : 0, 0, 0, active ? GREEN : SIDEBAR),
                    new EmptyBorder(9, sidebarExpanded ? (active ? 17 : 20) : 0, 9, sidebarExpanded ? 8 : 0)));
            button.setFocusPainted(false);
            button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
            button.setPreferredSize(new Dimension(sidebarExpanded ? 230 : 74, 40));
            LauncherUi.animateHover(button);
            button.addActionListener(e -> openPage(item));
            navigationButtons.put(item, button);
            side.add(button);
        }
        side.add(Box.createVerticalStrut(12));
    }

    private void updateNavigationStyles() {
        for (var entry : navigationButtons.entrySet()) {
            String item = entry.getKey();
            JButton button = entry.getValue();
            boolean active = item.equals(page);
            button.setText(sidebarExpanded ? item : "");
            button.setForeground(active ? TEXT : MUTED);
            button.setBackground(active ? new Color(47, 20, 68) : SIDEBAR);
            button.setIcon(NavigationIcons.forPage(item, active ? TEXT : MUTED));
            button.setBorder(BorderFactory.createCompoundBorder(
                    new MatteBorder(0, active ? 3 : 0, 0, 0, active ? GREEN : SIDEBAR),
                    new EmptyBorder(9, sidebarExpanded ? (active ? 17 : 20) : 0, 9, sidebarExpanded ? 8 : 0)));
        }
    }

    private void animateSidebarToggle() {
        if (sidebarPanel == null) return;
        int startWidth = sidebarPanel.getWidth() > 0 ? sidebarPanel.getWidth() : (sidebarExpanded ? 232 : 76);
        sidebarExpanded = !sidebarExpanded;
        int targetWidth = sidebarExpanded ? 232 : 76;
        JPanel next = sidebar();
        next.setPreferredSize(new Dimension(startWidth, 0));
        frame.remove(sidebarPanel);
        sidebarPanel = next;
        frame.add(sidebarPanel, BorderLayout.WEST);
        final long started = System.nanoTime();
        javax.swing.Timer timer = new javax.swing.Timer(16, null);
        timer.addActionListener(e -> {
            if (!frame.isDisplayable()) { timer.stop(); return; }
            float t = Math.min(1f, (System.nanoTime() - started) / 230_000_000f);
            float eased = 1f - (float)Math.pow(1f - t, 3);
            int width = Math.round(startWidth + (targetWidth - startWidth) * eased);
            sidebarPanel.setPreferredSize(new Dimension(width, 0));
            frame.revalidate();
            frame.repaint();
            if (t >= 1f) {
                sidebarPanel.setPreferredSize(new Dimension(targetWidth, 0));
                frame.revalidate();
                timer.stop();
            }
        });
        timer.start();
    }

    private void openPage(String name) {
        searchRequestCounter.incrementAndGet();
        page = name;
        discordPresence.setPage(name);
        updateNavigationStyles();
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
            case "Home" -> buildHome(body);
            case "Discover", "Mods", "Modpacks", "Resource Packs", "Shaders", "Data Packs" -> buildDiscover(body, name);
            case "Instances" -> buildInstances(body);
            case "Create" -> buildCreatePage(body);
            case "My Library" -> buildLibrary(body);
            case "Settings" -> buildSettings(body);
            case "Accounts" -> body.add(new AccountManagerPanel(), BorderLayout.CENTER);
            case "Player" -> body.add(new PlayerPanel(), BorderLayout.CENTER);
            default -> buildDiscover(body, "Discover");
        }
        content.add(LauncherUi.pageTransition(body), BorderLayout.CENTER);
        content.revalidate();
        content.repaint();
        frame.revalidate();
    }

    private String pageDescription(String name) {
        return switch (name) {
            case "Home" -> "Your Minecraft setup, instances, and shortcuts in one place.";
            case "Discover" -> "Explore community-made content for Minecraft.";
            case "Instances" -> "Separate game installations, versions, and mod collections.";
            case "Create" -> "Create a Minecraft instance with the version and loader you want.";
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
                    if ("release".equals(value(version, "type", "")) && isMinecraft119OrNewer(id)) versions.add(id);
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

    private static boolean isMinecraft119OrNewer(String version) {
        java.util.regex.Matcher matcher = Pattern.compile("^(\\d+)\\.(\\d+)").matcher(version);
        if (!matcher.find()) return false;
        try {
            int major = Integer.parseInt(matcher.group(1));
            int minor = Integer.parseInt(matcher.group(2));
            return major > 1 || (major == 1 && minor >= 19);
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
            case "Data Packs" -> "datapack";
            default -> "mod";
        };
        final String version = String.valueOf(gameVersionFilter.getSelectedItem());
        final String loader = String.valueOf(loaderFilter.getSelectedItem());
        final String sortChoice = String.valueOf(sortFilter.getSelectedItem());
        final int offset = searchOffset;
        currentSection = section;
        discordPresence.setSearching(section, query);

        targetResults.removeAll();
        targetResults.setLayout(new BorderLayout());
        JPanel loading = new JPanel(new BorderLayout(0, 10));
        loading.setOpaque(false);
        loading.setBorder(new EmptyBorder(12, 8, 12, 8));
        loading.add(label("Searching Modrinth…", 13, MUTED), BorderLayout.NORTH);
        loading.add(LauncherUi.loadingSkeleton(PANEL, new Color(90, 60, 120)), BorderLayout.CENTER);
        targetResults.add(loading, BorderLayout.NORTH);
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
                        .header("User-Agent", "OGBONEX/AstraX/0.1.0 (launcher)")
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
                                value(project, "project_id", ""), value(project, "icon_url", "")));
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
                    discordPresence.setPage(section);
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
                    discordPresence.setPage(section);
                });
            }
        });
    }

    // Modrinth search hits contain the official project icon URL. Load it off the EDT.
    private static final ConcurrentMap<String, CompletableFuture<ImageIcon>> PROJECT_ICONS = new ConcurrentHashMap<>();

    private static JLabel projectIcon(String iconUrl) {
        JLabel label = new JLabel();
        label.setPreferredSize(new Dimension(48, 48));
        label.setHorizontalAlignment(SwingConstants.CENTER);
        label.setVerticalAlignment(SwingConstants.CENTER);
        label.setText("◇");
        label.setForeground(MUTED);
        label.setToolTipText("Project icon");
        if (iconUrl == null || iconUrl.isBlank()) return label;
        CompletableFuture<ImageIcon> icon = PROJECT_ICONS.computeIfAbsent(iconUrl, url ->
            CompletableFuture.supplyAsync(() -> {
                try {
                    URI uri = URI.create(url);
                    if (!"https".equalsIgnoreCase(uri.getScheme())) return null;
                    HttpRequest req = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(12))
                            .header("User-Agent", "OGBONEX/AstraX/0.1.0 (launcher)").GET().build();
                    HttpResponse<byte[]> res = HTTP.send(req, HttpResponse.BodyHandlers.ofByteArray());
                    if (res.statusCode() != 200 || res.body().length > 8_000_000) return null;
                    java.awt.image.BufferedImage image = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(res.body()));
                    if (image == null) return null;
                    int w = image.getWidth(), h = image.getHeight();
                    double scale = Math.min(48.0 / w, 48.0 / h);
                    int sw = Math.max(1, (int)Math.round(w * scale)), sh = Math.max(1, (int)Math.round(h * scale));
                    java.awt.image.BufferedImage scaled = new java.awt.image.BufferedImage(48, 48, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g = scaled.createGraphics();
                    g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
                    g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
                    g.drawImage(image, (48-sw)/2, (48-sh)/2, sw, sh, null);
                    g.dispose();
                    return new ImageIcon(scaled);
                } catch (Exception ex) {
                    if (ex instanceof InterruptedException) Thread.currentThread().interrupt();
                    return null;
                }
            })
        );
        icon.thenAccept(image -> SwingUtilities.invokeLater(() -> {
            if (image != null) { label.setText(""); label.setIcon(image); }
            else PROJECT_ICONS.remove(iconUrl, icon); // allow a later search to retry
        }));
        return label;
    }

    private JPanel projectCard(String title, String description, String author, String downloads, String slug, String type, String projectId, String iconUrl) {
        JPanel card = new JPanel(new BorderLayout(8, 10));
        card.setBackground(PANEL);
        card.setBorder(new CompoundBorder(LauncherUi.roundedBorder(BORDER, 14), new EmptyBorder(14, 14, 14, 14)));
        JLabel name = label(title, 15, TEXT);
        JLabel meta = label(author + "   •   " + downloads + " downloads", 10, MUTED);
        JTextArea desc = new JTextArea(description);
        desc.setWrapStyleWord(true); desc.setLineWrap(true); desc.setEditable(false);
        desc.setOpaque(false); desc.setForeground(MUTED); desc.setFont(new Font("Dialog", Font.PLAIN, 11));
        JPanel heading = new JPanel(new BorderLayout()); heading.setOpaque(false);
        JPanel titleText = new JPanel(new BorderLayout(0, 2)); titleText.setOpaque(false);
        titleText.add(name, BorderLayout.NORTH); titleText.add(meta, BorderLayout.SOUTH);
        heading.add(projectIcon(iconUrl), BorderLayout.WEST);
        heading.add(titleText, BorderLayout.CENTER);
        JPanel actions=new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0)); actions.setOpaque(false);
        JButton save=actionButton(isSaved(projectId)?"★ Saved":"☆ Save");
        save.addActionListener(e->{toggleSaved(projectId,title,slug,type);save.setText(isSaved(projectId)?"★ Saved":"☆ Save");});
        JButton install=actionButton("Install latest");
        install.addActionListener(e->installLatestProject(title,type,projectId));
        JButton details=actionButton("Details");
        details.addActionListener(e->showProjectDetails(title,description,author,downloads,slug,type,projectId));
        actions.add(save); actions.add(install); actions.add(details);
        card.add(heading,BorderLayout.NORTH); card.add(desc,BorderLayout.CENTER); card.add(actions,BorderLayout.SOUTH);
        java.awt.event.MouseAdapter openDetails = new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                if (SwingUtilities.isLeftMouseButton(e)) showProjectDetails(title,description,author,downloads,slug,type,projectId);
            }
        };
        card.addMouseListener(openDetails); heading.addMouseListener(openDetails);
        titleText.addMouseListener(openDetails); name.addMouseListener(openDetails);
        meta.addMouseListener(openDetails); desc.addMouseListener(openDetails);
        card.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        LauncherUi.animateCard(card, BORDER, new Color(150, 49, 61));
        return card;
    }

    private void showProjectDetails(String title,String description,String author,String downloads,String slug,String type,String projectId) {
        JDialog dialog = new JDialog(frame, "Project details — " + title, true);
        JPanel panel = new JPanel(new BorderLayout(10,10));
        panel.setBackground(BG);
        panel.setBorder(new EmptyBorder(16,16,16,16));

        JTextArea info = new JTextArea(title + "\nBy " + author + "  •  " + downloads + " downloads\n\n" + description);
        info.setWrapStyleWord(true); info.setLineWrap(true); info.setEditable(false);
        info.setBackground(PANEL); info.setForeground(TEXT); info.setFont(new Font("Dialog",Font.PLAIN,13));
        info.setBorder(new EmptyBorder(14,14,14,14));

        DefaultListModel<String> model = new DefaultListModel<>();
        JList<String> versions = new JList<>(model);
        versions.setBackground(PANEL2); versions.setForeground(TEXT);
        versions.setSelectionBackground(new Color(65,35,78));
        versions.setSelectionForeground(TEXT);
        versions.setFont(new Font("Dialog",Font.PLAIN,12));
        List<JsonObject> versionData = new ArrayList<>();

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Description", new JScrollPane(info));
        JPanel versionPanel = new JPanel(new BorderLayout(8,8));
        versionPanel.setOpaque(false);
        versionPanel.add(new JScrollPane(versions),BorderLayout.CENTER);
        JLabel hint = label("Choose a release to install it into one of your instances.",11,MUTED);
        versionPanel.add(hint,BorderLayout.NORTH);
        tabs.addTab("Versions",versionPanel);

        JButton installSelected = actionButton("Install selected version");
        JButton close = actionButton("Close");
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT,8,0));
        actions.setOpaque(false); actions.add(close); actions.add(installSelected);
        panel.add(tabs,BorderLayout.CENTER); panel.add(actions,BorderLayout.SOUTH);
        dialog.setContentPane(panel); dialog.setSize(650,470); dialog.setLocationRelativeTo(frame);

        Runnable loadVersions = () -> {
            hint.setText("Loading published versions…");
            CompletableFuture.runAsync(() -> {
                try {
                    String api="https://api.modrinth.com/v2/project/"+projectId+"/version";
                    HttpRequest req=HttpRequest.newBuilder(URI.create(api)).timeout(Duration.ofSeconds(25))
                            .header("User-Agent","OGBONEX/AstraX/0.1.0").GET().build();
                    HttpResponse<String> res=HTTP.send(req,HttpResponse.BodyHandlers.ofString());
                    if(res.statusCode()!=200)throw new IOException("Modrinth HTTP "+res.statusCode());
                    JsonArray arr=JsonParser.parseString(res.body()).getAsJsonArray();
                    List<JsonObject> sorted=new ArrayList<>();
                    for(JsonElement item:arr) sorted.add(item.getAsJsonObject());
                    sorted.sort((a,b)->value(b,"date_published","").compareTo(value(a,"date_published","")));
                    SwingUtilities.invokeLater(()->{
                        model.clear();versionData.clear();
                        for(JsonObject v:sorted){
                            String mc=v.has("game_versions")?v.get("game_versions").toString():"[]";
                            String loaders=v.has("loaders")?v.get("loaders").toString():"[]";
                            versionData.add(v);
                            model.addElement(value(v,"version_number","unknown")+"   •   MC "+mc+"   •   "+loaders);
                        }
                        hint.setText(sorted.isEmpty()?"No published versions found.":"Showing "+sorted.size()+" releases, newest first.");
                        if(!sorted.isEmpty())versions.setSelectedIndex(0);
                    });
                } catch(Exception ex) {
                    SwingUtilities.invokeLater(()->hint.setText("Could not load versions: "+ex.getMessage()));
                }
            });
        };
        installSelected.addActionListener(e->{
            int idx=versions.getSelectedIndex();
            if(idx<0||idx>=versionData.size()){error("Select a version first in the Versions tab.");return;}
            installProjectVersion(title,type,versionData.get(idx),installSelected);
        });
        close.addActionListener(e->dialog.dispose());
        tabs.addChangeListener(e->{if(tabs.getSelectedIndex()==1&&versionData.isEmpty()&&model.isEmpty())loadVersions.run();});
        dialog.setVisible(true);
    }

    private void installLatestProject(String title,String type,String projectId) {
        status.setText("  Finding latest release for "+title+"…");
        CompletableFuture.runAsync(()->{
            try {
                String api="https://api.modrinth.com/v2/project/"+projectId+"/version";
                HttpRequest req=HttpRequest.newBuilder(URI.create(api)).timeout(Duration.ofSeconds(25))
                        .header("User-Agent","OGBONEX/AstraX/0.1.0").GET().build();
                HttpResponse<String> res=HTTP.send(req,HttpResponse.BodyHandlers.ofString());
                if(res.statusCode()!=200)throw new IOException("Modrinth HTTP "+res.statusCode());
                JsonArray arr=JsonParser.parseString(res.body()).getAsJsonArray();
                if(arr.isEmpty())throw new IOException("This project has no published releases.");
                List<JsonObject> sorted=new ArrayList<>();
                for(JsonElement item:arr)sorted.add(item.getAsJsonObject());
                sorted.sort((a,b)->value(b,"date_published","").compareTo(value(a,"date_published","")));
                SwingUtilities.invokeLater(()->installProjectVersion(title,type,sorted.get(0),null));
            }catch(Exception ex){SwingUtilities.invokeLater(()->error("Could not find latest release: "+ex.getMessage()));}
        });
    }

    private void installProjectVersion(String title,String type,JsonObject version,JButton sourceButton) {
        if("modpack".equals(type)){
            installModpackAsNewInstance(title,version);
            return;
        }
        String targetInstance=chooseProjectInstance(title,type);
        if(targetInstance==null)return;
        JsonArray files=version.getAsJsonArray("files");
        if(files==null||files.isEmpty()){error("This release has no downloadable file.");return;}
        JsonObject chosen=null;
        for(JsonElement item:files){JsonObject file=item.getAsJsonObject();if(file.has("primary")&&file.get("primary").getAsBoolean()){chosen=file;break;}}
        if(chosen==null)chosen=files.get(0).getAsJsonObject();
        String targetVersion=instanceVersion(targetInstance);
        if(version.has("game_versions")&&!version.getAsJsonArray("game_versions").isEmpty()){
            boolean compatible=false;
            for(JsonElement supported:version.getAsJsonArray("game_versions"))if(targetVersion.equals(supported.getAsString())){compatible=true;break;}
            if(!compatible){error("This release does not support Minecraft "+targetVersion+". Open the Versions tab and choose a compatible release.");return;}
        }
        if("mod".equals(type)&&version.has("loaders")&&!version.getAsJsonArray("loaders").isEmpty()){
            String installedLoader=instanceLoader(targetInstance).toLowerCase(Locale.ROOT);
            boolean loaderCompatible=false;
            for(JsonElement supported:version.getAsJsonArray("loaders"))if(installedLoader.equals(supported.getAsString().toLowerCase(Locale.ROOT))){loaderCompatible=true;break;}
            if(!loaderCompatible){error("This mod release does not support the "+instanceLoader(targetInstance)+" loader on this instance.");return;}
        }
        String download=value(chosen,"url",""),filename=value(chosen,"filename","content.jar");
        if(download.isBlank()){error("Modrinth did not provide a download URL.");return;}
        if(sourceButton!=null){sourceButton.setEnabled(false);sourceButton.setText("Installing…");}
        final String releaseName=value(version,"version_number","latest");
        CompletableFuture.runAsync(()->{
            try{
                URI downloadUri=URI.create(download);
                if(!"https".equalsIgnoreCase(downloadUri.getScheme())||downloadUri.getHost()==null)
                    throw new IOException("Project downloads must use a valid HTTPS URL.");
                if(!Path.of(filename).getFileName().toString().equals(filename)||filename.contains("/")||filename.contains("\\")||filename.equals(".")||filename.equals(".."))
                    throw new IOException("Unsafe file name from project metadata.");
                String folder=switch(type){case "resourcepack"->"resourcepacks";case "shader"->"shaderpacks";case "datapack"->"datapacks";default->"mods";};
                Path instanceRoot=ROOT.resolve("instances").resolve(safeName(targetInstance)).toAbsolutePath().normalize();
                Path destination=instanceRoot.resolve(folder).normalize();
                if(!destination.startsWith(instanceRoot))throw new IOException("Unsafe installation destination.");
                Files.createDirectories(destination);
                Path output=destination.resolve(filename).normalize();
                if(!output.startsWith(destination))throw new IOException("Unsafe download destination.");
                HttpRequest request=HttpRequest.newBuilder(downloadUri).timeout(Duration.ofMinutes(3))
                        .header("User-Agent","OGBONEX/AstraX/0.1.0").GET().build();
                downloadProject(request,output,filename);
                SwingUtilities.invokeLater(()->{
                    if(sourceButton!=null){sourceButton.setEnabled(true);sourceButton.setText("Install selected version");}
                    status.setText("  Installed "+title+" "+releaseName+" into "+targetInstance);
                    feedback.notify("Installed "+title+" into "+targetInstance);
                });
            }catch(Exception ex){SwingUtilities.invokeLater(()->{
                if(sourceButton!=null){sourceButton.setEnabled(true);sourceButton.setText("Install selected version");}
                error("Install failed: "+ex.getMessage());
            });}
        });
    }

    private void installModpackAsNewInstance(String title,JsonObject version) {
        JsonArray files=version.getAsJsonArray("files");
        if(files==null||files.isEmpty()){error("This modpack release has no downloadable file.");return;}
        JsonObject chosen=null;
        for(JsonElement item:files){JsonObject f=item.getAsJsonObject();String name=value(f,"filename","").toLowerCase(Locale.ROOT);
            if(name.endsWith(".mrpack")&&f.has("primary")&&f.get("primary").getAsBoolean()){chosen=f;break;}}
        if(chosen==null)for(JsonElement item:files){JsonObject f=item.getAsJsonObject();if(value(f,"filename","").toLowerCase(Locale.ROOT).endsWith(".mrpack")){chosen=f;break;}}
        if(chosen==null){error("This release does not contain a Modrinth .mrpack file.");return;}
        String url=value(chosen,"url",""),filename=value(chosen,"filename","modpack.mrpack");
        if(url.isBlank()){error("Modrinth did not provide a modpack download URL.");return;}
        String release=value(version,"version_number","latest");
        status.setText("  Preparing modpack "+title+" "+release+"…");
        CompletableFuture.runAsync(()->{
            try{
                URI uri=URI.create(url);
                if(!"https".equalsIgnoreCase(uri.getScheme())||uri.getHost()==null)throw new IOException("Modpack download must use HTTPS.");
                Path cache=ROOT.resolve("cache").resolve("modpacks");Files.createDirectories(cache);
                Path archive=Files.createTempFile(cache,"astrax-",".mrpack");
                try{
                    HttpRequest request=HttpRequest.newBuilder(uri).timeout(Duration.ofMinutes(5)).header("User-Agent","OGBONEX/AstraX/0.1.0").GET().build();
                    downloadProject(request,archive,filename);
                    JsonObject manifest;
                    try(ZipFile zip=new ZipFile(archive.toFile())){
                        ZipEntry entry=zip.getEntry("modrinth.index.json");
                        if(entry==null||entry.getSize()>2_000_000)throw new IOException("Downloaded file is not a valid Modrinth modpack.");
                        try(var in=zip.getInputStream(entry)){manifest=JsonParser.parseReader(new java.io.InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();}
                    }
                    if(!"1".equals(value(manifest,"formatVersion","")))throw new IOException("Unsupported Modrinth modpack format.");
                    JsonObject deps=manifest.has("dependencies")?manifest.getAsJsonObject("dependencies"):new JsonObject();
                    String mc=value(deps,"minecraft","");
                    if(mc.isBlank()||!isMinecraft119OrNewer(mc))throw new IOException("This modpack does not specify a supported Minecraft Java version (1.19 or newer).");
                    String loader="Vanilla";
                    String loaderVersion="";
                    if(deps.has("fabric-loader")){loader="Fabric";loaderVersion=value(deps,"fabric-loader","");}
                    else if(deps.has("forge")){loader="Forge";loaderVersion=value(deps,"forge","");}
                    else if(deps.has("neoforge")){loader="NeoForge";loaderVersion=value(deps,"neoforge","");}
                    else if(deps.has("quilt-loader")){loader="Quilt";loaderVersion=value(deps,"quilt-loader","");}
                    final String packLoader=loader, packLoaderVersion=loaderVersion;
                    String suggested=value(manifest,"name",title)+" "+mc;
                    SwingUtilities.invokeAndWait(()->{
                        JTextField name=new JTextField(suggested,24);
                        JPanel prompt=new JPanel(new GridLayout(0,1,6,6));
                        prompt.add(new JLabel("New instance name"));prompt.add(name);
                        prompt.add(new JLabel("Minecraft "+mc+" • "+packLoader+" • "+release));
                        if(JOptionPane.showConfirmDialog(frame,prompt,"Install modpack as new instance",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
                        String instance=name.getText().trim(),safe=safeName(instance);
                        if(instance.isBlank()||safe.isBlank()||safe.equals(".")||safe.equals("..")){error("Enter a valid instance name.");return;}
                        Path root=ROOT.resolve("instances").resolve(safe).toAbsolutePath().normalize();
                        try{
                            if(Files.exists(root)){error("An instance with that name already exists.");return;}
                            Files.createDirectories(root.resolve("mods"));Files.createDirectories(root.resolve("resourcepacks"));
                            Files.createDirectories(root.resolve("config"));Files.createDirectories(root.resolve("shaderpacks"));
                            JsonObject metadata=new JsonObject();metadata.addProperty("name",instance);metadata.addProperty("gameVersion",mc);metadata.addProperty("loader",packLoader);metadata.addProperty("loaderVersion",packLoaderVersion);
                            Files.writeString(root.resolve("instance.json"),metadata.toString(),java.nio.charset.StandardCharsets.UTF_8);
                            selectedInstance=safe;
                            status.setText("  Importing "+title+" into new instance "+safe+"…");
                            CompletableFuture.runAsync(()->{
                                try{
                                    if(!"Vanilla".equals(packLoader))installModpackLoader(safe,mc,packLoader,packLoaderVersion);
                                    importMrpackArchive(archive,root);
                                    SwingUtilities.invokeLater(()->{status.setText("  Modpack installed: "+safe);feedback.notify("Modpack installed: "+safe);openPage("Instances");});
                                }catch(Exception ex){SwingUtilities.invokeLater(()->error("Modpack installation failed: "+ex.getMessage()));}
                                finally{try{Files.deleteIfExists(archive);}catch(IOException ignored){}}
                            });
                        }catch(Exception ex){error("Could not create modpack instance: "+ex.getMessage());}
                    });
                }catch(Exception ex){Files.deleteIfExists(archive);throw ex;}
            }catch(Exception ex){SwingUtilities.invokeLater(()->error("Modpack installation failed: "+ex.getMessage()));}
        });
    }

    private void installModpackLoader(String instance,String mcVersion,String loader,String loaderVersion) throws Exception {
        if("Fabric".equals(loader)){installFabricForModpack(instance,mcVersion,loaderVersion);return;}
        if(loaderVersion==null||loaderVersion.isBlank())throw new IOException("The modpack does not specify a "+loader+" loader version.");
        String installerUrl;
        List<String> args=new ArrayList<>();
        if("Forge".equals(loader)){
            installerUrl="https://maven.minecraftforge.net/net/minecraftforge/forge/"+mcVersion+"-"+loaderVersion+"/forge-"+mcVersion+"-"+loaderVersion+"-installer.jar";
            args.add("--installClient");
        }else if("NeoForge".equals(loader)){
            installerUrl="https://maven.neoforged.net/releases/net/neoforged/neoforge/"+loaderVersion+"/neoforge-"+loaderVersion+"-installer.jar";
            args.add("--installClient");
        }else if("Quilt".equals(loader)){
            HttpRequest metadataRequest=HttpRequest.newBuilder(URI.create("https://meta.quiltmc.org/v3/versions/installer")).timeout(Duration.ofSeconds(20)).GET().build();
            HttpResponse<String> metadataResponse=HTTP.send(metadataRequest,HttpResponse.BodyHandlers.ofString());
            if(metadataResponse.statusCode()!=200)throw new IOException("Could not retrieve Quilt installer metadata.");
            JsonArray installers=JsonParser.parseString(metadataResponse.body()).getAsJsonArray();
            if(installers.isEmpty())throw new IOException("No Quilt installer is currently available.");
            String installerVersion=value(installers.get(0).getAsJsonObject(),"version","");
            installerUrl="https://maven.quiltmc.org/repository/release/org/quiltmc/quilt-installer/"+installerVersion+"/quilt-installer-"+installerVersion+".jar";
            args.add("install");args.add("client");args.add(mcVersion);args.add(loaderVersion);
            args.add("--install-dir="+ROOT.resolve("instances").resolve(safeName(instance)).resolve("minecraft"));
        }else throw new IOException("Unsupported modpack loader: "+loader);
        Path installer=ROOT.resolve("cache").resolve("loaders").resolve(loader.toLowerCase(Locale.ROOT)+"-installer.jar");
        Files.createDirectories(installer.getParent());
        HttpResponse<Path> response=HTTP.send(HttpRequest.newBuilder(URI.create(installerUrl)).timeout(Duration.ofMinutes(3)).GET().build(),
                HttpResponse.BodyHandlers.ofFile(installer));
        if(response.statusCode()!=200)throw new IOException(loader+" installer download failed (HTTP "+response.statusCode()+").");
        Path gameDir=ROOT.resolve("instances").resolve(safeName(instance)).resolve("minecraft");
        Files.createDirectories(gameDir);
        if("Forge".equals(loader)||"NeoForge".equals(loader)){args.add(gameDir.toString());}
        String javaExe=PREFS.get("javaPath","").trim();
        if(javaExe.isBlank())javaExe="java";
        List<String> command=new ArrayList<>();command.add(javaExe);command.add("-Djava.awt.headless=true");command.add("-jar");command.add(installer.toString());command.addAll(args);
        Path log=gameDir.resolve("logs").resolve("astrax-loader-install.log");Files.createDirectories(log.getParent());
        Process process=new ProcessBuilder(command).directory(gameDir.toFile()).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        if(!process.waitFor(5,java.util.concurrent.TimeUnit.MINUTES)){process.destroyForcibly();throw new IOException(loader+" installer timed out. See "+log);}
        if(process.exitValue()!=0)throw new IOException(loader+" installer failed. See "+log);
    }

    private void installFabricForModpack(String instance,String mcVersion,String loaderVersion) throws Exception {
        HttpRequest req=HttpRequest.newBuilder(URI.create("https://meta.fabricmc.net/v2/versions/installer")).timeout(Duration.ofSeconds(20)).GET().build();
        HttpResponse<String> res=HTTP.send(req,HttpResponse.BodyHandlers.ofString());
        if(res.statusCode()!=200)throw new IOException("Could not retrieve Fabric installer metadata.");
        JsonArray installers=JsonParser.parseString(res.body()).getAsJsonArray();
        if(installers.isEmpty())throw new IOException("No Fabric installer is available.");
        String installerVersion=value(installers.get(0).getAsJsonObject(),"version","");
        String installerUrl="https://maven.fabricmc.net/net/fabricmc/fabric-installer/"+installerVersion+"/fabric-installer-"+installerVersion+".jar";
        Path installer=ROOT.resolve("cache").resolve("fabric-installer-"+installerVersion+".jar");Files.createDirectories(installer.getParent());
        HttpResponse<Path> downloaded=HTTP.send(HttpRequest.newBuilder(URI.create(installerUrl)).timeout(Duration.ofMinutes(2)).GET().build(),HttpResponse.BodyHandlers.ofFile(installer));
        if(downloaded.statusCode()!=200)throw new IOException("Fabric installer download failed.");
        Path gameDir=ROOT.resolve("instances").resolve(safeName(instance)).resolve("minecraft");Files.createDirectories(gameDir);
        String javaExe=PREFS.get("javaPath","").isBlank()?"java":PREFS.get("javaPath","");
        Path log=gameDir.resolve("logs").resolve("astrax-loader-install.log");Files.createDirectories(log.getParent());
        Process process=new ProcessBuilder(javaExe,"-Djava.awt.headless=true","-jar",installer.toString(),"client","-dir",gameDir.toString(),"-mcversion",mcVersion,"-loader",loaderVersion,"-noprofile")
                .directory(gameDir.toFile()).redirectErrorStream(true).redirectOutput(log.toFile()).start();
        if(!process.waitFor(5,java.util.concurrent.TimeUnit.MINUTES)){process.destroyForcibly();throw new IOException("Fabric installer timed out. See "+log);}
        if(process.exitValue()!=0)throw new IOException("Fabric installer failed. See "+log);
    }

    private void importMrpackArchive(Path archive,Path root) throws Exception {
        try(ZipFile zip=new ZipFile(archive.toFile())){
            ZipEntry manifestEntry=zip.getEntry("modrinth.index.json");
            if(manifestEntry==null||manifestEntry.getSize()>2_000_000)throw new IOException("Invalid Modrinth modpack manifest.");
            JsonObject manifest;
            try(var in=zip.getInputStream(manifestEntry)){manifest=JsonParser.parseReader(new java.io.InputStreamReader(in,java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();}
            if(!"1".equals(value(manifest,"formatVersion","")))throw new IOException("Unsupported Modrinth pack format.");
            JsonArray files=manifest.getAsJsonArray("files");
            if(files==null||files.size()>5000)throw new IOException("Modpack file list is invalid or too large.");
            int count=0,overrides=0;
            for(JsonElement item:files){
                JsonObject f=item.getAsJsonObject();String relative=value(f,"path","");
                Path target=root.resolve(relative).normalize();
                if(relative.isBlank()||relative.startsWith("/")||relative.contains("\\")||!target.startsWith(root))throw new IOException("Unsafe path in modpack manifest.");
                if(f.has("env")&&"unsupported".equals(value(f.getAsJsonObject("env"),"client","")))continue;
                JsonArray urls=f.getAsJsonArray("downloads");if(urls==null||urls.isEmpty())continue;
                URI uri=URI.create(urls.get(0).getAsString());
                if(!"https".equalsIgnoreCase(uri.getScheme())||uri.getHost()==null||!(uri.getHost().equals("cdn.modrinth.com")||uri.getHost().equals("modrinth.com")||uri.getHost().endsWith(".modrinth.com")))throw new IOException("Blocked external modpack download host.");
                HttpResponse<byte[]> response=HTTP.send(HttpRequest.newBuilder(uri).timeout(Duration.ofMinutes(3)).header("User-Agent","OGBONEX/AstraX/0.1.0").GET().build(),HttpResponse.BodyHandlers.ofByteArray());
                if(response.statusCode()!=200||response.body().length>100_000_000)throw new IOException("Modpack download failed or exceeded the 100 MB per-file limit.");
                if(f.has("hashes")&&f.getAsJsonObject("hashes").has("sha1")){
                    byte[] digest=MessageDigest.getInstance("SHA-1").digest(response.body());StringBuilder hex=new StringBuilder();
                    for(byte v:digest)hex.append(String.format("%02x",v));
                    if(!hex.toString().equalsIgnoreCase(f.getAsJsonObject("hashes").get("sha1").getAsString()))throw new IOException("A modpack file failed its SHA-1 check.");
                }
                Files.createDirectories(target.getParent());Files.write(target,response.body());count++;
            }
            var entries=zip.entries();
            while(entries.hasMoreElements()){
                ZipEntry entry=entries.nextElement();if(entry.isDirectory()||!entry.getName().startsWith("overrides/"))continue;
                String relative=entry.getName().substring("overrides/".length());Path target=root.resolve(relative).normalize();
                if(relative.isBlank()||relative.contains("\\")||!target.startsWith(root)||entry.getSize()>100_000_000)throw new IOException("Unsafe or oversized override file.");
                Files.createDirectories(target.getParent());
                try(var in=zip.getInputStream(entry)){byte[] bytes=in.readNBytes(100_000_001);if(bytes.length>100_000_000)throw new IOException("Override exceeds 100 MB.");Files.write(target,bytes);}
                overrides++;
            }
            int total=count,overrideCount=overrides;
            SwingUtilities.invokeLater(()->status.setText("  Modpack imported: "+total+" downloads and "+overrideCount+" overrides"));
        }
    }

    private String chooseProjectInstance(String title,String type) {
        List<String> instances=listInstances();
        if(instances.isEmpty()){error("Create a Minecraft instance first.");return null;}
        JComboBox<String> choices=new JComboBox<>(instances.toArray(String[]::new));
        choices.setSelectedItem(selectedInstance);
        JPanel prompt=new JPanel(new GridLayout(0,1,7,7));
        prompt.add(new JLabel("Add "+title+" to which Minecraft instance?"));
        prompt.add(choices);
        if(JOptionPane.showConfirmDialog(frame,prompt,"Choose instance",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return null;
        return String.valueOf(choices.getSelectedItem());
    }

    /** Stream downloads to a temporary file; publish progress on the Swing EDT. */
    private void downloadProject(HttpRequest request, Path output, String filename) throws Exception {
        long id = transferId.incrementAndGet();
        SwingUtilities.invokeLater(() -> {
            if (transferId.get() != id) return;
            transferProgress.setVisible(true);
            transferProgress.setIndeterminate(true);
            transferProgress.setValue(0);
            status.setText("  Downloading " + filename + "…");
        });
        Path temporary = Files.createTempFile(output.getParent(), ".overdrive-", ".part");
        try {
            HttpResponse<java.io.InputStream> response = HTTP.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (var input = response.body()) {
                if (response.statusCode() != 200) throw new IOException("Download failed with HTTP " + response.statusCode());
                long length = response.headers().firstValueAsLong("Content-Length").orElse(-1);
                long received = 0, lastUpdate = 0;
                byte[] buffer = new byte[16384];
                try (var out = Files.newOutputStream(temporary)) {
                    int count;
                    while ((count = input.read(buffer)) != -1) {
                        out.write(buffer, 0, count);
                        received += count;
                        long now = System.nanoTime();
                        if (now - lastUpdate >= 100_000_000L) {
                            int percent = length > 0 ? (int)Math.min(100, received * 100.0 / length) : 0;
                            SwingUtilities.invokeLater(() -> {
                                if (transferId.get() != id) return;
                                transferProgress.setIndeterminate(length <= 0);
                                transferProgress.setValue(percent);
                                status.setText("  Downloading " + filename + (length > 0 ? " · " + percent + "%" : "…"));
                            });
                            lastUpdate = now;
                        }
                    }
                }
                if (length >= 0 && received != length) throw new IOException("Incomplete download.");
            }
            Files.move(temporary, output, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temporary);
            SwingUtilities.invokeLater(() -> {
                if (transferId.get() == id) {
                    transferProgress.setIndeterminate(false);
                    transferProgress.setVisible(false);
                }
            });
        }
    }

    private void manageInstance(String instance) {
        Path folder=ROOT.resolve("instances").resolve(safeName(instance));
        JPanel panel=new JPanel(new GridLayout(0,1,8,8));panel.setBackground(BG);
        JButton mods=actionButton("Open mods folder"), packs=actionButton("Open resource packs folder"), shaders=actionButton("Open shader packs folder");
        JButton duplicate=actionButton("Duplicate instance…"), importFile=actionButton("Import local content…"), importPack=actionButton("Import .mrpack modpack…"), importBackup=actionButton("Import backup as new instance…"), installFabric=actionButton("Install Fabric"), installGame=actionButton("Install / repair game files"), exportBackup=actionButton("Export instance backup…"), launch=actionButton("Launch"), delete=actionButton("Delete instance");
        duplicate.addActionListener(e->duplicateInstance(instance));
        mods.addActionListener(e->openPath(folder.resolve("mods")));
        packs.addActionListener(e->openPath(folder.resolve("resourcepacks")));
        shaders.addActionListener(e->openPath(folder.resolve("shaderpacks")));
        importFile.addActionListener(e->importIntoInstance(instance));
        importPack.addActionListener(e->importMrpack(instance));
        importBackup.addActionListener(e->importInstanceBackup());
        installFabric.addActionListener(e->installFabric(instance));
        installGame.addActionListener(e->{((Window)SwingUtilities.getWindowAncestor(panel)).dispose();installInstanceFiles(instance);});
        exportBackup.addActionListener(e->exportInstanceBackup(instance));
        launch.addActionListener(e->{ ((Window)SwingUtilities.getWindowAncestor(panel)).dispose(); launchInstance(instance); });
        delete.addActionListener(e->{if(instance.equals("Default")){error("The Default instance cannot be deleted.");return;}
            if(JOptionPane.showConfirmDialog(frame,"Delete instance '"+instance+"' and its files?","Confirm deletion",JOptionPane.YES_NO_OPTION)==JOptionPane.YES_OPTION){
                try{deleteTree(folder);if(selectedInstance.equals(instance))selectedInstance="Default";openPage("Instances");}catch(IOException ex){error("Could not delete instance: "+ex.getMessage());}
            }});
        for(JButton b:List.of(duplicate,mods,packs,shaders,importFile,importPack,importBackup,installFabric,installGame,exportBackup,launch,delete))panel.add(b);
        JOptionPane.showMessageDialog(frame,panel,"Manage "+instance,JOptionPane.PLAIN_MESSAGE);
    }
    private void installInstanceFiles(String instance) {
        Path folder=ROOT.resolve("instances").resolve(safeName(instance));
        String version=instanceVersion(instance);
        String javaExe=PREFS.get("javaPath","").trim();
        int memory=PREFS.getInt("memoryGb",4);
        JDialog dialog=new JDialog(frame,"Installing Minecraft",false);
        JPanel panel=new JPanel(new BorderLayout(10,12));panel.setBackground(PANEL);
        panel.setBorder(new EmptyBorder(22,24,22,24));
        JLabel message=label("Preparing Minecraft files…",14,TEXT);
        JProgressBar bar=new JProgressBar();bar.setIndeterminate(true);bar.setForeground(GREEN);bar.setStringPainted(true);bar.setString("Preparing…");
        panel.add(message,BorderLayout.NORTH);panel.add(bar,BorderLayout.CENTER);
        dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        dialog.setContentPane(panel);dialog.setSize(430,115);dialog.setLocationRelativeTo(frame);dialog.setVisible(true);
        CompletableFuture.runAsync(()->{
            try{
                MinecraftLaunch.install(version,folder.resolve("minecraft").toAbsolutePath(),
                    Path.of(PREFS.get("gameDirectory",ROOT.resolve("game").toString())).toAbsolutePath(),
                    javaExe,memory,PREFS.get("jvmArgs",""),
                    text->SwingUtilities.invokeLater(()->{message.setText(text);status.setText("  "+text);java.util.regex.Matcher m=Pattern.compile("(\\d+)%").matcher(text);if(m.find()){bar.setIndeterminate(false);bar.setValue(Integer.parseInt(m.group(1)));bar.setString(text);}else bar.setString(text);}));
                SwingUtilities.invokeLater(()->{dialog.dispose();status.setText("  Minecraft files installed for "+instance);feedback.notify("Game files installed");});
            }catch(Exception ex){SwingUtilities.invokeLater(()->{dialog.dispose();error("Could not install Minecraft files: "+ex.getMessage());});}
        });
    }

    private void launchInstance(String instance) {
        Path folder=ROOT.resolve("instances").resolve(safeName(instance));
        JDialog dialog=new JDialog(frame,"Starting Minecraft",false);
        JPanel panel=new JPanel(new BorderLayout(10,12));panel.setBackground(PANEL);
        panel.setBorder(new EmptyBorder(22,24,22,24));
        JLabel message=label("Preparing Minecraft…",14,TEXT);
        JProgressBar bar=new JProgressBar();bar.setIndeterminate(true);bar.setForeground(GREEN);bar.setStringPainted(true);bar.setString("Preparing…");
        panel.add(message,BorderLayout.NORTH);panel.add(bar,BorderLayout.CENTER);
        dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        dialog.setContentPane(panel);dialog.setSize(390,110);dialog.setLocationRelativeTo(frame);dialog.setVisible(true);
        String version=instanceVersion(instance);
        String javaExe=PREFS.get("javaPath","").trim();
        final String executable=javaExe;
        int memory=PREFS.getInt("memoryGb",4);
        CompletableFuture.runAsync(()->{
            try{
                var account=MicrosoftAuth.refreshForLaunch(text->SwingUtilities.invokeLater(()->{message.setText(text);bar.setIndeterminate(false);bar.setString(text);status.setText("  "+text);}));
                String token=MicrosoftAuth.accessTokenForLaunch();
                if(account==null||token==null)throw new IllegalStateException("Sign in under Accounts before launching Minecraft.");
                Process game=MinecraftLaunch.launch(version,folder.resolve("minecraft").toAbsolutePath(),
                    Path.of(PREFS.get("gameDirectory",ROOT.resolve("game").toString())).toAbsolutePath(),executable,memory,PREFS.get("jvmArgs",""),account.username(),account.uuid(),token,
                    text->SwingUtilities.invokeLater(()->{message.setText(text);status.setText("  "+text);java.util.regex.Matcher m=Pattern.compile("(\\d+)%").matcher(text);if(m.find()){bar.setIndeterminate(false);bar.setValue(Integer.parseInt(m.group(1)));bar.setString(text);}else{bar.setString(text);}}));
                SwingUtilities.invokeLater(()->{
                    dialog.dispose();status.setText("  Minecraft started");feedback.notify("Minecraft started");
                    if(PREFS.getBoolean("closeAfterLaunch",false))frame.dispose();
                });
                int exit=game.waitFor();
                SwingUtilities.invokeLater(()->{
                    status.setText("  Minecraft exited ("+exit+")");
                    if(exit!=0&&frame.isDisplayable())error("Minecraft exited with code "+exit+". See "+folder.resolve("minecraft/logs/overdrive-launch.log"));
                });
            }catch(Exception ex){Path report=folder.resolve("minecraft/logs/astrax-launch-error.txt");try{Files.createDirectories(report.getParent());try(var writer=Files.newBufferedWriter(report,java.nio.charset.StandardCharsets.UTF_8)){writer.write("AstraX launch failure\\nInstance: "+instance+"\\nMinecraft version: "+version+"\\nJava: "+executable+"\\nTime: "+java.time.Instant.now()+"\\n\\n");ex.printStackTrace(new java.io.PrintWriter(writer));}}catch(IOException ignored){}SwingUtilities.invokeLater(()->{dialog.dispose();error("Could not launch Minecraft: "+ex.getMessage()+"\\n\\nA diagnostic report was saved to:\\n"+report);});}
        });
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
                    status.setText("  Instance duplicated: " + folderName); feedback.notify("Instance duplicated: " + folderName);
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
        chooser.setDialogTitle("Choose an AstraX instance backup");
        chooser.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("AstraX ZIP backup (*.zip)", "zip"));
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
                    throw new IOException("This ZIP is not a valid AstraX instance backup.");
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
        if (mcVersion == null || !mcVersion.matches("^[0-9]+\\.[0-9]+(?:\\.[0-9]+)?(?:[-+][A-Za-z0-9._-]+)?$") || !isMinecraft119OrNewer(mcVersion)) { error("AstraX supports Fabric installation for Minecraft 1.19 and newer releases. Check the selected version."); return; }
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
                    HttpRequest request=HttpRequest.newBuilder(uri).timeout(Duration.ofMinutes(3)).header("User-Agent","OGBONEX/AstraX/0.1.0").GET().build();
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

    private void buildHome(JPanel body) {
        List<String> instances = listInstances();
        if (!instances.contains(selectedInstance)) selectedInstance = instances.get(0);

        JPanel dashboard = new JPanel();
        dashboard.setOpaque(false);
        dashboard.setLayout(new BoxLayout(dashboard, BoxLayout.Y_AXIS));

        JPanel hero = new JPanel(new BorderLayout(18, 8));
        hero.setBackground(PANEL);
        hero.setBorder(new CompoundBorder(LauncherUi.roundedBorder(BORDER, 18), new EmptyBorder(22, 22, 22, 22)));
        JPanel intro = new JPanel();
        intro.setOpaque(false);
        intro.setLayout(new BoxLayout(intro, BoxLayout.Y_AXIS));
        intro.add(label("Ready to play?", 22, TEXT));
        intro.add(Box.createVerticalStrut(7));
        intro.add(label("Your selected Minecraft instance", 12, MUTED));
        intro.add(Box.createVerticalStrut(10));
        intro.add(label(selectedInstance, 17, TEXT));
        intro.add(Box.createVerticalStrut(5));
        intro.add(label("Minecraft " + instanceVersion(selectedInstance) + "  ·  " + instanceLoader(selectedInstance), 12, MUTED));
        hero.add(intro, BorderLayout.CENTER);

        JPanel actions = new JPanel();
        actions.setOpaque(false);
        actions.setLayout(new BoxLayout(actions, BoxLayout.Y_AXIS));
        JButton play = LauncherUi.button("▶  Play", GREEN, Color.WHITE);
        play.setPreferredSize(new Dimension(150, 42));
        play.setMaximumSize(new Dimension(150, 42));
        play.addActionListener(e -> launchInstance(selectedInstance));
        JButton choose = actionButton("Manage instances");
        choose.setMaximumSize(new Dimension(150, 38));
        choose.addActionListener(e -> openPage("Instances"));
        actions.add(play);
        actions.add(Box.createVerticalStrut(8));
        actions.add(choose);
        hero.add(actions, BorderLayout.EAST);
        hero.setMaximumSize(new Dimension(Integer.MAX_VALUE, 180));
        dashboard.add(hero);
        dashboard.add(Box.createVerticalStrut(14));

        JPanel shortcuts = new JPanel(new GridLayout(1, 3, 12, 0));
        shortcuts.setOpaque(false);
        shortcuts.add(homeShortcut("Create instance", "Set up a fresh Vanilla or Fabric installation.", "Create"));
        shortcuts.add(homeShortcut("Explore content", "Find mods, modpacks, shaders and more.", "Discover"));
        shortcuts.add(homeShortcut("My library", "Open projects you have saved.", "My Library"));
        shortcuts.setMaximumSize(new Dimension(Integer.MAX_VALUE, 145));
        dashboard.add(shortcuts);
        dashboard.add(Box.createVerticalStrut(14));

        MicrosoftAuth.MinecraftAccount account = MicrosoftAuth.currentAccount();
        String accountText = account == null
                ? "Minecraft account: Not signed in. Sign in to play online and launch your owned game."
                : "Minecraft account: Signed in as " + account.username() + ".";
        dashboard.add(simpleCard("Account status", accountText));
        dashboard.add(Box.createVerticalStrut(10));
        dashboard.add(simpleCard("AstraX", "Manage instances, install community content, and keep each Minecraft setup separate."));
        JScrollPane scroll = new JScrollPane(dashboard);
        scroll.setBorder(null);
        scroll.getViewport().setBackground(BG);
        scroll.setBackground(BG);
        body.add(scroll, BorderLayout.CENTER);
    }

    private JPanel homeShortcut(String title, String description, String destination) {
        JPanel card = new JPanel();
        card.setBackground(PANEL);
        card.setBorder(new CompoundBorder(LauncherUi.roundedBorder(BORDER, 14), new EmptyBorder(14, 14, 14, 14)));
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.add(label(title, 14, TEXT));
        card.add(Box.createVerticalStrut(7));
        card.add(label("<html><div style='width:180px'>" + description + "</div></html>", 11, MUTED));
        card.add(Box.createVerticalGlue());
        JButton open = actionButton("Open");
        open.setAlignmentX(Component.LEFT_ALIGNMENT);
        open.addActionListener(e -> openPage(destination));
        card.add(Box.createVerticalStrut(8));
        card.add(open);
        return card;
    }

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
            JPanel identity = new JPanel(new BorderLayout(13, 0));
            identity.setOpaque(false);
            JLabel texture = new JLabel(instanceTextureIcon(instance));
            texture.setPreferredSize(new Dimension(52, 52));
            identity.add(texture, BorderLayout.WEST);
            JPanel details = new JPanel();
            details.setOpaque(false);
            details.setLayout(new BoxLayout(details, BoxLayout.Y_AXIS));
            details.add(label(instance, 15, TEXT));
            details.add(Box.createVerticalStrut(6));
            details.add(label("Minecraft " + instanceVersion(instance), 11, MUTED));
            identity.add(details, BorderLayout.CENTER);
            row.add(identity, BorderLayout.CENTER);
            JButton select = actionButton(instance.equals(selectedInstance) ? "Selected" : "Select");
            select.addActionListener(e -> { selectedInstance = instance; status.setText("  Active instance: " + instance); feedback.notify("Selected "+instance); openPage("Instances"); });
            JButton manage=actionButton("Manage"); manage.addActionListener(e->manageInstance(instance));
            JPanel controls=new JPanel(new FlowLayout(FlowLayout.RIGHT,6,0));controls.setOpaque(false);controls.add(select);controls.add(manage);
            row.add(controls,BorderLayout.EAST);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 62));
            list.add(row); list.add(Box.createVerticalStrut(8));
        }
        body.add(list, BorderLayout.CENTER);
    }

    /**
     * Uses the real vanilla block texture shipped by Mojang in the downloaded
     * Minecraft asset index. No generated artwork or approximated pixel art.
     * Nearest-neighbour scaling preserves the original pixel edges.
     */
    private ImageIcon instanceTextureIcon(String instance) {
        String[] candidates = {
                "minecraft/textures/block/grass_block_top.png",
                "minecraft/textures/block/grass_block_side.png",
                "minecraft/textures/block/dirt.png"
        };
        try {
            Path indexes = ROOT.resolve("game/assets/indexes");
            if (Files.isDirectory(indexes)) {
                try (var files = Files.list(indexes)) {
                    for (Path indexFile : files.filter(p -> p.getFileName().toString().endsWith(".json"))
                            .sorted(Comparator.comparingLong((Path p) -> p.toFile().lastModified()).reversed()).toList()) {
                        JsonObject objects = JsonParser.parseString(Files.readString(indexFile))
                                .getAsJsonObject().getAsJsonObject("objects");
                        if (objects == null) continue;
                        for (String asset : candidates) {
                            if (!objects.has(asset)) continue;
                            String hash = value(objects.getAsJsonObject(asset), "hash", "");
                            if (!hash.matches("[a-f0-9]{40}")) continue;
                            Path textureFile = indexes.getParent().resolve("objects")
                                    .resolve(hash.substring(0, 2)).resolve(hash);
                            if (!Files.isRegularFile(textureFile)) continue;
                            java.awt.image.BufferedImage source = javax.imageio.ImageIO.read(textureFile.toFile());
                            if (source == null) continue;
                            java.awt.image.BufferedImage scaled = new java.awt.image.BufferedImage(
                                    48, 48, java.awt.image.BufferedImage.TYPE_INT_ARGB);
                            Graphics2D graphics = scaled.createGraphics();
                            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                                    RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                            graphics.drawImage(source, 0, 0, 48, 48, null);
                            graphics.dispose();
                            return new ImageIcon(scaled);
                        }
                    }
                }
            }
        } catch (Exception ignored) {
            // Missing optional artwork must never prevent the instance list from opening.
        }
        return new ImageIcon(new java.awt.image.BufferedImage(48, 48,
                java.awt.image.BufferedImage.TYPE_INT_ARGB));
    }

    private void buildCreatePage(JPanel body) {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(new EmptyBorder(8, 4, 8, 4));
        JLabel heading = label("Create a new instance", 20, TEXT);
        heading.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(heading);
        panel.add(Box.createVerticalStrut(8));
        JLabel description = label("Choose a Minecraft version and a supported installation type.", 12, MUTED);
        description.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(description);
        panel.add(Box.createVerticalStrut(22));
        JPanel card = new JPanel(new BorderLayout(14, 10));
        card.setBackground(PANEL);
        card.setBorder(new CompoundBorder(LauncherUi.roundedBorder(BORDER, 14), new EmptyBorder(22, 22, 22, 22)));
        JLabel title = label("New Minecraft instance", 16, TEXT);
        card.add(title, BorderLayout.NORTH);
        JLabel detail = label("AstraX will create an isolated game folder for this instance.", 12, MUTED);
        card.add(detail, BorderLayout.CENTER);
        JButton create = actionButton("＋  Configure instance");
        create.addActionListener(e -> createInstance());
        card.add(create, BorderLayout.EAST);
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 104));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(card);
        body.add(panel, BorderLayout.CENTER);
    }

    private void createInstance() {
        JTextField name = new JTextField("My instance", 18);
        JComboBox<String> loader = new JComboBox<>(new String[]{"Vanilla", "Fabric"});
        JComboBox<String> versions = new JComboBox<>(new String[]{PREFS.get("defaultVersion", "1.20.1")});
        versions.setEditable(true);
        JLabel loading = label("Loading official Minecraft versions…", 11, MUTED);
        JButton reload = actionButton("Refresh versions");
        JPanel form = new JPanel(new GridLayout(0,1,7,7));
        form.add(new JLabel("Instance name")); form.add(name);
        form.add(new JLabel("Mod loader")); form.add(loader);
        form.add(new JLabel("Minecraft Java version (official releases)")); form.add(versions);
        form.add(loading); form.add(reload);
        reload.addActionListener(e -> {
            reload.setEnabled(false); loading.setText("Loading version manifest…");
            CompletableFuture.runAsync(() -> {
                try {
                    HttpRequest req=HttpRequest.newBuilder(URI.create("https://piston-meta.mojang.com/mc/game/version_manifest_v2.json")).timeout(Duration.ofSeconds(20)).GET().build();
                    HttpResponse<String> res=HTTP.send(req,HttpResponse.BodyHandlers.ofString());
                    if(res.statusCode()!=200)throw new IOException("Mojang version manifest returned HTTP "+res.statusCode());
                    JsonArray list=JsonParser.parseString(res.body()).getAsJsonObject().getAsJsonArray("versions");
                    List<String> ids=new ArrayList<>();for(var item:list){JsonObject entry=item.getAsJsonObject();String id=value(entry,"id","");if("release".equals(value(entry,"type",""))&&isMinecraft119OrNewer(id))ids.add(id);}
                    SwingUtilities.invokeLater(()->{Object current=versions.getSelectedItem();versions.removeAllItems();for(String id:ids)versions.addItem(id);if(current!=null)versions.setSelectedItem(current);loading.setText("Loaded "+ids.size()+" official Minecraft releases.");reload.setEnabled(true);});
                } catch(Exception ex){SwingUtilities.invokeLater(()->{loading.setText("Could not load versions: "+ex.getMessage());reload.setEnabled(true);});}
            });
        });
        reload.doClick();
        if(JOptionPane.showConfirmDialog(frame,form,"Create Minecraft instance",JOptionPane.OK_CANCEL_OPTION)!=JOptionPane.OK_OPTION)return;
        String instanceName=name.getText().trim(), version=String.valueOf(versions.getEditor().getItem()).trim();
        if(instanceName.isBlank()||version.isBlank()){error("Enter an instance name and Minecraft version.");return;}
        if(!isMinecraft119OrNewer(version)){error("Choose an official Minecraft Java release from 1.19 or newer.");return;}
        try {
            Path folder=ROOT.resolve("instances").resolve(safeName(instanceName));
            Files.createDirectories(folder.resolve("mods"));Files.createDirectories(folder.resolve("resourcepacks"));Files.createDirectories(folder.resolve("config"));
            JsonObject metadata=new JsonObject();metadata.addProperty("name",instanceName);metadata.addProperty("gameVersion",version);String selectedLoader = String.valueOf(loader.getSelectedItem());
            metadata.addProperty("loader", selectedLoader);
            Files.writeString(folder.resolve("instance.json"),metadata.toString());
            selectedInstance=folder.getFileName().toString();PREFS.put("defaultVersion",version);
            status.setText("  Created "+selectedInstance+" for Minecraft "+version+" ("+selectedLoader+")");
            feedback.notify("Instance created: "+selectedInstance);
            openPage("Instances");
            if ("Fabric".equals(selectedLoader)) installFabric(selectedInstance);
        } catch(IOException ex){error("Could not create instance: "+ex.getMessage());}
    }

    private String instanceVersion(String instance) {
        Path metadata=ROOT.resolve("instances").resolve(safeName(instance)).resolve("instance.json");
        try { if(Files.isRegularFile(metadata)) return value(JsonParser.parseString(Files.readString(metadata)).getAsJsonObject(),"gameVersion","1.20.1"); }
        catch(Exception ignored) {}
        return PREFS.get("defaultVersion","1.20.1");
    }

    private String instanceLoader(String instance) {
        Path metadata=ROOT.resolve("instances").resolve(safeName(instance)).resolve("instance.json");
        try { if(Files.isRegularFile(metadata)) return value(JsonParser.parseString(Files.readString(metadata)).getAsJsonObject(),"loader","Vanilla"); }
        catch(Exception ignored) {}
        return "Vanilla";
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
        feedback.notify(all.has(id)?"Saved "+title+" to library":"Removed "+title+" from library");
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
        body.add(new LauncherSettingsPanel(() -> { LauncherUi.applyTheme(frame, PREFS.get("theme", "Dark")); openPage("Settings"); }), BorderLayout.CENTER);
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
        LauncherUi.animateCombo(combo, BORDER, GREEN);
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
        JOptionPane.showMessageDialog(frame, message, "AstraX", JOptionPane.ERROR_MESSAGE);
    }
}
