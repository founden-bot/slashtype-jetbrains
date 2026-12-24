package co.slashtype.jetbrains;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.PosixFilePermission;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;

/**
 * Local persistent storage under ~/.slashtype/ (or an injected directory for tests).
 * Never writes inside project workspaces or version-controlled directories.
 */
public final class SlashtypeStore {
    private final Path baseDir;
    private final Path snippetsFile;
    private final Path keyFile;

    public SlashtypeStore() {
        this(Paths.get(System.getProperty("user.home"), ".slashtype"));
    }

    public SlashtypeStore(Path baseDir) {
        this.baseDir = baseDir;
        this.snippetsFile = baseDir.resolve("jetbrains-snippets.json");
        this.keyFile = baseDir.resolve("jetbrains-key");
    }

    public synchronized List<SlashtypeCore.Snippet> loadSnippets() {
        try {
            if (!Files.exists(snippetsFile)) {
                return SlashtypeCore.starterSnippets();
            }
            String raw = Files.readString(snippetsFile, StandardCharsets.UTF_8);
            List<SlashtypeCore.Snippet> parsed = SlashtypeCore.parseSnippetsJson(raw);
            return parsed.isEmpty() ? SlashtypeCore.starterSnippets() : parsed;
        } catch (IOException e) {
            return SlashtypeCore.starterSnippets();
        }
    }

    public synchronized void saveSnippets(List<SlashtypeCore.Snippet> snippets) throws IOException {
        Files.createDirectories(baseDir);
        Files.writeString(snippetsFile, SlashtypeCore.toJsonArray(snippets), StandardCharsets.UTF_8);
    }

    /**
     * Adds or updates a local snippet. Enforces FREE_LIMIT when no cloud key is connected.
     */
    public synchronized boolean upsertLocalSnippet(SlashtypeCore.Snippet snippet, boolean connected) throws IOException {
        List<SlashtypeCore.Snippet> list = new ArrayList<>(loadSnippets());
        String target = snippet.keyword.toLowerCase(Locale.ROOT);
        int idx = -1;
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i).keyword.toLowerCase(Locale.ROOT).equals(target)) {
                idx = i;
                break;
            }
        }
        if (idx >= 0) {
            list.set(idx, snippet);
        } else {
            if (!connected && list.size() >= SlashtypeCore.FREE_LIMIT) {
                return false;
            }
            list.add(snippet);
        }
        saveSnippets(list);
        return true;
    }

    public synchronized String loadApiKey() {
        try {
            if (!Files.exists(keyFile)) return null;
            String k = Files.readString(keyFile, StandardCharsets.UTF_8).trim();
            return k.isEmpty() ? null : k;
        } catch (IOException e) {
            return null;
        }
    }

    public synchronized void saveApiKey(String key) throws IOException {
        Files.createDirectories(baseDir);
        if (key == null || key.isBlank()) {
            Files.deleteIfExists(keyFile);
            return;
        }
        Files.writeString(keyFile, key.trim() + "\n", StandardCharsets.UTF_8);
        try {
            Files.setPosixFilePermissions(
                keyFile,
                EnumSet.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE)
            );
        } catch (UnsupportedOperationException ignored) {
            // Windows NTFS fallback
        }
    }
}
