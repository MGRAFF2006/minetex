# CurseForge page and upload

> **Parked on 2026-12-27: unused and not fully reviewed.** Mathis decided to look at
> mod sites later. Nothing was published or uploaded. One review found three problems
> in the upload script. They were fixed, but the fixes were not reviewed again.

These files prepare the project page.

| Field | Value |
| --- | --- |
| Name | MineTeX |
| Summary | Shows LaTeX math as real equations in chat, books and signs, with only your client needing the mod. |
| Description | [description.md](description.md) |
| Avatar | [icon-400.png](icon-400.png), drawn from [icon.svg](../icon.svg) |
| Licence | MIT for MineTeX's own code. The description names the bundled GPL and Apache parts. |
| Source and issues | https://github.com/MGRAFF2006/minetex |

Screenshots, all unedited captures from real test clients:

1. [Chat](../chat-preview.png): "Equations in chat, on a test screen (26.4.1)"
2. [Book](../26.4/26.4.1-book.png): "Equations in a book (26.4.1)"
3. [Sign](../26.4/26.4.1-sign.png): "A fraction on a sign (26.4.1)"
4. [PDF reader](../26.4/26.4.1-pdf-fit-page.png): "A local PDF in the built-in reader (26.4.1)"

## Upload the files

[`upload.py`](upload.py) uses the
[CurseForge Upload API](https://support.curseforge.com/support/solutions/articles/9000197321-curseforge-api).
It checks each JAR against the version catalog and the JAR's own metadata, then
tags it with its loader, exact Minecraft version, Java version and `Client`.
Without `--upload` it only prints this plan and contacts nobody.

It needs Python 3.11 or newer.

```sh
gh release download v0.1.0 --dir jars
python3 assets/curseforge/upload.py jars
```

For the real upload, `read` keeps the token out of the shell history:

```sh
read -rs CURSEFORGE_TOKEN && export CURSEFORGE_TOKEN
python3 assets/curseforge/upload.py jars --upload --project PROJECT_ID
unset CURSEFORGE_TOKEN
```

Uploads are recorded in `jars/curseforge-PROJECT_ID.json`, so running the command
again continues after a failure. If a connection breaks during a file, the script
stops and asks you to check whether CurseForge received it, instead of sending it
twice. Each version needs its own `changelog-<version>.md`.

Tested so far: reading versions from four JARs, refusing an incomplete folder, and
the failure handling with fake server answers. Neither a complete dry run on all
69 JARs nor a real upload has been done.
