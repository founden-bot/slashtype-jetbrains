#!/usr/bin/env node
/**
 * End-to-end verification suite for Slashtype for JetBrains IDEs (v1.0.2):
 *  1. Compiles and runs a real JVM test harness against SlashtypeCore, SlashtypeStore, SlashtypeApiClient
 *     (URL/path trigger safety, placeholder expansion, privacy-lazy clipboard, 20-snippet free cap,
 *     local JSON persistence, and loopback HTTP /api/v1/snippets sync + create).
 *  2. Static privacy audit on all Java source files.
 *  3. Bytecode & archive audit on Slashtype-JetBrains-1.0.0.zip (Java 17 class major version 61,
 *     ZERO IntelliJ stub classes leaked into JAR, valid plugin.xml, 40x40 pluginIcon.svg).
 */
import assert from "node:assert/strict";
import { execFile, execFileSync } from "node:child_process";
import { promisify } from "node:util";
const execFileAsync = promisify(execFile);
import fs from "node:fs";
import http from "node:http";
import os from "node:os";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const classesOut = path.join(__dirname, "dist/classes");
const zipPath = path.join(__dirname, "dist/Slashtype-JetBrains-1.0.2.zip");
const jarPath = path.join(__dirname, "dist/stage/slashtype-jetbrains/lib/slashtype-jetbrains-1.0.2.jar");

assert.ok(fs.existsSync(zipPath), "Missing built ZIP archive: run build.mjs first");
assert.ok(fs.existsSync(jarPath), "Missing built JAR archive: run build.mjs first");

// 1. Archive & bytecode audit
const zipListing = execFileSync("unzip", ["-Z1", zipPath], { encoding: "utf8" }).trim().split("\n");
assert.ok(
  zipListing.includes("slashtype-jetbrains/lib/slashtype-jetbrains-1.0.2.jar"),
  `Unexpected ZIP entries: ${zipListing.join(", ")}`,
);

const jarEntries = execFileSync("jar", ["tf", jarPath], { encoding: "utf8" }).trim().split("\n");
assert.ok(jarEntries.includes("META-INF/plugin.xml"), "JAR missing META-INF/plugin.xml");
assert.ok(jarEntries.includes("META-INF/pluginIcon.svg"), "JAR missing META-INF/pluginIcon.svg");
assert.ok(jarEntries.includes("META-INF/pluginIcon_dark.svg"), "JAR missing META-INF/pluginIcon_dark.svg");
assert.ok(jarEntries.includes("co/slashtype/jetbrains/SlashtypeCore.class"), "JAR missing SlashtypeCore.class");
assert.ok(jarEntries.includes("co/slashtype/jetbrains/ExpandSnippetAction.class"), "JAR missing ExpandSnippetAction.class");
assert.ok(jarEntries.includes("co/slashtype/jetbrains/SlashtypeToolWindowFactory.class"), "JAR missing SlashtypeToolWindowFactory.class");

const leakedStubs = jarEntries.filter((e) => e.startsWith("com/intellij/"));
assert.equal(leakedStubs.length, 0, `Stub classes leaked into JAR: ${leakedStubs.join(", ")}`);

// Verify Java 17 bytecode (major version 61)
const javapOut = execFileSync("javap", ["-v", "-cp", jarPath, "co.slashtype.jetbrains.SlashtypeCore"], {
  encoding: "utf8",
});
assert.match(javapOut, /major version:\s*61/, "Expected Java 17 bytecode (major version 61)");

// Verify plugin.xml & 40x40 icon
const pluginXml = fs.readFileSync(path.join(__dirname, "resources/META-INF/plugin.xml"), "utf8");
assert.match(pluginXml, /<id>co\.slashtype\.jetbrains<\/id>/);
assert.match(pluginXml, /<name>Slashtype<\/name>/);
assert.match(pluginXml, /<version>1\.0\.2<\/version>/);
assert.match(pluginXml, /<depends>com\.intellij\.modules\.platform<\/depends>/);
assert.match(pluginXml, /since-build="231"/);
assert.match(pluginXml, /first-keystroke="alt shift SEMICOLON"/);
assert.equal(pluginXml.match(/<keyboard-shortcut/g).length, 1, "One shortcut only: JetBrains IDEs use Alt+Shift+\\ themselves");
assert.doesNotMatch(pluginXml, /control alt SLASH|control alt shift SLASH/, "Must not use clashing shortcuts");
const iconSvg = fs.readFileSync(path.join(__dirname, "resources/META-INF/pluginIcon.svg"), "utf8");
assert.match(iconSvg, /width="40" height="40"/);

