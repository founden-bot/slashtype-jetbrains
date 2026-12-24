#!/usr/bin/env node
/**
 * Builds Slashtype for JetBrains IDEs (v1.0.0) into a standard JetBrains plugin archive:
 *   slashtype-jetbrains/lib/slashtype-jetbrains-1.0.0.jar
 * Compiles Java 17 bytecode (--release 17) against exact IntelliJ Platform 2023.1+ API stubs
 * (compile-only; NEVER bundled into the JAR).
 *
 * Outputs:
 *   - integrations/jetbrains/dist/Slashtype-JetBrains-<version>.zip
 *   - apps/app/public/download/jetbrains/Slashtype-JetBrains-<version>.zip
 *   - apps/shared/data/jetbrains-release.json
 */
import { execFileSync } from "node:child_process";
import crypto from "node:crypto";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const repoRoot = path.resolve(__dirname, "../..");
const VERSION = "1.0.1";
const ARTIFACT_NAME = `Slashtype-JetBrains-${VERSION}.zip`;
const JAR_NAME = `slashtype-jetbrains-${VERSION}.jar`;

const stubsDir = path.join(__dirname, "stubs");
const srcDir = path.join(__dirname, "src");
const resDir = path.join(__dirname, "resources");
const distDir = path.join(__dirname, "dist");
const stubsOut = path.join(distDir, "stubs-classes");
const classesOut = path.join(distDir, "classes");
const stageDir = path.join(distDir, "stage");
const pluginLibDir = path.join(stageDir, "slashtype-jetbrains", "lib");
const jarPath = path.join(pluginLibDir, JAR_NAME);
const zipPath = path.join(distDir, ARTIFACT_NAME);

// Compile-only IntelliJ Platform 2023.1+ API stubs (exact binary descriptors; never packaged into JAR)
const STUBS = {
  "com/intellij/openapi/project/Project.java":
    "package com.intellij.openapi.project; public interface Project {}",
  "com/intellij/openapi/project/DumbAware.java":
    "package com.intellij.openapi.project; public interface DumbAware {}",
  "com/intellij/openapi/vfs/VirtualFile.java":
    "package com.intellij.openapi.vfs; public abstract class VirtualFile { public abstract String getName(); public abstract boolean isWritable(); }",
  "com/intellij/openapi/util/TextRange.java":
    "package com.intellij.openapi.util; public class TextRange { public TextRange(int startOffset, int endOffset) {} }",
  "com/intellij/openapi/editor/Document.java":
    "package com.intellij.openapi.editor; import com.intellij.openapi.util.TextRange; public interface Document { int getLineNumber(int offset); int getLineStartOffset(int line); String getText(TextRange range); boolean isWritable(); void replaceString(int startOffset, int endOffset, CharSequence s); void insertString(int offset, CharSequence s); }",
  "com/intellij/openapi/editor/CaretModel.java":
    "package com.intellij.openapi.editor; public interface CaretModel { int getOffset(); void moveToOffset(int offset); }",
  "com/intellij/openapi/editor/SelectionModel.java":
    "package com.intellij.openapi.editor; public interface SelectionModel { boolean hasSelection(); String getSelectedText(); int getSelectionStart(); int getSelectionEnd(); }",
  "com/intellij/openapi/editor/Editor.java":
    "package com.intellij.openapi.editor; public interface Editor { Document getDocument(); CaretModel getCaretModel(); SelectionModel getSelectionModel(); }",
  "com/intellij/openapi/actionSystem/DataKey.java":
    "package com.intellij.openapi.actionSystem; public final class DataKey<T> { private DataKey() {} public static <T> DataKey<T> create(String name) { return new DataKey<>(); } }",
  "com/intellij/openapi/actionSystem/CommonDataKeys.java":
    "package com.intellij.openapi.actionSystem; import com.intellij.openapi.editor.Editor; import com.intellij.openapi.project.Project; import com.intellij.openapi.vfs.VirtualFile; public final class CommonDataKeys { public static final DataKey<Editor> EDITOR = DataKey.create(\"editor\"); public static final DataKey<VirtualFile> VIRTUAL_FILE = DataKey.create(\"virtualFile\"); public static final DataKey<Project> PROJECT = DataKey.create(\"project\"); }",
  "com/intellij/openapi/actionSystem/AnActionEvent.java":
    "package com.intellij.openapi.actionSystem; import com.intellij.openapi.project.Project; public class AnActionEvent { public Project getProject() { return null; } public <T> T getData(DataKey<T> key) { return null; } }",
  "com/intellij/openapi/actionSystem/ActionUpdateThread.java":
    "package com.intellij.openapi.actionSystem; public enum ActionUpdateThread { BGT, EDT }",
  "com/intellij/openapi/actionSystem/AnAction.java":
    "package com.intellij.openapi.actionSystem; public abstract class AnAction { public abstract void actionPerformed(AnActionEvent e); public void update(AnActionEvent e) {} public ActionUpdateThread getActionUpdateThread() { return ActionUpdateThread.BGT; } }",
  "com/intellij/openapi/command/WriteCommandAction.java":
    "package com.intellij.openapi.command; import com.intellij.openapi.project.Project; public abstract class WriteCommandAction { public static void runWriteCommandAction(Project project, Runnable runnable) {} }",
  "com/intellij/openapi/fileEditor/FileDocumentManager.java":
    "package com.intellij.openapi.fileEditor; import com.intellij.openapi.editor.Document; import com.intellij.openapi.vfs.VirtualFile; public abstract class FileDocumentManager { public static FileDocumentManager getInstance() { return null; } public abstract VirtualFile getFile(Document document); }",
  "com/intellij/openapi/fileEditor/FileEditorManager.java":
    "package com.intellij.openapi.fileEditor; import com.intellij.openapi.editor.Editor; import com.intellij.openapi.project.Project; public abstract class FileEditorManager { public static FileEditorManager getInstance(Project project) { return null; } public abstract Editor getSelectedTextEditor(); }",
  "com/intellij/openapi/ui/Messages.java":
    "package com.intellij.openapi.ui; import com.intellij.openapi.project.Project; import javax.swing.Icon; public class Messages { public static String showInputDialog(Project project, String message, String title, Icon icon) { return null; } public static void showInfoMessage(Project project, String message, String title) {} public static void showWarningDialog(Project project, String message, String title) {} }",
  "com/intellij/ide/BrowserUtil.java":
    "package com.intellij.ide; public final class BrowserUtil { public static void browse(String url) {} }",
  "com/intellij/openapi/application/Application.java":
    "package com.intellij.openapi.application; import java.util.concurrent.Future; public interface Application { Future<?> executeOnPooledThread(Runnable action); void invokeLater(Runnable runnable); }",
  "com/intellij/openapi/application/ApplicationManager.java":
    "package com.intellij.openapi.application; public final class ApplicationManager { public static Application getApplication() { return null; } }",
  "com/intellij/ui/content/Content.java":
    "package com.intellij.ui.content; public interface Content {}",
  "com/intellij/ui/content/ContentManager.java":
    "package com.intellij.ui.content; public interface ContentManager { void addContent(Content content); }",
  "com/intellij/ui/content/ContentFactory.java":
    "package com.intellij.ui.content; import javax.swing.JComponent; public interface ContentFactory { static ContentFactory getInstance() { return null; } Content createContent(JComponent component, String displayName, boolean isLockable); }",
  "com/intellij/openapi/wm/ToolWindow.java":
    "package com.intellij.openapi.wm; import com.intellij.ui.content.ContentManager; public interface ToolWindow { ContentManager getContentManager(); }",
  "com/intellij/openapi/wm/ToolWindowFactory.java":
    "package com.intellij.openapi.wm; import com.intellij.openapi.project.Project; public interface ToolWindowFactory { void createToolWindowContent(Project project, ToolWindow toolWindow); }",
};

