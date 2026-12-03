package util;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Desktop;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.event.KeyEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingWorker;
import javax.swing.WindowConstants;
import util.VersionUtil.UpdateStatus;
import util.VersionUtil.VersionManifest;

/**
 * Verificador y actualizador de versiones de Finandes contra GitHub Releases.
 * - Actualización urgente: modal bloqueante con botón único "Actualizar"; si se cierra, finaliza la app.
 * - Actualización opcional: permite actualizar o cerrar/continuar usando el sistema.
 */
public final class UpdateChecker {

    private static final Duration TIMEOUT = Duration.ofSeconds(4);

    private UpdateChecker() {
    }

    /**
     * Consulta GitHub al iniciar la aplicación.
     * Retorna true si la app puede continuar arrancando, o false si debe cerrarse.
     */
    public static boolean checkForUpdatesAtStartup() {
        if (Boolean.getBoolean("finandes.skipUpdateCheck")) {
            return true;
        }
        long start = System.nanoTime();
        String currentVersion = VersionUtil.getCurrentVersion();
        VersionManifest manifest = fetchManifest();
        AppLogger.metric("UpdateChecker.fetchManifest", System.nanoTime() - start);

        if (manifest == null) {
            return true;
        }

        UpdateStatus status = VersionUtil.evaluate(currentVersion, manifest);
        if (status == UpdateStatus.UP_TO_DATE) {
            AppLogger.info("Versión actualizada: v" + currentVersion);
            return true;
        }

        boolean urgent = (status == UpdateStatus.URGENT);
        AppLogger.info(
            "Nueva versión disponible en GitHub: v" + manifest.getLatestVersion()
            + " (actual=v" + currentVersion + ", urgente=" + urgent + ")"
        );
        return showUpdateModal(currentVersion, manifest, urgent);
    }

    private static VersionManifest fetchManifest() {
        HttpClient client = HttpClient.newBuilder()
            .connectTimeout(TIMEOUT)
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

        String[] urls = new String[] {
            VersionUtil.getManifestUrl(),
            VersionUtil.getFallbackManifestUrl()
        };

        for (String url : urls) {
            if (url == null || url.isEmpty()) {
                continue;
            }
            try {
                HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(TIMEOUT)
                    .header("Accept", "application/json")
                    .GET()
                    .build();
                HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                if (resp.statusCode() == 200) {
                    VersionManifest parsed = VersionUtil.parseManifest(resp.body());
                    if (parsed != null) {
                        return parsed;
                    }
                }
            } catch (Exception ex) {
                AppLogger.warn("No se pudo verificar versión en " + url + ": " + ex.getMessage());
            }
        }
        return null;
    }