// 2. Static privacy audit
const srcDir = path.join(__dirname, "src/co/slashtype/jetbrains");
for (const file of fs.readdirSync(srcDir)) {
  if (!file.endsWith(".java")) continue;
  const src = fs.readFileSync(path.join(srcDir, file), "utf8");
  assert.doesNotMatch(src, /Files\.walk|FileVisitor|ProjectRootManager|FilenameIndex/, `Forbidden workspace scan in ${file}`);
}

// 3. Spin up loopback mock /api/v1/snippets server and execute real JVM test harness
const created = [];
const server = http.createServer((req, res) => {
  if (req.headers.authorization !== "Bearer st_test_jb_key") {
    res.writeHead(401, { "Content-Type": "application/json" });
    res.end(JSON.stringify({ error: "unauthorized" }));
    return;
  }
  if (req.method === "GET" && req.url === "/api/v1/snippets") {
    res.writeHead(200, { "Content-Type": "application/json" });
    res.end(
      JSON.stringify({
        snippets: [
          { keyword: "/deploy", name: "Deploy Checklist", text: "Deploy {filename} on {date}" },
          { keyword: "/clip", name: "Paste Clip", text: "Clip: {clipboard}" },
        ],
      }),
    );
    return;
  }
  if (req.method === "POST" && req.url === "/api/v1/snippets") {
    let raw = "";
    req.on("data", (chunk) => (raw += chunk));
    req.on("end", () => {
      created.push(JSON.parse(raw));
      res.writeHead(201, { "Content-Type": "application/json" });
      res.end(JSON.stringify({ ok: true }));
    });
    return;
  }
  res.writeHead(404);
  res.end();
});

await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
const port = server.address().port;

