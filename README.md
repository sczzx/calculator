# 计算器 Calculator

大按键护眼、语音报数、双层历史记录的离线计算器 — 安卓 APK + 苹果网页版 / A large-key, eye-friendly offline calculator with voice readout and two-layer history — Android APK + iPhone web version.

[![Version](https://img.shields.io/badge/Version-v3.5-blue)](https://github.com/sczzx/calculator/releases/tag/v3.5) [![License](https://img.shields.io/badge/License-MIT-green)](LICENSE) ![Platform](https://img.shields.io/badge/Platform-Android%20APK%20%7C%20iPhone%20Web-lightgrey) ![Size](https://img.shields.io/badge/Size-~394%20KB-orange) ![Offline](https://img.shields.io/badge/Offline-No%20Ads-brightgreen)

## 🚀 快速开始 Quick Start

| 🤖 安卓 Android | 🍎 苹果 iPhone / iPad |
|---|---|
| [👉 下载安装包 Download APK](https://github.com/sczzx/calculator/releases/download/v3.5/calculator-v3.5.apk) | [👉 打开网页版 Open Web Version](https://muse.ai/s/ji-suan-qi-ut7xfgxkxkxpvxsxy/a0uCLSXe0L0_Ci4N1jEHhMqGmevJNxAU3tngaVEstnk) |
| 离线安装，约 394 KB / Offline install, ~394 KB | Safari 打开，添加到主屏幕 / Open in Safari, Add to Home Screen |

小白请看下面对应平台的详细 5 步操作（安卓 / 苹果分开）。/ Beginners: see the detailed 5-step instructions for your platform below (Android and Apple are separate).


当前公开源码对应安卓版 **3.5**（versionCode 20）。Current public source: Android **3.5** (versionCode 20).<br><br>**中文介绍**：原生安卓计算器，大按键护眼、语音报数可开关、历史记录两层存档 100 条、完全离线无广告不收集数据、约 394KB 老手机流畅、双重算法核对。欢迎大佬修改优化。<br><br>**English Introduction**: A native Android calculator with large eye-friendly keys, optional voice readout, two-layer history (100 saved entries), fully offline with no ads and no data collection, about 394KB and smooth on old phones, with dual-algorithm verification. Welcome to modify & improve / Contributions welcome.<br><br><h2>📑 目录 Table of Contents</h2><ul><li>🚀 快速开始 Quick Start</li><li>✨ 为什么用它 Why Use It</li><li>🧮 功能 Features</li><li>🤖 安卓 Android 安装包 APK</li><li>🍎 苹果 iPhone / iPad 网页版 Apple Web Version</li><li>📝 说明 Notes / 🔒 隐私政策与免责声明 Privacy Policy & Disclaimer</li><li>🗂️ 源码结构 Source Layout</li><li>🔨 构建 Build</li><li>📝 版本记录 Changelog</li><li>🤝 欢迎大佬修改优化 Welcome to Modify & Improve / Contributions Welcome</li><li>📄 许可证 License</li><li>⚠️ 免责声明 Disclaimer

一个原生安卓计算器（Java 单 Activity + 独立计算引擎），为长辈和日常记账场景设计：
大按键、护眼配色、语音报数、历史记录分色显示。完全离线、**无联网、无广告**，只申请一个声音调节权限
（`MODIFY_AUDIO_SETTINGS`，用于报数音量与扬声器外放，不能录音），
数据只保存在本机。安卓 8.0（API 26）以上可安装。

<h2>✨ 为什么用它 Why Use It / 优点 Highlights</h2><p><em>English: Two-layer history that is hard to lose, privacy-first and fully offline, tiny (~394KB), large eye-friendly keys, optional voice readout, dual-algorithm verification, and MIT open source — welcome to modify & improve.</em></p>

- **历史记录两层，不怕丢**：显示屏纸带随算随看，展开存档保存 100 条，带编号和时间，可加备注、按编号跳转定位；清空只清显示屏，存档还在。
- **隐私放心**：完全离线、无联网无广告、不收集数据；只申请一个声音调节权限，不能录音，数据只存本机。
- **安装包小**：约 394KB，秒装不占空间，老手机也流畅。
- **简洁好用**：大按键护眼，老人日常记账友好，打开就能算。
- **语音报数，自由开关**：大声清晰，边算边听不易错；顶部一键开/关语音，音量可调到免提最大，关掉就安静算。
- **结果可靠**：双重算法核对，一致才显示。
- **开源可改**：MIT 开源，欢迎大佬逆向修改优化，欢迎 Fork。Welcome to modify & improve / Contributions welcome.

<h2>🧮 功能 Features</h2><p><em>English: Basic and scientific operations, dual verification (recursive descent + Reverse Polish Notation), two-layer history with notes and jump-by-number, clear display, and optional voice readout.</em></p>

- 四则运算、括号、百分、平方/立方、开根 √ / 立方根 ∛（先符号后数字）、次方、
  倒数、正负、Ans、00；科学面板：deg/rad、sin/cos/tan、π、1/2、2倍、3倍。
- **双重核对**：递归下降与逆波兰（调度场）两套独立算法各算一遍，
  结果一致才显示和保存，不一致报错拦截；结果保留 5 位小数，没按等号实时预览。
- 历史两层：显示屏纸带左对齐、数字组循环分色、编号+时间小字（早/中/晚/夜）；
  展开存档默认保存 100 条（设置里可改 0–100），清空只清显示屏纸带；
  长按条目 4 秒添加备注；编号键输入编号可跳转定位到对应历史。
- 显示：等号后结果不带千位逗号（免误判），数字与运算符号之间半个空格；
  当前计算区抬高一行，算式靠右下、空白在上方。
- 滑动：下滑显示屏随手指扩大、键盘下沉，上滑慢慢恢复，松手吸附到
  正常/扩大/全屏三档；整屏区域可滑，历史列表滚动不冲突。
- 语音报数（系统 TTS，简体中文 / 繁體中文（台灣）/ English），
  设置里可调音量 0–100%（拉满为免提外放最大响度，带实时试听）；
  含三星等机型声音优化（单一音量控制、系统音量键即时生效、语速与中文语音回退），
  设置里有“声音调节授权 / 系统声音设置”入口。
- 太极图标切换科学面板（底部旋转特效）、声音开关特效（顶部声波扩散/收回）。
- 设置自动保存：应用昵称与图标（可应用到桌面图标/快捷方式）、语言、数字顺序、
  存档条数、背景（渐变/纯色/自定义选色或上传图片/舒适暖色/明暗）、编号表情等。

<h2>🔨 构建 Build</h2><p><em>English: Build instructions are below; an Android SDK is required.</em></p>

需要 JDK 17 和安卓 SDK（build-tools 34.0.0、platform android-34）。
设置好 `ANDROID_SDK_ROOT`（或 `ANDROID_HOME`）后运行：

```bash
bash 构建安装包.sh
```

脚本走 aapt2 → javac → d8 → zipalign → apksigner 流程，
在项目根目录生成 `计算器.apk`。首次运行会在 `私有/` 目录自动生成你自己的
签名密钥和随机密码——**该目录已被 .gitignore 排除，切勿上传或分享**；
以后更新应用必须复用同一密钥并递增 versionCode，否则无法覆盖安装。

逻辑自检（749 项：计算含 600 个随机表达式模糊测试、手势判定、语音音量映射等）：

```bash
javac -encoding UTF-8 -d /tmp/calc-test \
  源码/java/com/example/calculator/Calc.java \
  源码/java/com/example/calculator/GestureLogic.java \
  源码/java/com/example/calculator/ExprWrap.java \
  自检/LogicTest.java
java -cp /tmp/calc-test com.example.calculator.LogicTest
```

<h2>📝 说明 Notes</h2><p><em>English: Notes on precision, display and usage are below.</em></p>

- 包名已改为示例 `com.example.calculator`，发布自己的版本前请改成你自己的包名。
- 公开源码包不含作者个人照片：默认背景是金黄色渐变占位图
  （`源码/res/drawable/bg_rice.xml`）。想用自己的照片作背景，
  把图片放到 `源码/res/drawable-nodpi/bg_rice.jpg` 并删除占位文件即可；
  应用内也可以在设置里上传任意图片作背景。

<h2>🔒 隐私政策与免责声明 Privacy Policy & Disclaimer</h2><p><em>English: No data is collected; everything stays on your device. Use at your own risk, and modified versions are the modifier's responsibility. Please keep the MIT license.</em></p>

- 本应用离线运行，不收集、不上传任何个人数据；历史记录、设置和上传的图片
  只保存在本机，卸载应用即删除。语音报数使用系统 TTS 服务；唯一权限 `MODIFY_AUDIO_SETTINGS` 只用于调节
  报数音量与扬声器外放，不能录音、不能监听通话。
- 计算结果经双重核对，但仅供参考；重要金额请自行复核。
  **欢迎大佬及用户自行反向/逆向修改本应用（Welcome to modify & improve / Contributions welcome），但修改后出现的问题、数据丢失或计算错误
  由用户自行负责，开发者不承担责任。**

<h2>📄 许可证 License</h2><p><em>English: MIT License — please keep the license and attribution.</em></p>

MIT License，见 [LICENSE](LICENSE)（可自行更换）。


## 🤖 安卓 Android 安装包 APK

安卓手机直接下载安装包，装好就能离线用，不用联网、不用注册。安装包很小，只有约 394 KB。
*Android phones: download the install package directly. Once installed it works fully offline — no internet, no sign-up. The package is tiny, only about 394 KB.*

**👉 点这里下载安卓安装包 Tap here to download the Android APK:** https://github.com/sczzx/calculator/releases/download/v3.5/calculator-v3.5.apk

**小白一步一步操作：**
*Step by step for beginners:*

1. 点上面的下载链接，等它下载完（文件名 calculator-v3.5.apk）。
   *Tap the download link above and wait for it to finish (file name: calculator-v3.5.apk).*
2. 点下载好的文件，开始安装。
   *Tap the downloaded file to start installing.*
3. 如果手机弹出「未知来源 / 未知应用」提示，点「允许」或「仍然安装」——这是安卓对浏览器下载应用的正常提醒。
   *If your phone shows an "unknown source / unknown apps" warning, tap "Allow" or "Install anyway" — this is Android's normal warning for apps downloaded from a browser.*
4. 装好后回到桌面，点「计算器」图标就能算，断网也能用。
   *After installing, go back to your home screen and tap the 计算器 icon to calculate — it works offline too.*
5. 以后有新版本，下载新安装包直接覆盖安装就行，历史记录不会丢。
   *For future versions, just download the new package and install over the old one — your history stays.*

> 注意：安卓版是离线安装包；苹果版是网页链接，两者分开，安卓用户不用苹果链接，苹果用户不用下载 APK。
> *Note: The Android version is an offline APK; the Apple version is a web link. They are separate — Android users don't need the Apple link, Apple users don't need the APK.*

### 🍎 苹果 iPhone / iPad 网页版 Apple Web Version

苹果手机没有安卓那样的安装包，用网页版就行，不用下载、不用注册。
*Apple phones don't use install packages like Android. Just use the web version — no download, no sign-up.*

**👉 打开计算器网页版 Open the web calculator:** https://muse.ai/s/ji-suan-qi-ut7xfgxkxkxpvxsxy/a0uCLSXe0L0_Ci4N1jEHhMqGmevJNxAU3tngaVEstnk

**小白一步一步操作（把计算器放到手机桌面，像 App 一样用）：**
*Step by step for beginners (put the calculator on your home screen, use it like an app):*

1. 用苹果自带的 **Safari 浏览器** 打开上面的链接。
   *Open the link above in Apple's built-in **Safari** browser.*
2. 点屏幕最下面中间的 **分享按钮**（一个方框、上面有个向上的箭头 ⬆️）。
   *Tap the **Share button** at the bottom center (a square with an arrow pointing up).*
3. 在弹出的菜单里往下滑，找到并点 **「添加到主屏幕」**。
   *Scroll down in the menu and tap **"Add to Home Screen"**.*
4. 点右上角 **「添加」**。
   *Tap **"Add"** in the top-right corner.*
5. 回到手机桌面，就会看到一个 **计算器图标**，以后点它就能直接算，跟 App 一样。
   *Go back to your home screen — you'll see a **calculator icon**. Tap it anytime to calculate, just like an app.*

> 注意：网页版需要联网打开；安卓版是离线安装包，两者分开，苹果用户不用下载 APK，安卓用户不用这个链接。
> *Note: The web version needs internet to open. The Android version is an offline APK. They are separate — Apple users don't need the APK, Android users don't need this link.*





<h2>🗂️ 源码结构 Source Layout</h2><p><em>English: Main source files and what each one does are listed below.</em></p>

- README.md、LICENSE、.gitignore、构建安装包.sh 在仓库根目录
- 源码/AndroidManifest.xml、源码/java/com/example/calculator/（Java 源码）、源码/res/（drawable、mipmap-anydpi-v26、values 资源）
- 自检/LogicTest.java

<h2>🔨 构建 Build</h2><p><em>English: Build instructions are below; an Android SDK is required.</em></p>

见根目录 构建安装包.sh。签名密钥与密码不要提交到仓库（见 .gitignore）。

<h2>🤝 欢迎大佬修改优化（MIT 开源）Welcome to Modify & Improve / Contributions Welcome</h2>

👉 贡献指南 Contributing guide: [CONTRIBUTING.md](CONTRIBUTING.md)
<p><em>English: Contributions are welcome — feel free to fork, reverse-engineer, modify and improve. Please keep the MIT license and attribution.</em></p>

本项目 MIT 开源，欢迎 Fork、修改、优化（Welcome to fork, modify & improve / Contributions welcome）；请保留 LICENSE 协议。修改后版本由修改者自行负责（免责），原作者不对修改版的问题负责。

<h2>📝 版本记录 Changelog</h2><p><em>English: Version history is listed below.</em></p>

- v3.5（2026-12-26）：当前版，Release 附件为安卓 计算器.apk。以后每版单独 Release 发布，旧版保留不删除，方便按时间找回原版。
