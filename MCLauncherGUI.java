import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** MCLauncher desktop UI. Uses only Java SE APIs; no third-party libraries. */
public final class MCLauncherGUI extends JFrame {
    private static final String MC_VERSION = "1.21.1";
    private static final String NEOFORGE_VERSION = "21.1.234";
    private static final String INSTALLER_URL = "https://maven.neoforged.net/releases/net/neoforged/neoforge/" + NEOFORGE_VERSION + "/neoforge-" + NEOFORGE_VERSION + "-installer.jar";
    private static final Color BG = new Color(244, 245, 247), WHITE = Color.WHITE, INK = new Color(32, 36, 43);
    private static final Color MUTED = new Color(115, 123, 135), ACCENT = new Color(88, 101, 242), LINE = new Color(228, 231, 236);
    private final Path baseDir;
    private final Path instanceDir;
    private final Path storeFile;
    private final List<Instance> instances = new ArrayList<>();
    private final DefaultTableModel model = new DefaultTableModel(new Object[]{"NOME", "MINECRAFT", "LOADER", "CARTELLA"}, 0) {
        @Override public boolean isCellEditable(int row, int column) { return false; }
    };
    private final JTable table = new JTable(model);
    private final JLabel status = new JLabel("Pronto");
    private final JProgressBar progress = new JProgressBar();
    private final JTextArea log = new JTextArea(5, 50);
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "mclauncher-worker"); t.setDaemon(true); return t;
    });

    private record Instance(String id, String name, String version, String loader, Path path) { }

    private MCLauncherGUI(Path base) {
        super("MCLauncher");
        baseDir = base.toAbsolutePath().normalize();
        instanceDir = baseDir.resolve("Minecraft").resolve("gui-instances");
        storeFile = instanceDir.resolve("instances.properties");
        loadInstances();
        buildUi();
        refresh();
    }

    private void buildUi() {
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(780, 510)); setSize(900, 600); setLocationRelativeTo(null);
        getContentPane().setBackground(BG); setLayout(new BorderLayout(0, 0));
        JPanel header = new JPanel(new BorderLayout()); header.setBackground(BG); header.setBorder(new EmptyBorder(22, 28, 12, 28));
        JLabel title = new JLabel("MCLauncher"); title.setFont(new Font("SansSerif", Font.BOLD, 24)); title.setForeground(INK);
        JLabel subtitle = new JLabel("  GESTIONE ISTANZE"); subtitle.setFont(new Font("SansSerif", Font.BOLD, 10)); subtitle.setForeground(MUTED);
        JPanel names = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 8)); names.setOpaque(false); names.add(title); names.add(subtitle);
        status.setForeground(MUTED); status.setFont(new Font("SansSerif", Font.PLAIN, 12)); header.add(names, BorderLayout.WEST); header.add(status, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        JPanel card = new JPanel(new BorderLayout(0, 12)); card.setBackground(WHITE); card.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(LINE), new EmptyBorder(18, 18, 16, 18)));
        JPanel cardHead = new JPanel(new BorderLayout()); cardHead.setOpaque(false);
        JLabel heading = new JLabel("Le tue istanze"); heading.setFont(new Font("SansSerif", Font.BOLD, 16)); heading.setForeground(INK);
        JLabel hint = new JLabel("Ogni profilo mantiene la propria cartella di gioco, mondi e mod."); hint.setFont(new Font("SansSerif", Font.PLAIN, 12)); hint.setForeground(MUTED);
        JPanel text = new JPanel(new GridLayout(2, 1, 0, 4)); text.setOpaque(false); text.add(heading); text.add(hint); cardHead.add(text, BorderLayout.WEST);
        card.add(cardHead, BorderLayout.NORTH);

        table.setRowHeight(38); table.setFont(new Font("SansSerif", Font.PLAIN, 12)); table.setForeground(INK); table.setBackground(WHITE);
        table.setSelectionBackground(new Color(232, 234, 255)); table.setSelectionForeground(INK); table.setShowGrid(false); table.setIntercellSpacing(new Dimension(0, 1));
        table.getTableHeader().setFont(new Font("SansSerif", Font.BOLD, 10)); table.getTableHeader().setForeground(MUTED); table.getTableHeader().setBackground(BG); table.getTableHeader().setReorderingAllowed(false);
        table.getColumnModel().getColumn(0).setPreferredWidth(150); table.getColumnModel().getColumn(1).setPreferredWidth(110); table.getColumnModel().getColumn(2).setPreferredWidth(110); table.getColumnModel().getColumn(3).setPreferredWidth(420);
        JScrollPane scroll = new JScrollPane(table); scroll.setBorder(BorderFactory.createLineBorder(LINE)); scroll.getViewport().setBackground(WHITE); card.add(scroll, BorderLayout.CENTER);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0)); actions.setOpaque(false);
        JButton add = button("+  Nuova istanza", true); add.addActionListener(e -> createInstance()); actions.add(add);
        JButton install = button("Installa NeoForge + Superb Warfare", false); install.addActionListener(e -> installNeoForge()); actions.add(install);
        JButton open = button("Apri cartella", false); open.addActionListener(e -> openFolder()); actions.add(open);
        JButton remove = button("Rimuovi", false); remove.addActionListener(e -> removeInstance()); actions.add(remove);
        card.add(actions, BorderLayout.SOUTH);
        JPanel center = new JPanel(new BorderLayout()); center.setOpaque(false); center.setBorder(new EmptyBorder(4, 28, 12, 28)); center.add(card, BorderLayout.CENTER); add(center, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout(0, 8)); bottom.setOpaque(false); bottom.setBorder(new EmptyBorder(0, 28, 18, 28));
        JPanel info = new JPanel(new BorderLayout()); info.setOpaque(false); JLabel version = new JLabel("NeoForge " + NEOFORGE_VERSION + " · Minecraft " + MC_VERSION + " · JDK standard, nessuna libreria esterna"); version.setForeground(MUTED); version.setFont(new Font("SansSerif", Font.PLAIN, 11));
        progress.setIndeterminate(true); progress.setPreferredSize(new Dimension(125, 6)); progress.setVisible(false); info.add(version, BorderLayout.WEST); info.add(progress, BorderLayout.EAST); bottom.add(info, BorderLayout.NORTH);
        log.setEditable(false); log.setLineWrap(true); log.setWrapStyleWord(true); log.setBackground(new Color(32, 36, 43)); log.setForeground(new Color(230, 233, 239)); log.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 11)); log.setBorder(new EmptyBorder(8, 10, 8, 10));
        JScrollPane logScroll = new JScrollPane(log); logScroll.setBorder(null); logScroll.setPreferredSize(new Dimension(100, 88)); bottom.add(logScroll, BorderLayout.CENTER); add(bottom, BorderLayout.SOUTH);
    }

    private JButton button(String text, boolean primary) {
        JButton b = new JButton(text); b.setFocusPainted(false); b.setBorder(new EmptyBorder(9, 14, 9, 14)); b.setFont(new Font("SansSerif", Font.BOLD, 11));
        b.setBackground(primary ? ACCENT : new Color(240, 241, 244)); b.setForeground(primary ? Color.WHITE : INK); b.setOpaque(true); b.setBorderPainted(false); return b;
    }

    private void loadInstances() {
        if (!Files.isRegularFile(storeFile)) return;
        Properties p = new Properties();
        try (InputStream in = Files.newInputStream(storeFile)) {
            p.load(in); int count = Integer.parseInt(p.getProperty("count", "0"));
            for (int i = 0; i < count; i++) {
                String id = p.getProperty(i + ".id"); if (id == null) continue;
                instances.add(new Instance(id, p.getProperty(i + ".name", id), p.getProperty(i + ".version", MC_VERSION),
                    p.getProperty(i + ".loader", "Vanilla"), Path.of(p.getProperty(i + ".path", instanceDir.resolve(id).toString()))));
            }
        } catch (Exception ex) { logLine("Impossibile leggere l'elenco istanze: " + ex.getMessage()); }
    }

    private void saveInstances() throws IOException {
        Files.createDirectories(instanceDir); Properties p = new Properties(); p.setProperty("count", Integer.toString(instances.size()));
        for (int i = 0; i < instances.size(); i++) {
            Instance x = instances.get(i); p.setProperty(i + ".id", x.id()); p.setProperty(i + ".name", x.name()); p.setProperty(i + ".version", x.version());
            p.setProperty(i + ".loader", x.loader()); p.setProperty(i + ".path", x.path().toString());
        }
        try (OutputStream out = Files.newOutputStream(storeFile)) { p.store(out, "MCLauncher instances"); }
    }

    private void refresh() {
        model.setRowCount(0);
        for (Instance x : instances) model.addRow(new Object[]{x.name(), x.version(), x.loader(), x.path()});
        if (!instances.isEmpty() && table.getSelectedRow() < 0) table.setRowSelectionInterval(0, 0);
    }

    private int selectedIndex() { return table.getSelectedRow(); }
    private Instance selectedInstance() { int i = selectedIndex(); return i < 0 || i >= instances.size() ? null : instances.get(i); }

    private void createInstance() {
        String name = JOptionPane.showInputDialog(this, "Nome dell'istanza:", "Nuova istanza", JOptionPane.PLAIN_MESSAGE);
        if (name == null || name.isBlank()) return;
        name = name.trim(); String id = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_-]+", "-").replaceAll("^-|-$", ""); if (id.isBlank()) id = "istanza";
        final String finalId = id;
        if (instances.stream().anyMatch(x -> x.id().equals(finalId))) { JOptionPane.showMessageDialog(this, "Esiste già un'istanza con quel nome.", "Nome già usato", JOptionPane.WARNING_MESSAGE); return; }
        try {
            Path path = instanceDir.resolve(id).toAbsolutePath().normalize(); Files.createDirectories(path);
            instances.add(new Instance(id, name, MC_VERSION, "Vanilla", path)); saveInstances(); refresh(); table.setRowSelectionInterval(instances.size()-1, instances.size()-1); logLine("Creata istanza " + name + " in " + path);
        } catch (IOException ex) { showError("Non riesco a creare l'istanza", ex); }
    }

    private void removeInstance() {
        int i = selectedIndex(); if (i < 0) return; Instance x = instances.get(i);
        int result = JOptionPane.showConfirmDialog(this, "Rimuovere '" + x.name() + "' dall'elenco? I file non verranno cancellati.", "Rimuovi istanza", JOptionPane.YES_NO_OPTION);
        if (result != JOptionPane.YES_OPTION) return;
        instances.remove(i); try { saveInstances(); refresh(); } catch (IOException ex) { showError("Non riesco a salvare l'elenco", ex); }
    }

    private void openFolder() {
        Instance x = selectedInstance(); if (x == null) { info("Seleziona prima un'istanza."); return; }
        try { Desktop.getDesktop().open(x.path().toFile()); } catch (Exception ex) { showError("Non riesco ad aprire la cartella", ex); }
    }

    private void installNeoForge() {
        Instance x = selectedInstance(); if (x == null) { info("Crea o seleziona prima un'istanza."); return; }
        String runtime = System.getProperty("java.specification.version", "sconosciuta");
        String runtimeNote = "21".equals(runtime) ? "" : "\n\nAvviso: questa app sta usando Java " + runtime + "; per Minecraft 1.21.1 la versione verificata è Java 21, quindi con questo runtime il gioco potrebbe non avviarsi correttamente.";
        int answer = JOptionPane.showConfirmDialog(this, "Installerò Minecraft " + MC_VERSION + " con NeoForge " + NEOFORGE_VERSION + " e il modpack Superb Warfare Expanded compatibile (con addon) in:\n" + x.path() + "\n\nServono Internet e spazio per scaricare NeoForge, il client Minecraft dai servizi ufficiali e i file mod da Modrinth. Il modpack corrente può essere una beta; i file del gioco non sono inclusi nel JAR." + runtimeNote, "Installazione NeoForge + modpack", JOptionPane.OK_CANCEL_OPTION);
        if (answer != JOptionPane.OK_OPTION) return;
        busy(true, "Installazione NeoForge in corso…");
        worker.submit(() -> {
            try {
                Path installer = baseDir.resolve("downloads").resolve("neoforge-" + NEOFORGE_VERSION + "-installer.jar");
                Files.createDirectories(installer.getParent());
                if (!isValidInstaller(installer)) {
                    Files.deleteIfExists(installer);
                    if (!extractBundledInstaller(installer)) downloadInstaller(installer);
                }
                Files.createDirectories(x.path());
                Path profiles = x.path().resolve("launcher_profiles.json");
                if (!Files.exists(profiles)) {
                    Files.writeString(profiles, "{\"profiles\":{},\"settings\":{},\"version\":3}\n");
                }
                logLine("Esecuzione installer NeoForge ufficiale in " + x.path());
                String java = Path.of(System.getProperty("java.home"), "bin", isWindows() ? "java.exe" : "java").toString();
                int code = -1;
                for (int attempt = 1; attempt <= 2; attempt++) {
                    if (attempt > 1) logLine("Nuovo tentativo dell'installer NeoForge dopo un errore temporaneo di rete…");
                    Process process = new ProcessBuilder(java, "-jar", installer.toString(), "--installClient", x.path().toString())
                        .directory(x.path().toFile()).redirectErrorStream(true).start();
                    try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                        String line; while ((line = reader.readLine()) != null) logLine(line);
                    }
                    code = process.waitFor();
                    if (code == 0) break;
                }
                if (code != 0) throw new IOException("Installer NeoForge terminato con codice " + code + " anche dopo il secondo tentativo.");
                String packVersion = installModrinthPack(x);
                Instance updated = new Instance(x.id(), x.name(), MC_VERSION, "NeoForge " + NEOFORGE_VERSION + " + SBW Expanded " + packVersion, x.path());
                int index = instances.indexOf(x); if (index >= 0) instances.set(index, updated); saveInstances();
                SwingUtilities.invokeLater(() -> { refresh(); busy(false, "Installazione completata"); });
                logLine("Installazione completata. Minecraft e NeoForge sono installati; mod e addon " + packVersion + " sono nella cartella mods dell'istanza.");
            } catch (Exception ex) {
                logLine("ERRORE: " + ex.getMessage()); SwingUtilities.invokeLater(() -> { busy(false, "Installazione non riuscita"); showError("Installazione NeoForge non riuscita", ex); });
            }
        });
    }

    private void downloadInstaller(Path target) throws Exception {
        logLine("Scarico installer ufficiale NeoForge " + NEOFORGE_VERSION + "…");
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(30)).followRedirects(HttpClient.Redirect.NORMAL).build();
        HttpRequest request = HttpRequest.newBuilder(URI.create(INSTALLER_URL)).timeout(Duration.ofMinutes(5)).header("User-Agent", "MCLauncher/Java-SE").GET().build();
        Path part = target.resolveSibling(target.getFileName() + ".part");
        Files.deleteIfExists(part);
        HttpResponse<Path> response = client.send(request, HttpResponse.BodyHandlers.ofFile(part));
        if (response.statusCode() < 200 || response.statusCode() >= 300 || !isValidInstaller(part)) {
            Files.deleteIfExists(part); throw new IOException("Download installer fallito o file non valido (HTTP " + response.statusCode() + ")");
        }
        Files.move(part, target, StandardCopyOption.REPLACE_EXISTING);
        logLine("Installer scaricato: " + target);
    }

    private boolean extractBundledInstaller(Path target) throws IOException {
        try (InputStream in = MCLauncherGUI.class.getResourceAsStream("/embedded/neoforge-installer.jar")) {
            if (in == null) return false;
            Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }
        if (!isValidInstaller(target)) { Files.deleteIfExists(target); throw new IOException("Installer NeoForge incorporato nel JAR danneggiato."); }
        logLine("Estratto dal JAR l'installer ufficiale NeoForge " + NEOFORGE_VERSION + ".");
        return true;
    }

    private static boolean isValidInstaller(Path path) {
        if (!Files.isRegularFile(path)) return false;
        try (ZipFile zip = new ZipFile(path.toFile())) { return zip.getEntry("META-INF/MANIFEST.MF") != null; }
        catch (IOException ex) { return false; }
    }

    private String installModrinthPack(Instance instance) throws Exception {
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(30)).followRedirects(HttpClient.Redirect.NORMAL).build();
        String endpoint = "https://api.modrinth.com/v2/project/superb-warfare-expanded/version?game_versions=%5B%221.21.1%22%5D&loaders=%5B%22neoforge%22%5D";
        logLine("Cerco su Modrinth il modpack Superb Warfare Expanded per Minecraft " + MC_VERSION + " / NeoForge…");
        HttpRequest request = HttpRequest.newBuilder(URI.create(endpoint)).timeout(Duration.ofSeconds(45)).header("User-Agent", "MCLauncher/Java-SE (github.com/maurimatteo/MCLauncher)").GET().build();
        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() < 200 || response.statusCode() >= 300) throw new IOException("API Modrinth ha risposto HTTP " + response.statusCode());
        Object parsed = MiniJson.parse(response.body());
        if (!(parsed instanceof List<?> versions) || versions.isEmpty()) throw new IOException("Modrinth non ha trovato un modpack compatibile 1.21.1 / NeoForge.");
        Map<?, ?> selected = (Map<?, ?>) versions.get(0);
        String version = String.valueOf(selected.get("version_number"));
        String versionType = String.valueOf(selected.get("version_type"));
        Object filesObject = selected.get("files");
        if (!(filesObject instanceof List<?> packFiles)) throw new IOException("Risposta Modrinth senza file modpack.");
        Map<?, ?> packFile = null;
        for (Object item : packFiles) if (item instanceof Map<?, ?> f && String.valueOf(f.get("filename")).endsWith(".mrpack")) { packFile = f; if (Boolean.TRUE.equals(f.get("primary"))) break; }
        if (packFile == null) throw new IOException("Modrinth non ha fornito un file .mrpack.");
        String packUrl = String.valueOf(packFile.get("url"));
        Path tempDir = Files.createTempDirectory(baseDir, "sbw-pack-");
        try {
            Path mrpack = tempDir.resolve("superb-warfare-expanded.mrpack");
            downloadVerified(client, packUrl, mrpack, getStringMap(packFile.get("hashes"), "sha512"));
            Map<?, ?> index;
            try (ZipFile zip = new ZipFile(mrpack.toFile())) {
                ZipEntry indexEntry = zip.getEntry("modrinth.index.json");
                if (indexEntry == null) throw new IOException("Archivio .mrpack privo di modrinth.index.json.");
                try (InputStream in = zip.getInputStream(indexEntry)) { index = (Map<?, ?>) MiniJson.parse(new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)); }
                Object dependenciesObject = index.get("dependencies");
                if (!(dependenciesObject instanceof Map<?, ?> dependencies) || !MC_VERSION.equals(String.valueOf(dependencies.get("minecraft"))) || !NEOFORGE_VERSION.equals(String.valueOf(dependencies.get("neoforge")))) {
                    throw new IOException("Il modpack selezionato non dichiara Minecraft " + MC_VERSION + " e NeoForge.");
                }
                Object listObject = index.get("files");
                if (!(listObject instanceof List<?> modFiles)) throw new IOException("Indice del modpack senza lista di file.");
                logLine("Modrinth: Superb Warfare Expanded " + version + " (" + versionType + "), " + modFiles.size() + " file indicizzati.");
                int done = 0;
                for (Object item : modFiles) {
                    if (!(item instanceof Map<?, ?> file)) continue;
                    Map<?, ?> env = file.get("env") instanceof Map<?, ?> e ? e : Map.of();
                    if ("unsupported".equals(String.valueOf(env.get("client")))) continue;
                    String relative = String.valueOf(file.get("path"));
                    Path root = instance.path().toAbsolutePath().normalize();
                    Path destination = root.resolve(relative).normalize();
                    if (!destination.startsWith(root)) throw new IOException("Percorso non valido nell'indice modpack: " + relative);
                    Object urlsObject = file.get("downloads");
                    if (!(urlsObject instanceof List<?> urls) || urls.isEmpty()) throw new IOException("Nessun URL disponibile su Modrinth per " + relative);
                    String hash = getStringMap(file.get("hashes"), "sha512");
                    if (hash == null) hash = getStringMap(file.get("hashes"), "sha1");
                    downloadVerified(client, String.valueOf(urls.get(0)), destination, hash);
                    done++;
                    if (done % 5 == 0 || done == modFiles.size()) logLine("Mod/addon scaricati: " + done + "/" + modFiles.size());
                }
                copyPackOverrides(zip, instance.path().toAbsolutePath().normalize());
                logLine("Addon installati: Superb Warfare, Perimeter, AshVehicle, Drone Warfare e dipendenze incluse nel pack.");
            }
            return version;
        } finally {
            deleteTree(tempDir);
        }
    }

    private void downloadVerified(HttpClient client, String url, Path destination, String expectedHash) throws Exception {
        Files.createDirectories(destination.toAbsolutePath().normalize().getParent());
        if (Files.isRegularFile(destination) && (expectedHash == null || expectedHash.equalsIgnoreCase(digest(destination, expectedHash.length() == 128 ? "SHA-512" : expectedHash.length() == 40 ? "SHA-1" : "SHA-256")))) return;
        Path part = destination.resolveSibling(destination.getFileName() + ".part");
        Files.deleteIfExists(part);
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(8)).header("User-Agent", "MCLauncher/Java-SE (github.com/maurimatteo/MCLauncher)").GET().build();
        HttpResponse<Path> response = client.send(request, HttpResponse.BodyHandlers.ofFile(part));
        if (response.statusCode() < 200 || response.statusCode() >= 300) { Files.deleteIfExists(part); throw new IOException("Download fallito HTTP " + response.statusCode() + ": " + destination.getFileName()); }
        if (expectedHash != null) {
            String algorithm = expectedHash.length() == 128 ? "SHA-512" : expectedHash.length() == 40 ? "SHA-1" : "SHA-256";
            if (!expectedHash.equalsIgnoreCase(digest(part, algorithm))) { Files.deleteIfExists(part); throw new IOException("Controllo hash fallito: " + destination.getFileName()); }
        }
        Files.move(part, destination, StandardCopyOption.REPLACE_EXISTING);
    }

    private static String getStringMap(Object object, String key) {
        return object instanceof Map<?, ?> map && map.get(key) != null ? String.valueOf(map.get(key)) : null;
    }

    private static String digest(Path file, String algorithm) throws Exception {
        MessageDigest md = MessageDigest.getInstance(algorithm);
        try (InputStream in = Files.newInputStream(file)) { byte[] buffer = new byte[64 * 1024]; int n; while ((n = in.read(buffer)) >= 0) md.update(buffer, 0, n); }
        return HexFormat.of().formatHex(md.digest());
    }

    private static void copyPackOverrides(ZipFile zip, Path instanceRoot) throws IOException {
        Enumeration<? extends ZipEntry> entries = zip.entries();
        while (entries.hasMoreElements()) {
            ZipEntry entry = entries.nextElement();
            if (entry.isDirectory() || !entry.getName().startsWith("overrides/")) continue;
            String relative = entry.getName().substring("overrides/".length());
            Path destination = instanceRoot.resolve(relative).normalize();
            if (!destination.startsWith(instanceRoot.toAbsolutePath().normalize())) throw new IOException("Percorso override non valido: " + relative);
            if (Files.exists(destination)) continue;
            Files.createDirectories(destination.getParent());
            try (InputStream in = zip.getInputStream(entry)) { Files.copy(in, destination); }
        }
    }

    private static void deleteTree(Path root) {
        if (!Files.exists(root)) return;
        try (var paths = Files.walk(root)) { paths.sorted(Comparator.reverseOrder()).forEach(p -> { try { Files.deleteIfExists(p); } catch (IOException ignored) { } }); }
        catch (IOException ignored) { }
    }

    private static final class MiniJson {
        private final String text; private int pos;
        private MiniJson(String text) { this.text = text; }
        static Object parse(String text) throws IOException { MiniJson parser = new MiniJson(text); Object value = parser.readValue(); parser.space(); if (parser.pos != text.length()) throw new IOException("JSON non valido (dati residui)."); return value; }
        private void space() { while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) pos++; }
        private Object readValue() throws IOException {
            space(); if (pos >= text.length()) throw new IOException("JSON incompleto."); char c = text.charAt(pos);
            if (c == '{') { pos++; Map<String,Object> map = new LinkedHashMap<>(); space(); if (take('}')) return map; do { String key = readString(); space(); require(':'); map.put(key, readValue()); space(); if (take('}')) return map; require(','); } while (true); }
            if (c == '[') { pos++; List<Object> list = new ArrayList<>(); space(); if (take(']')) return list; do { list.add(readValue()); space(); if (take(']')) return list; require(','); } while (true); }
            if (c == '"') return readString();
            if (text.startsWith("true", pos)) { pos += 4; return Boolean.TRUE; }
            if (text.startsWith("false", pos)) { pos += 5; return Boolean.FALSE; }
            if (text.startsWith("null", pos)) { pos += 4; return null; }
            int start = pos; while (pos < text.length() && "-+0123456789.eE".indexOf(text.charAt(pos)) >= 0) pos++;
            if (start == pos) throw new IOException("Token JSON inatteso alla posizione " + pos);
            try { return Double.valueOf(text.substring(start, pos)); } catch (NumberFormatException ex) { throw new IOException("Numero JSON non valido.", ex); }
        }
        private String readString() throws IOException {
            space(); require('"'); StringBuilder out = new StringBuilder();
            while (pos < text.length()) { char c = text.charAt(pos++); if (c == '"') return out.toString(); if (c != '\\') { out.append(c); continue; }
                if (pos >= text.length()) throw new IOException("Escape JSON incompleto."); char e = text.charAt(pos++);
                switch (e) { case '"', '\\', '/' -> out.append(e); case 'b' -> out.append('\b'); case 'f' -> out.append('\f'); case 'n' -> out.append('\n'); case 'r' -> out.append('\r'); case 't' -> out.append('\t'); case 'u' -> { if (pos + 4 > text.length()) throw new IOException("Escape Unicode incompleto."); try { out.append((char)Integer.parseInt(text.substring(pos, pos + 4), 16)); } catch (NumberFormatException ex) { throw new IOException("Escape Unicode non valido.", ex); } pos += 4; } default -> throw new IOException("Escape JSON non valido."); }
            }
            throw new IOException("Stringa JSON non terminata.");
        }
        private boolean take(char c) { space(); if (pos < text.length() && text.charAt(pos) == c) { pos++; return true; } return false; }
        private void require(char c) throws IOException { if (!take(c)) throw new IOException("Atteso '" + c + "' nel JSON alla posizione " + pos); }
    }

    private void busy(boolean on, String text) { status.setText(text); progress.setVisible(on); }
    private void logLine(String text) { SwingUtilities.invokeLater(() -> { log.append(text + System.lineSeparator()); log.setCaretPosition(log.getDocument().getLength()); }); }
    private void info(String text) { JOptionPane.showMessageDialog(this, text, "MCLauncher", JOptionPane.INFORMATION_MESSAGE); }
    private void showError(String title, Exception ex) { JOptionPane.showMessageDialog(this, ex.getMessage(), title, JOptionPane.ERROR_MESSAGE); }
    private static boolean isWindows() { return System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win"); }

    public static void main(String[] args) {
        Path base = args.length > 0 ? Path.of(args[0]) : Path.of(System.getProperty("user.home"), ".mclauncher");
        SwingUtilities.invokeLater(() -> new MCLauncherGUI(base).setVisible(true));
    }
}