    private static boolean showUpdateModal(String currentVersion, VersionManifest manifest, boolean urgent) {
        final boolean[] allowContinue = { !urgent };
        final JDialog dialog = new JDialog((java.awt.Frame) null, urgent ? "Actualización Obligatoria - Finandes" : "Nueva Versión Disponible - Finandes", true);
        dialog.setSize(480, 310);
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(null);

        if (urgent) {
            dialog.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
            dialog.addWindowListener(new WindowAdapter() {
                @Override
                public void windowClosing(WindowEvent e) {
                    AppLogger.warn("Usuario cerró modal de actualización urgente. Finalizando aplicación.");
                    System.exit(0);
                }
            });
            dialog.getRootPane().registerKeyboardAction(
                e -> System.exit(0),
                KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW
            );
        } else {
            dialog.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        }

        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBackground(Color.WHITE);
        root.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));

        JPanel header = new JPanel(new BorderLayout(4, 4));
        header.setBackground(Color.WHITE);
        JLabel lblTitle = new JLabel(urgent
            ? "Actualización urgente requerida (v" + manifest.getLatestVersion() + ")"
            : "Nueva versión disponible (v" + manifest.getLatestVersion() + ")");
        lblTitle.setFont(new Font("Segoe UI", Font.BOLD, 16));
        lblTitle.setForeground(urgent ? new Color(239, 68, 68) : new Color(15, 23, 42));

        JLabel lblSub = new JLabel(urgent
            ? "Versión instalada: v" + currentVersion + ". Debe actualizar para continuar."
            : "Versión instalada: v" + currentVersion + ". Puedes actualizar ahora o continuar.");
        lblSub.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        lblSub.setForeground(new Color(100, 116, 139));
        header.add(lblTitle, BorderLayout.NORTH);
        header.add(lblSub, BorderLayout.SOUTH);

        JTextArea txtNotes = new JTextArea(
            manifest.getNotes() != null && !manifest.getNotes().isEmpty()
                ? manifest.getNotes()
                : "Mejoras de rendimiento, seguridad y estabilidad en Finandes."
        );
        txtNotes.setEditable(false);
        txtNotes.setLineWrap(true);
        txtNotes.setWrapStyleWord(true);
        txtNotes.setFont(new Font("Segoe UI", Font.PLAIN, 12));
        txtNotes.setForeground(new Color(15, 23, 42));
        txtNotes.setBackground(new Color(248, 250, 252));
        txtNotes.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        JScrollPane scrollNotes = new JScrollPane(txtNotes);
        scrollNotes.setBorder(BorderFactory.createLineBorder(new Color(226, 232, 240)));

        JProgressBar progressBar = new JProgressBar(0, 100);
        progressBar.setStringPainted(true);
        progressBar.setVisible(false);

        JPanel centerPanel = new JPanel(new BorderLayout(8, 8));
        centerPanel.setBackground(Color.WHITE);
        centerPanel.add(scrollNotes, BorderLayout.CENTER);
        centerPanel.add(progressBar, BorderLayout.SOUTH);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setBackground(Color.WHITE);

        JButton btnActualizar = new JButton("Actualizar");
        btnActualizar.setBackground(new Color(0, 159, 227));
        btnActualizar.setForeground(Color.WHITE);
        btnActualizar.setFocusPainted(false);
        btnActualizar.setFont(new Font("Segoe UI", Font.BOLD, 12));

        JButton btnContinuar = new JButton("Más tarde");
        btnContinuar.setBackground(new Color(241, 245, 249));
        btnContinuar.setForeground(new Color(71, 85, 105));
        btnContinuar.setFocusPainted(false);
        btnContinuar.setFont(new Font("Segoe UI", Font.PLAIN, 12));

        if (!urgent) {
            btnContinuar.addActionListener(e -> {
                allowContinue[0] = true;
                dialog.dispose();
            });
            footer.add(btnContinuar);
        }

        btnActualizar.addActionListener(e -> {
            btnActualizar.setEnabled(false);
            btnContinuar.setEnabled(false);
            progressBar.setVisible(true);
            progressBar.setValue(0);
            progressBar.setString("Descargando v" + manifest.getLatestVersion() + "...");
            startDownloadAndInstall(dialog, manifest, progressBar, btnActualizar, btnContinuar, urgent);
        });
        footer.add(btnActualizar);

        root.add(header, BorderLayout.NORTH);
        root.add(centerPanel, BorderLayout.CENTER);
        root.add(footer, BorderLayout.SOUTH);

        dialog.setContentPane(root);
        dialog.setVisible(true);
        return allowContinue[0];
    }

    private static void startDownloadAndInstall(
            JDialog dialog,
            VersionManifest manifest,
            JProgressBar progressBar,
            JButton btnActualizar,
            JButton btnContinuar,
            boolean urgent) {

        String downloadUrl = manifest.getDownloadUrl();
        if (!VersionUtil.isTrustedDownloadUrl(downloadUrl)) {
            JOptionPane.showMessageDialog(
                dialog,
                "La URL de descarga no pertenece a un origen GitHub autorizado.",
                "Error de Actualización",
                JOptionPane.ERROR_MESSAGE
            );
            if (urgent) {
                System.exit(1);
            }
            btnActualizar.setEnabled(true);
            btnContinuar.setEnabled(true);
            return;
        }

        new SwingWorker<File, Integer>() {
            @Override
            protected File doInBackground() throws Exception {
                HttpClient client = HttpClient.newBuilder()
                    .connectTimeout(Duration.ofSeconds(10))
                    .followRedirects(HttpClient.Redirect.NORMAL)
                    .build();
                HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(downloadUrl))
                    .timeout(Duration.ofSeconds(60))
                    .GET()
                    .build();
                HttpResponse<InputStream> resp = client.send(req, HttpResponse.BodyHandlers.ofInputStream());
                if (resp.statusCode() != 200) {
                    throw new IllegalStateException("GitHub respondió con HTTP " + resp.statusCode());
                }

                long contentLength = resp.headers().firstValueAsLong("Content-Length").orElse(-1L);
                Path tempJar = Files.createTempFile("Finandes-update-", ".jar");

                try (InputStream in = resp.body(); FileOutputStream out = new FileOutputStream(tempJar.toFile())) {
                    byte[] buffer = new byte[8192];
                    long downloaded = 0;
                    int read;
                    while ((read = in.read(buffer)) != -1) {
                        out.write(buffer, 0, read);
                        downloaded += read;
                        if (contentLength > 0) {
                            int pct = (int) Math.min(100, (downloaded * 100L) / contentLength);
                            publish(pct);
                        }
                    }
                }
                return tempJar.toFile();
            }

            @Override
            protected void process(java.util.List<Integer> chunks) {
                int latestPct = chunks.get(chunks.size() - 1);
                progressBar.setValue(latestPct);
                progressBar.setString("Descargando... " + latestPct + "%");
            }

            @Override
            protected void done() {
                try {
                    File downloadedJar = get();
                    progressBar.setValue(100);
                    progressBar.setString("Aplicando actualización...");
                    applyUpdateAndRestart(dialog, downloadedJar, downloadUrl, urgent);
                } catch (Exception ex) {
                    AppLogger.error("Fallo al descargar actualización", ex);
                    JOptionPane.showMessageDialog(
                        dialog,
                        "No se pudo descargar la actualización:\n" + ex.getMessage(),
                        "Error de Actualización",
                        JOptionPane.ERROR_MESSAGE
                    );
                    if (urgent) {
                        System.exit(1);
                    }
                    progressBar.setVisible(false);
                    btnActualizar.setEnabled(true);
                    btnContinuar.setEnabled(true);
                }
            }
        }.execute();
    }

    private static void applyUpdateAndRestart(JDialog dialog, File downloadedJar, String downloadUrl, boolean urgent) {
        try {
            File currentLocation = new File(UpdateChecker.class.getProtectionDomain().getCodeSource().getLocation().toURI());
            boolean runningFromJar = currentLocation.isFile() && currentLocation.getName().toLowerCase().endsWith(".jar");
            boolean isWindows = System.getProperty("os.name", "").toLowerCase().contains("win");

            if (runningFromJar && isWindows) {
                Path batPath = Files.createTempFile("finandes-updater-", ".bat");
                String javaBin = System.getProperty("java.home") + File.separator + "bin" + File.separator + "javaw.exe";
                if (!new File(javaBin).exists()) {
                    javaBin = "javaw";
                }
                String script = ""
                    + "@echo off\r\n"
                    + "ping 127.0.0.1 -n 3 > nul\r\n"
                    + "move /Y \"" + downloadedJar.getAbsolutePath() + "\" \"" + currentLocation.getAbsolutePath() + "\"\r\n"
                    + "start \"\" \"" + javaBin + "\" -jar \"" + currentLocation.getAbsolutePath() + "\"\r\n"
                    + "del \"%~f0\"\r\n";
                Files.write(batPath, script.getBytes(StandardCharsets.UTF_8));
                new ProcessBuilder("cmd.exe", "/c", "start", "/min", "", batPath.toAbsolutePath().toString()).start();
                AppLogger.info("Actualizador Windows lanzado; cerrando instancia actual para reemplazar JAR.");
                System.exit(0);
            } else {
                if (Desktop.isDesktopSupported()) {
                    Desktop.getDesktop().browse(URI.create(downloadUrl));
                }
                JOptionPane.showMessageDialog(
                    dialog,
                    "Nueva versión descargada en:\n" + downloadedJar.getAbsolutePath() + "\nCierre y ejecute el nuevo archivo .jar.",
                    "Actualización Lista",
                    JOptionPane.INFORMATION_MESSAGE
                );
                if (urgent) {
                    System.exit(0);
                }
                dialog.dispose();
            }
        } catch (Exception ex) {
            AppLogger.error("No se pudo aplicar la actualización automáticamente", ex);
            if (urgent) {
                System.exit(1);
            }
        }
    }
}
