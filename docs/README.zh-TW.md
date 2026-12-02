# QFLIStudioN

[English](../README.md) | [简体中文](README.zh-CN.md) | 繁體中文

QFLIStudioN 是一款程式碼編輯器與學習社群，支援 Android、iOS、HarmonyOS、Windows、Linux 和 macOS。應用程式結合程式碼編輯、教學、討論、雲端專案和線上終端機。

## 螢幕截圖

![淺色主題的個人頁面](../docs/previews/profile-light.png)

更多預覽：[深色主題的個人頁面](../docs/previews/profile-dark.png)、[設定頁面](../docs/previews/settings-light.png)。預覽使用示範資料。

## 功能

- **依語言建立專案。** 從 20 個範本中選擇，例如 Python、Java、C++ 或 Markdown。編輯器會開啟範本檔案。專案名稱可以重複，顯示名稱也會與資料夾名稱分開保存。
- **程式碼編輯器。** 在分頁中開啟檔案、摺疊程式碼、搜尋及取代文字、跳至指定行、格式化檔案，並顯示程式碼縮圖。在設定中匯入 TextMate 主題和 VS Code 色彩檔。
- **執行與預覽。** 透過本機伺服器在瀏覽器中預覽 HTML。在電腦上，Python、Dart、Java、C 和 C++ 使用本機工具鏈。在 HarmonyOS 上安裝 QFLIJVMX 後，按下「執行」會將 Java 專案交給該應用程式。
- **兩種終端機。** 在本機沙箱中執行檔案指令。登入後，可在隔離的線上沙箱中執行其他指令。
- **雲端專案與 Git。** 雲端專案會儲存並同步至伺服器。本機專案支援提交、分支、合併、推送、拉取和複製儲存庫。
- **教學與討論。** 閱讀社群教學和討論、搜尋內容、按讚，並在樹狀留言串中回覆。你也可以發布文章，並加上最多五個標籤。
- **工具。** 搜尋五十多種工具，例如雜湊、Base64、JSON、JWT 和子網路計算器。將常用工具加入標記。
- **Agents。** 在同一個面板查看本機、Herdr 面板和已配對電腦上的 AI 工作階段。在設定中配對電腦，再開啟編輯器中的 Agents 面板。

## 支援平台

Android、iOS、HarmonyOS、Windows、Linux 和 macOS。

從 [GitHub Releases](https://github.com/azurekiln2333/qflistudio-next/releases) 下載安裝程式。

## 快速開始

1. 從 Releases 下載並安裝應用程式。
2. 開啟 **首頁**，點選 **新增專案**，再選擇語言。
3. 編輯範本檔案並點選 **儲存**。在電腦上按 Ctrl+S 或 Cmd+S。
4. 點選 **執行**，預覽或執行檔案。
5. 若要在 HarmonyOS 執行 Java，請安裝 QFLIJVMX。若要在手機上執行其他語言，請從 **個人頁面** 登入並開啟線上終端機。

## 隱私

本機專案儲存在你的裝置上。線上執行會將專案副本上傳至沙箱。副本會保留至工作階段結束。沙箱會在重設、逾時或連線中斷時清除副本。

雲端專案、社群、線上終端機和 AI 助理會向 `https://qfli.suanxiwanjie.cn` 傳送資料。AI 請求會包含你的提示詞和附加檔案的內容。

Android 僅要求網際網路存取權限。iOS 不要求資料權限。HarmonyOS 也會要求網路狀態和剪貼簿存取權限，方便你貼上程式碼。

## 不支援的功能

- Android 和 iOS 上的 Python、Java、C 和 C++ 僅能透過線上終端機執行。
- 在 HarmonyOS 上，只有安裝 QFLIJVMX 後，Java 才能透過 QFLI 應用程式執行。Python、C 和 C++ 使用線上終端機。
- 線上終端機不提供 Kotlin 或 C# 執行環境。
- 線上沙箱無法連線網際網路，因此不能下載套件。

## 相關專案

QFLIStudioN 與 11 款單一語言應用程式共用編輯器核心。每款應用程式都有獨立的儲存庫。

| 產品 | 語言或類型 | 儲存庫 |
| --- | --- | --- |
| QFLIStudio Core | 共用編輯器核心 | [qflistudio-core](https://github.com/azurekiln2333/qflistudio-core) |
| QFLIForge | C 和 C++ | [qflistudio-cpp](https://github.com/azurekiln2333/qflistudio-cpp) |
| QFLIWebForge | Web | [qflistudio-web](https://github.com/azurekiln2333/qflistudio-web) |
| QFLIPyFlow | Python | [qflistudio-python](https://github.com/azurekiln2333/qflistudio-python) |
| QFLIJVMX | Java | [qflistudio-java](https://github.com/azurekiln2333/qflistudio-java) |
| QFLIScript | Lua、JavaScript、TypeScript 和 Shell | [qflistudio-lua](https://github.com/azurekiln2333/qflistudio-lua) |
| QFLIDartWing | Dart | [qflistudio-dart](https://github.com/azurekiln2333/qflistudio-dart) |
| QFLIRustCore | Rust | [qflistudio-rust](https://github.com/azurekiln2333/qflistudio-rust) |
| QFLIGoShift | Go | [qflistudio-go](https://github.com/azurekiln2333/qflistudio-go) |
| QFLISQLab | SQL | [qflistudio-sql](https://github.com/azurekiln2333/qflistudio-sql) |
| QFLIJson | JSON | [qflistudio-json](https://github.com/azurekiln2333/qflistudio-json) |
| QFLINote | Markdown | [qflistudio-note](https://github.com/azurekiln2333/qflistudio-note) |

## 授權條款

QFLIStudioN 採用 GNU General Public License v3.0。請閱讀 [LICENSE](../LICENSE) 查看完整條款。

編輯器使用 MIT 授權的 [re_editor](https://github.com/azurekiln2333/qflistudio-core/blob/main/vendor/re_editor/LICENSE) 和 [xterm](https://github.com/azurekiln2333/qflistudio-core/blob/main/vendor/xterm/LICENSE) 套件。共用核心套件中的 Roboto Mono 字型採用 [SIL Open Font License 1.1](https://github.com/azurekiln2333/qflistudio-core/blob/main/assets/fonts/roboto_mono/OFL.txt)。應用程式內的 **關於** 頁面會列出所有開放原始碼授權。

開發者文件：[docs/development.md](../docs/development.md)
