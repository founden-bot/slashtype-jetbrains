# Slashtype for JetBrains IDEs

Fast `/keyword` text expansion and synced snippet library for **IntelliJ IDEA, WebStorm, PyCharm, PhpStorm, GoLand, Rider, DataGrip, CLion, RustRover, and Android Studio** (IntelliJ Platform 2023.1+).

## Features

- **Inline `/keyword` expansion** (`Alt+Shift+;` on Windows/Linux, `Option+Shift+;` on macOS): Type `/pr`, `/review`, `/bug`, `/adr`, or any custom keyword and expand right at the caret. Never triggers inside URLs (`https://example.com/pr`) or file paths (`src/review.ts`).
- **Quick Insert dialog** (`Alt+Shift+\` on Windows/Linux, `Option+Shift+\` on macOS): Instant search across keywords, titles, and snippet text.
- **Slashtype Tool Window**: Right-hand sidebar panel inside your IDE for 1-click insert, copy, add, and sync.
- **Local developer placeholders**: `{filename}`, `{selection}`, `{clipboard}`, `{date}`, `{time}`, and `{cursor}` caret placement expanded locally inside your IDE (with Windows CRLF normalization and read-only file protection).
- **Free offline + optional cloud sync**: Up to 20 local snippets offline with no account required. Optionally pair with a Slashtype Personal ($39 once for up to 5 computers) or Team ($240/yr flat for up to 25 computers) library at [https://slashtype.co/jetbrains](https://slashtype.co/jetbrains).

## Install from Disk (`.zip`)

1. Download `Slashtype-JetBrains-1.0.1.zip` from [https://slashtype.co/download/Slashtype-JetBrains.zip](https://slashtype.co/download/Slashtype-JetBrains.zip) or the latest GitHub Release.
2. In your JetBrains IDE, open **Settings / Preferences → Plugins → ⚙️ → Install Plugin from Disk…**
3. Select `Slashtype-JetBrains-1.0.1.zip` and restart the IDE if prompted.

## Privacy

- Never scans your project or reads unopened files.
- Reads the system clipboard only when the snippet you insert contains `{clipboard}`.
- Without an account, local snippets stay in `~/.slashtype/jetbrains-snippets.json` and never leave your machine.
- Connecting a Slashtype library stores a scoped read-and-add app key in `~/.slashtype/jetbrains-key` (`0600` owner-only permissions) and communicates only with `https://slashtype.co/api/v1/snippets`.

## License

MIT — © 2026 O-mega Enterprise, Inc.

## Sync Across Every Editor & Desktop

One Slashtype library ($39 once for up to 5 computers, or $240/year flat for 25-computer teams) syncs across [macOS](https://slashtype.co), [Windows](https://slashtype.co/windows), [VS Code / Cursor / Windsurf](https://marketplace.visualstudio.com/items?itemName=slashtype.slashtype), [JetBrains IDEs](https://slashtype.co/jetbrains), [Sublime Text](https://slashtype.co/sublime), [Neovim](https://slashtype.co/neovim), [Emacs](https://slashtype.co/emacs), [Slack](https://slashtype.co/slack), [Zendesk](https://slashtype.co/zendesk), [Intercom](https://slashtype.co/intercom), and [Gmail / Outlook](https://slashtype.co/outlook).
