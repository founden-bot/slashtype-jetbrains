# Slashtype for JetBrains IDEs

Fast `/keyword` text expansion and synced snippet library for **IntelliJ IDEA, WebStorm, PyCharm, PhpStorm, GoLand, Rider, DataGrip, CLion, RustRover, and Android Studio** (IntelliJ Platform 2023.1+).

## Features

- **Inline `/keyword` expansion** (`Alt+Shift+;` on Windows/Linux, `Option+Shift+;` on macOS): Type `/pr`, `/review`, `/bug`, `/adr`, or any custom keyword and expand right at the caret. Never triggers inside URLs (`https://example.com/pr`) or file paths (`src/review.ts`).
- **Snippet search** (the same shortcut with no keyword before the caret, or **Tools → Slashtype → Insert Snippet…**): search across keywords, titles, and snippet text, move with the arrow keys, insert with Enter.
- **Slashtype Tool Window**: Right-hand sidebar panel inside your IDE for 1-click insert, copy, add, and sync.
- **Local developer placeholders**: `{filename}`, `{selection}`, `{clipboard}`, `{date}`, `{time}`, and `{cursor}` caret placement expanded locally inside your IDE (with Windows CRLF normalization and read-only file protection).
- **Free offline + optional cloud sync**: Up to 20 local snippets offline with no account required. Optionally pair with a Slashtype Personal ($39 once for up to 5 computers) or Team ($240/yr flat for up to 25 computers) library at [https://slashtype.co/jetbrains](https://slashtype.co/jetbrains).

## Install from Disk (`.zip`)

1. Download `Slashtype-JetBrains-1.0.2.zip` from [https://slashtype.co/download/Slashtype-JetBrains.zip](https://slashtype.co/download/Slashtype-JetBrains.zip) or the latest GitHub Release.
2. In your JetBrains IDE, open **Settings / Preferences → Plugins → ⚙️ → Install Plugin from Disk…**
3. Select `Slashtype-JetBrains-1.0.2.zip` and restart the IDE if prompted.

## Privacy

- Never scans your project or reads unopened files.
- Reads the system clipboard only when the snippet you insert contains `{clipboard}`.
- Without an account, local snippets stay in `~/.slashtype/jetbrains-snippets.json` and never leave your machine.
- Connecting a Slashtype library stores a scoped read-and-add app key in `~/.slashtype/jetbrains-key` (`0600` owner-only permissions) and communicates only with `https://slashtype.co/api/v1/snippets`.

## License

MIT, © 2026 O-mega Enterprise, Inc.
- **Obsidian (Desktop & Mobile):** [founden-bot/slashtype-obsidian](https://github.com/founden-bot/slashtype-obsidian) ([slashtype.co/obsidian](https://slashtype.co/obsidian))
- **Logseq:** [founden-bot/slashtype-logseq](https://github.com/founden-bot/slashtype-logseq) ([slashtype.co/logseq](https://slashtype.co/logseq))
- **More Slashtype plugins:** [SiYuan](https://slashtype.co/siyuan) · [Flow Launcher (Windows)](https://github.com/founden-bot/slashtype-flow-launcher) · [PopClip (Mac)](https://slashtype.co/download/Slashtype.popclipextz)