function walkJava(dir, acc = []) {
  for (const entry of fs.readdirSync(dir, { withFileTypes: true })) {
    const full = path.join(dir, entry.name);
    if (entry.isDirectory()) walkJava(full, acc);
    else if (entry.name.endsWith(".java")) acc.push(full);
  }
  return acc.sort();
}

function copyDir(src, dst) {
  fs.mkdirSync(dst, { recursive: true });
  for (const entry of fs.readdirSync(src, { withFileTypes: true })) {
    const s = path.join(src, entry.name);
    const d = path.join(dst, entry.name);
    if (entry.isDirectory()) copyDir(s, d);
    else fs.copyFileSync(s, d);
  }
}

// 1. Write compile-only stubs
fs.rmSync(stubsDir, { recursive: true, force: true });
for (const [rel, code] of Object.entries(STUBS)) {
  const full = path.join(stubsDir, rel);
  fs.mkdirSync(path.dirname(full), { recursive: true });
  fs.writeFileSync(full, code + "\n");
}

// 2. Clean dist directories
fs.rmSync(distDir, { recursive: true, force: true });
fs.mkdirSync(stubsOut, { recursive: true });
fs.mkdirSync(classesOut, { recursive: true });
fs.mkdirSync(pluginLibDir, { recursive: true });

// 3. Compile stubs (Java 17)
const stubFiles = walkJava(stubsDir);
execFileSync("javac", ["--release", "17", "-d", stubsOut, ...stubFiles], { stdio: "inherit" });

// 4. Compile plugin sources against stubs (Java 17)
const srcFiles = walkJava(srcDir);
execFileSync("javac", ["--release", "17", "-cp", stubsOut, "-d", classesOut, ...srcFiles], { stdio: "inherit" });

// 5. Copy META-INF resources into classesOut (never copy stubsOut!)
copyDir(resDir, classesOut);

// 6. Package JAR
execFileSync("jar", ["cf", jarPath, "-C", classesOut, "."], { stdio: "inherit" });

// 7. Package JetBrains plugin ZIP (slashtype-jetbrains/lib/slashtype-jetbrains-1.0.0.jar)
execFileSync("zip", ["-rq", zipPath, "slashtype-jetbrains"], { cwd: stageDir, stdio: "inherit" });

// 8. Mirror to apps/app/public/download/jetbrains and update release manifest when inside monorepo
const buf = fs.readFileSync(zipPath);
const sha256 = crypto.createHash("sha256").update(buf).digest("hex");
if (fs.existsSync(path.join(repoRoot, "apps/shared/data"))) {
  const publicDir = path.join(repoRoot, "apps/app/public/download/jetbrains");
  fs.mkdirSync(publicDir, { recursive: true });
  fs.copyFileSync(zipPath, path.join(publicDir, ARTIFACT_NAME));

  const releaseManifest = {
    version: VERSION,
    file: ARTIFACT_NAME,
    sha256,
    bytes: buf.length,
    sinceBuild: "231",
    builtAt: new Date().toISOString().slice(0, 10),
  };
  fs.writeFileSync(
    path.join(repoRoot, "apps/shared/data/jetbrains-release.json"),
    JSON.stringify(releaseManifest, null, 2) + "\n",
  );
}

console.log(`Built ${ARTIFACT_NAME} (${buf.length} bytes, sha256=${sha256})`);
