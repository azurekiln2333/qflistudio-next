# QFLIStudioN

English | [简体中文](docs/README.zh-CN.md) | [繁體中文](docs/README.zh-TW.md)

QFLIStudioN is a code editor and learning community for Android, iOS, HarmonyOS, Windows, Linux and macOS. The app combines editing with tutorials, discussions, cloud projects and an online terminal.

## Screenshots

![Profile page in the light theme](docs/previews/profile-light.png)

More previews: [profile in the dark theme](docs/previews/profile-dark.png), [settings](docs/previews/settings-light.png). The previews use demo data.

## Features

- **Projects by language.** Create a project from one of twenty templates, for example Python, Java, C++ or Markdown. The editor opens the template file. Project names can repeat, and the display name stays separate from the folder name.
- **Editor.** Open files in tabs, fold code, find and replace, jump to a line, format the file and show the minimap. Import TextMate themes and VS Code colour files in Settings.
- **Run and preview.** Preview HTML in your browser through a local server. On a computer, Python, Dart, Java, C and C++ use the local toolchain. On HarmonyOS with QFLIJVMX installed, Run hands a Java project to that app.
- **Two terminals.** Use the local sandbox for file commands. Sign in and run other commands in an isolated online sandbox.
- **Cloud projects and Git.** A cloud project saves and syncs to the server. A local project supports commit, branch, merge, push, pull and repository clone.
- **Tutorials and discussion.** Read community tutorials and discussions, search them, like them and reply in a comment tree. Publish your own post with up to five tags.
- **Tools.** Search a list of over fifty utilities, for example hash, Base64, JSON, JWT and subnet calculators. Mark the ones you use.
- **Agents.** Keep AI sessions from this device, Herdr panes and paired computers in one panel. Pair a computer in Settings, then open the Agents panel in the editor.

## Platforms

Android, iOS, HarmonyOS, Windows, Linux and macOS.

Download installers from [GitHub Releases](https://github.com/azurekiln2333/qflistudio-next/releases).

## Getting started

1. Install the app from Releases.
2. Open **Home**, tap **New project** and choose a language.
3. Edit the template file and tap **Save**. On a computer, press Ctrl+S or Cmd+S.
4. Tap **Run** to preview or execute the file.
5. To compile Java on HarmonyOS, install QFLIJVMX. For every other language on a phone, sign in from **Profile** and open the online terminal.

## Privacy

Local projects are stored on your device. An online run uploads a copy of the project to the sandbox. That copy lasts for the session and clears on reset, timeout or disconnect.

Cloud projects, the community, the online terminal and the AI assistant send data to `https://qfli.suanxiwanjie.cn`. An AI request carries your prompt and the file context you attach. Android requests internet access only. iOS requests no data permission. HarmonyOS also requests network status and pasteboard access, so you can paste code.

## Not supported

- On Android and iOS, Python, Java, C and C++ run only in the online terminal.
- On HarmonyOS, only Java runs in a QFLI app, and only with QFLIJVMX installed. Python, C and C++ use the online terminal.
- The online terminal has no Kotlin or C# runtime.
- The online sandbox has no internet access, so it cannot download packages.

## Related projects

QFLIStudioN shares its editor core with eleven single-language apps. Each app is a separate repository.

| Product | Language or type | Repository |
| --- | --- | --- |
| QFLIStudio Core | Shared editor core | [qflistudio-core](https://github.com/azurekiln2333/qflistudio-core) |
| QFLIForge | C and C++ | [qflistudio-cpp](https://github.com/azurekiln2333/qflistudio-cpp) |
| QFLIWebForge | Web | [qflistudio-web](https://github.com/azurekiln2333/qflistudio-web) |
| QFLIPyFlow | Python | [qflistudio-python](https://github.com/azurekiln2333/qflistudio-python) |
| QFLIJVMX | Java | [qflistudio-java](https://github.com/azurekiln2333/qflistudio-java) |
| QFLIScript | Lua, JavaScript, TypeScript and Shell | [qflistudio-lua](https://github.com/azurekiln2333/qflistudio-lua) |
| QFLIDartWing | Dart | [qflistudio-dart](https://github.com/azurekiln2333/qflistudio-dart) |
| QFLIRustCore | Rust | [qflistudio-rust](https://github.com/azurekiln2333/qflistudio-rust) |
| QFLIGoShift | Go | [qflistudio-go](https://github.com/azurekiln2333/qflistudio-go) |
| QFLISQLab | SQL | [qflistudio-sql](https://github.com/azurekiln2333/qflistudio-sql) |
| QFLIJson | JSON | [qflistudio-json](https://github.com/azurekiln2333/qflistudio-json) |
| QFLINote | Markdown | [qflistudio-note](https://github.com/azurekiln2333/qflistudio-note) |

## License

QFLIStudioN uses the GNU General Public License v3.0. Read [LICENSE](LICENSE) for the full text.

The editor uses the MIT-licensed [re_editor](https://github.com/azurekiln2333/qflistudio-core/blob/main/vendor/re_editor/LICENSE) and [xterm](https://github.com/azurekiln2333/qflistudio-core/blob/main/vendor/xterm/LICENSE) packages. The Roboto Mono font ships with the shared core package under the [SIL Open Font License 1.1](https://github.com/azurekiln2333/qflistudio-core/blob/main/assets/fonts/roboto_mono/OFL.txt). The **About** page inside the app lists every open-source license.

Developer documentation: [docs/development.md](docs/development.md)