const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), "slashtype-jb-test-"));
const testJava = path.join(tmpDir, "Harness.java");
fs.writeFileSync(
  testJava,
  `import co.slashtype.jetbrains.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

public class Harness {
  static void eq(Object a, Object b, String msg) {
    if (!Objects.equals(a, b)) throw new AssertionError(msg + ": expected=" + b + " actual=" + a);
  }
  static void ok(boolean cond, String msg) {
    if (!cond) throw new AssertionError(msg);
  }
  public static void main(String[] args) throws Exception {
    // URL & file path safety
    eq(SlashtypeCore.extractTriggerBeforeCaret("https://example.com/pr", 22), null, "URL must be ignored");
    eq(SlashtypeCore.extractTriggerBeforeCaret("src/review.ts", 10), null, "File path must be ignored");
    eq(SlashtypeCore.extractTriggerBeforeCaret("foo/bar", 7), null, "Mid-word slash must be ignored");
    eq(SlashtypeCore.extractTriggerBeforeCaret("/", 1), null, "Bare slash must be ignored");

    SlashtypeCore.TriggerMatch m1 = SlashtypeCore.extractTriggerBeforeCaret("/pr", 3);
    ok(m1 != null && m1.keyword.equals("/pr") && m1.startInLine == 0 && m1.endInLine == 3, "Start of line /pr");
    SlashtypeCore.TriggerMatch m2 = SlashtypeCore.extractTriggerBeforeCaret("hello /review", 13);
    ok(m2 != null && m2.keyword.equals("/review") && m2.startInLine == 6 && m2.endInLine == 13, "After space /review");
    SlashtypeCore.TriggerMatch m3 = SlashtypeCore.extractTriggerBeforeCaret("(/bug", 5);
    ok(m3 != null && m3.keyword.equals("/bug") && m3.startInLine == 1 && m3.endInLine == 5, "After paren /bug");

    // Lazy clipboard privacy test
    AtomicInteger clipReads = new AtomicInteger(0);
    SlashtypeCore.ExpandContext ctx = new SlashtypeCore.ExpandContext(
      "BillingService.java",
      "fixed null check",
      () -> { clipReads.incrementAndGet(); return "CLIP-123"; },
      LocalDate.of(2026, 12, 24),
      LocalTime.of(14, 45)
    );
    String noClip = SlashtypeCore.expand("File {filename} ({date} {time}): {selection}", ctx);
    eq(noClip, "File BillingService.java (2026-12-24 14:45): fixed null check", "Expand without clipboard");
    eq(clipReads.get(), 0, "Clipboard must NOT be read when {clipboard} absent");

    String withClip = SlashtypeCore.expand("Ref: {clipboard}", ctx);
    eq(withClip, "Ref: CLIP-123", "Expand with clipboard");
    eq(clipReads.get(), 1, "Clipboard read once when {clipboard} present");

    // Windows CRLF & bare CR normalization (DocumentImpl asserts zero \\r)
    SlashtypeCore.ExpandContext crlfCtx = new SlashtypeCore.ExpandContext(
      "Main.java",
      "line1\\r\\nline2",
      () -> "clip1\\r\\nclip2\\rclip3",
      LocalDate.of(2026, 12, 24),
      LocalTime.of(14, 45)
    );
    SlashtypeCore.ExpandedResult crlfRes = SlashtypeCore.expandWithCursor("A\\r\\n{selection}\\r\\n{clipboard}\\r\\nEnd", crlfCtx);
    ok(crlfRes.text.indexOf('\\r') == -1, "Expanded text must contain zero CR characters");
    eq(crlfRes.text, "A\\nline1\\nline2\\nclip1\\nclip2\\nclip3\\nEnd", "CRLF normalized to LF");

    // {cursor} placement & stripping
    SlashtypeCore.ExpandedResult curRes = SlashtypeCore.expandWithCursor("Hello {cursor}, welcome to {filename}! {cursor}", ctx);
    eq(curRes.text, "Hello , welcome to BillingService.java! ", "{cursor} stripped cleanly");
    eq(curRes.cursorOffset, 6, "{cursor} offset at first marker");
    eq(SlashtypeCore.expand("Hi {cursor}there", ctx), "Hi there", "expand() strips {cursor}");

    // Local store + 20-snippet free cap
    Path storeDir = Paths.get(args[1]);
    SlashtypeStore store = new SlashtypeStore(storeDir);
    eq(store.loadSnippets().size(), 4, "Default 4 starters");
    for (int i = 0; i < 16; i++) {
      ok(store.upsertLocalSnippet(new SlashtypeCore.Snippet("/s" + i, "S" + i, "Body " + i), false), "Save up to 20");
    }
    eq(store.loadSnippets().size(), 20, "Exactly 20 stored");
    ok(!store.upsertLocalSnippet(new SlashtypeCore.Snippet("/s21", "S21", "Over"), false), "21st blocked offline");
    ok(store.upsertLocalSnippet(new SlashtypeCore.Snippet("/s21", "S21", "Over"), true), "21st allowed when connected");
    store.saveApiKey("st_test_jb_key");
    eq(store.loadApiKey(), "st_test_jb_key", "API key persisted");

    // Loopback HTTP sync + create test
    SlashtypeApiClient api = new SlashtypeApiClient(args[0]);
    List<SlashtypeCore.Snippet> remote = api.fetchSnippets("st_test_jb_key");
    eq(remote.size(), 2, "Fetched 2 remote snippets");
    eq(remote.get(0).keyword, "/deploy", "First remote keyword");
    api.createSnippet("st_test_jb_key", new SlashtypeCore.Snippet("/qa", "QA Note", "Passed in {filename}"));

    System.out.println("JVM_HARNESS_OK");
  }
}
`,
);

try {
  execFileSync("javac", ["--release", "17", "-cp", classesOut, "-d", tmpDir, testJava], { stdio: "inherit" });
  const { stdout: runOut } = await execFileAsync(
    "java",
    ["-cp", `${tmpDir}${path.delimiter}${classesOut}`, "Harness", `http://127.0.0.1:${port}`, path.join(tmpDir, "store")],
    { encoding: "utf8" },
  );
  assert.match(runOut, /JVM_HARNESS_OK/);
  assert.equal(created.length, 1);
  assert.equal(created[0].keyword, "/qa");
  console.log("PASS: Slashtype for JetBrains IDEs (archive, Java 17 bytecode, privacy, URL safety, store cap, HTTP sync)");
} finally {
  server.close();
  fs.rmSync(tmpDir, { recursive: true, force: true });
}
