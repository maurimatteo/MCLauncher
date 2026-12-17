import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.time.Duration;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;

/** MCLauncher desktop UI. Uses only Java SE APIs; no third-party libraries. */
public final class MCLauncherGUI extends JFrame {
    private static final String MC_VERSION = "1.21.1";
    private static final String NEOFORGE_VERSION = "21.1.268";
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
        JButton install = button("Installa NeoForge 1.21.1", false); install.addActionListener(e -> installNeoForge()); actions.add(install);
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
        int answer = JOptionPane.showConfirmDialog(this, "Installerò Minecraft " + MC_VERSION + " con NeoForge " + NEOFORGE_VERSION + " in:\n" + x.path() + "\n\nÈ necessario Internet per scaricare i file ufficiali.", "Installazione NeoForge", JOptionPane.OK_CANCEL_OPTION);
        if (answer != JOptionPane.OK_OPTION) return;
        busy(true, "Installazione NeoForge in corso…");
        worker.submit(() -> {
            try {
                Path installer = baseDir.resolve("downloads").resolve("neoforge-" + NEOFORGE_VERSION + "-installer.jar");
                Files.createDirectories(installer.getParent());
                if (!Files.isRegularFile(installer) || Files.size(installer) < 100_000) downloadInstaller(installer);
                Files.createDirectories(x.path());
                logLine("Esecuzione installer NeoForge ufficiale in " + x.path());
                String java = Path.of(System.getProperty("java.home"), "bin", isWindows() ? "java.exe" : "java").toString();
                Process process = new ProcessBuilder(java, "-jar", installer.toString(), "--installClient", x.path().toString())
                    .directory(x.path().toFile()).redirectErrorStream(true).start();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                    String line; while ((line = reader.readLine()) != null) logLine(line);
                }
                int code = process.waitFor(); if (code != 0) throw new IOException("Installer NeoForge terminato con codice " + code);
                Instance updated = new Instance(x.id(), x.name(), MC_VERSION, "NeoForge " + NEOFORGE_VERSION, x.path());
                int index = instances.indexOf(x); if (index >= 0) instances.set(index, updated); saveInstances();
                SwingUtilities.invokeLater(() -> { refresh(); busy(false, "Installazione completata"); });
                logLine("Installazione completata. Il profilo è disponibile nella cartella dell'istanza.");
            } catch (Exception ex) {
                logLine("ERRORE: " + ex.getMessage()); SwingUtilities.invokeLater(() -> { busy(false, "Installazione non riuscita"); showError("Installazione NeoForge non riuscita", ex); });
            }
        });
    }

    private void downloadInstaller(Path target) throws Exception {
        logLine("Scarico installer ufficiale NeoForge " + NEOFORGE_VERSION + "…");
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(30)).followRedirects(HttpClient.Redirect.NORMAL).build();
        HttpRequest request = HttpRequest.newBuilder(URI.create(INSTALLER_URL)).timeout(Duration.ofMinutes(5)).header("User-Agent", "MCLauncher/Java-SE").GET().build();
        HttpResponse<Path> response = client.send(request, HttpResponse.BodyHandlers.ofFile(target));
        if (response.statusCode() < 200 || response.statusCode() >= 300 || Files.size(target) < 100_000) {
            Files.deleteIfExists(target); throw new IOException("Download installer fallito (HTTP " + response.statusCode() + ")");
        }
        logLine("Installer scaricato: " + target);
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
