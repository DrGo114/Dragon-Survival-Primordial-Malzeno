# 原初爵银龙 · Primordial Malzeno

**Dragon Survival（龙之生存）扩展模组** · 1.0.0 · 作者 / Author **DrGo**

[中文](#zh) · [English](#en) · [制作与鸣谢 / Credits](Credits.md)

<a id="zh"></a>

## 中文

### 下载和游玩前请先阅读

我喜欢《怪物猎人》里的原初爵银龙，也想知道，如果能在 Minecraft 里从一头幼龙开始成长，亲自用翼刃战斗，会是什么感觉？这个模组就是从这个念头开始的。

这是一个由个人独立开发、免费提供的非商业同人项目，基于 Dragon Survival 制作。项目与 CAPCOM、Dragon Survival 开发团队及相关玩家社区没有官方隶属或合作关系，也不代表他们的立场。

下载前，有三件事想先告诉你。

- **双形态。** 你可以用古龙的姿态挥动翼刃，也可以化身为身着蓝金服饰的龙娘，交替使用月光剑和残日刀，用镜花双钩招架反击。两种形态各有自己的招式与战斗节奏。
- **原创玩法。** 灵感来自 CAPCOM《怪物猎人》系列的原初形态爵银龙。平衡值、龙脉和形态切换构成了这套战斗系统。技能、数值、规则和美术表现会与原作及龙之生存的其他龙种有所不同。
- **AI 辅助开发。** 开发过程中使用了生成式 AI 和 AI Agent，辅助编写、生成或修改部分代码、模型、贴图、动画及其他素材。分工见[制作与鸣谢](Credits.md#zh)。

这些都是项目既定的创作选择。如果你对龙娘造型、玩法改编或 AI 辅助创作有所保留，请根据自己的偏好决定是否下载。

### 选择版本与安装

**一般玩家请选择 Native。** 只有使用完整化龙 1.4 整合包时，才选择实验性适配版。

发布后请从 GitHub Releases 下载对应的 JAR。源码压缩包仅供开发。参见[更新记录](CHANGELOG.md)。

| 版本 | 安装文件 | 测试环境 |
| --- | --- | --- |
| Native · 主要维护 | `malzeno-1.0.0-native.jar` | Minecraft 1.21.1、NeoForge 21.1.264、Dragon Survival 2.0.74、GeckoLib 4.9.3 |
| 化龙 1.4 · 实验性适配 | `malzeno-1.0.0-beloong-1.4.jar` | 完整的 BeLoong 1.4 整合包 |

1. 关闭游戏。升级前请备份存档，并将旧版爵银龙 JAR 移出 `mods`。
2. 确认已安装对应前置或整合包，将上表中**一个** JAR 放入该游戏实例的 `mods` 文件夹。游戏所需数据已打包，无需另装 `Malzeno-CB-Datapack`。
3. 启动游戏，在祭坛选择「原初爵银龙」。龙娘通过游戏内技能变形进入，祭坛只有龙形态可选。

两版在模组列表中的内部版本号为 `1.0.0`。两个版本的成长和数值配置有差异，反馈时请注明使用的是哪一版。

### 问题反馈与本地诊断

欢迎反馈单人或联机异常、模组兼容性、性能、战斗手感、数值平衡、模型、贴图、动画、特效和音效问题，也欢迎具体的玩法建议。

遇到能重复出现的问题时，可以这样收集日志。

1. 打开「技能配置面板」，开启「诊断探针」。窗口较小时可用鼠标滚轮、右侧金色滑块或 Page Up / Page Down 翻看。
2. 关闭面板，复现问题，记下时间，再回到面板关闭探针。探针默认关闭，离开世界或断开连接时自动关闭。
3. 打开当前实例的 `logs/malzeno-diag.log`，从最近一条 `Session` 开始截取相关片段。探针只在本地记录，不会自动上传。公开分享前请检查个人信息。

日志包含版本、动画、变形、技能与卡顿采样。文件以追加方式写入，达到约 4 MiB 后停止。再次开启时，接近上限的文件会移至 `logs/malzeno-diag.previous.log`，替换上一次备份。请及时保存所需片段。游戏的常规警告和错误仍可在 `logs/latest.log` 中查看。

单机日志可包含集成服务端事件。多人游戏中，探针只控制你自己的客户端。独立服务端出现问题时，请联系服主核对同一时段的服务端日志。

**反馈时请附上**游戏、加载器、前置与模组版本，单人或联机环境，当前形态和成长阶段，复现步骤、预期结果、实际表现及发生时间。可以通过项目的 GitHub Issues（如已开放）或发布页联系作者。

欢迎不同意见。作者会根据项目方向决定后续改动，不承诺因个人偏好移除核心设计。涉及人身攻击、骚扰或恶意引战的内容可能不会得到回复。

### 从源码构建

两个版本目录都包含 `src`、开发数据包 `Malzeno-CB-Datapack`、构建工具及文档。准备好 Python 3.11+、JDK 21 和对应版本的本地依赖。构建脚本会按各目录的 `tools/*-classpath.lock.json` 查找并校验依赖。

示例使用 Windows PowerShell，假设 `JAVA_HOME` 指向 JDK 21。可先运行 `python tools/check_release.py` 检查两版配方、数据包和翻译键。两版都构建后加 `--jars` 检查产物。依赖文件名和目录须与锁文件一致，脚本不会自动下载前置。

在仓库根目录执行所需版本的命令。将示例中的 `--game` 改为包含 `libraries` 和 `versions` 的 Minecraft 根目录，将 `--jdk-bin` 改为 JDK 21 的 `bin` 目录。

```powershell
# Native
python native/build.py --game "$env:APPDATA\.minecraft" --jdk-bin "$env:JAVA_HOME\bin"

# BeLoong 1.4
python beloong-1.4/build.py --game "$env:APPDATA\.minecraft" --jdk-bin "$env:JAVA_HOME\bin"
```

### 源码、美术资产与转载

本项目公开源码及原创美术资产，限非商业使用。在作者有权授权的范围内，欢迎免费下载、分享、学习、研究、修改代码和美术、创作衍生作品，或收录于免费非商业整合包。

- 转载或再发布时，请保留项目名称、原作者与贡献者署名、来源和可用的原始链接、许可全文及第三方权利声明。修改版须注明改动。
- 请免费提供所发布版本中本项目部分的对应源码、配置和构建说明，或提供有效的免费获取链接，并延续相同条件。
- 未经相关权利人许可，禁止付费分发、出售资产、商业性再发布或其他营利性使用。

中英双语条款与使用示例见[项目许可](LICENSE)，另请参阅[第三方内容说明](THIRD_PARTY_NOTICES.md)。《怪物猎人》系列、原初形态爵银龙及相关角色、世界观、商标、音乐、音效和其他第三方内容归各自权利人所有，须遵守各自的授权条件。本项目不主张拥有这些权利，也不代表已获官方授权或有权转授。

使用者应依法对自己的使用和传播行为负责。如权利人对项目内容有异议，请通过发布页联系作者处理。

### 写在最后

这是我第一次把对《怪物猎人》、Minecraft 和龙类幻想的喜爱，做成一款能和大家分享的模组。也是我第一次把传统游戏开发流程和 AI 辅助创作结合起来，走完这样一段旅程。

感谢每一位下载、游玩、参与测试和认真提出建议的朋友。希望你也能享受第一次攒满六枚龙脉，打出「灭亡之歌」的那一刻。

**为爱发电，自由创作，快乐游戏。**

---

<a id="en"></a>

## English

[中文](#zh) · [Credits](Credits.md#en)

### Please read before downloading

I love Primordial Malzeno in *Monster Hunter*. I wanted to know what it would feel like to grow up as one in Minecraft, starting as a hatchling and learning to fight with my own wing blades. That question became this mod.

Primordial Malzeno is a free, noncommercial fan project I developed independently as an add-on for Dragon Survival. It has no official affiliation or partnership with CAPCOM, the Dragon Survival team, or their communities. It does not speak for them.

Here are three things to know before you play.

- **Two forms.** Fight with your wing blades as an elder dragon, or transform into an anime-style dragon maiden. In maiden form, alternate between the Moonlight Sword and Setting Sun Blade, then parry and counter with the Mirror Blossom Hooks. Each form has its own moves and rhythm.
- **Original mechanics.** CAPCOM’s Primordial Malzeno inspired the design. Combat revolves around Balance, Dragon Veins, and switching forms. Expect differences in abilities, stats, rules, and visuals from both *Monster Hunter* and the other dragons in Dragon Survival.
- **AI-assisted development.** I used generative AI and AI agents to help create and edit portions of the code, models, textures, animations, and other assets. See [Credits](Credits.md#en) for the breakdown.

These are deliberate creative choices. Please consider whether the character design, gameplay changes, and use of AI are right for you before downloading.

### Choose a build and install

**Choose Native for a standard Dragon Survival installation.** Use the experimental BeLoong build only with the complete BeLoong 1.4 modpack.

Once published, download the JAR for your installation from GitHub Releases. Source archives are for development. See the [changelog](CHANGELOG.md).

| Build | File | Test environment |
| --- | --- | --- |
| Native · primary | `malzeno-1.0.0-native.jar` | Minecraft 1.21.1, NeoForge 21.1.264, Dragon Survival 2.0.74, GeckoLib 4.9.3 |
| BeLoong 1.4 · experimental | `malzeno-1.0.0-beloong-1.4.jar` | Complete BeLoong 1.4 modpack |

1. Close Minecraft. Before upgrading, back up your worlds and move any older Malzeno JAR out of `mods`.
2. Install the dependencies or modpack for your chosen build. Place **one** Malzeno JAR in that instance’s `mods` folder. The JAR includes the game data. You can leave the development folder `Malzeno-CB-Datapack` in the repository.
3. Launch Minecraft and choose Primordial Malzeno at the altar. Only the dragon form appears there. Use the transformation ability in game to enter maiden form.

Both builds appear as `1.0.0` in the mod list. Growth and combat balance differ between builds, so please specify which one you use when reporting an issue.

### Feedback and local diagnostics

I welcome reports on single-player and multiplayer issues, compatibility, performance, combat feel, balance, models, textures, animation, visual effects, and audio. Specific ideas for new features are welcome too.

If you can reproduce a problem, a short log helps.

1. Open **Skill settings** and turn on **Diagnostics**. In a small window, use the mouse wheel, drag the gold scrollbar, or press Page Up or Page Down.
2. Close the panel, reproduce the problem, and note the time. Reopen the panel and turn Diagnostics off. It starts off by default and switches off automatically when you leave a world or disconnect.
3. Open `logs/malzeno-diag.log` in your game instance. Copy the relevant lines starting at the latest `Session` marker. Logs stay on your computer. Nothing is uploaded automatically. Check for personal information before posting.

The log records versions, animations, transformations, abilities, and timing spikes. Recording stops when the file reaches about 4 MiB. When you turn Diagnostics back on, a nearly full file moves to `logs/malzeno-diag.previous.log`, replacing the previous backup. Save any excerpts you need. Regular warnings and errors still appear in `logs/latest.log`.

Single-player logs can include integrated server events. In multiplayer, the switch controls only your client. For dedicated server issues, ask the server administrator to check the server logs for the same time period.

**Please include** the game, loader, dependency and mod versions, whether you were playing alone or online, your form and growth stage, steps to reproduce, expected and actual results, and the time of the incident. Use GitHub Issues if enabled, or contact me through the project’s download page.

I welcome different opinions and will decide which changes fit the project. Personal preferences alone may not lead to changes to core features. I may decline to respond to personal attacks, harassment, or deliberate attempts to provoke arguments.

### Build from source

Each build directory contains `src`, the development data pack `Malzeno-CB-Datapack`, build tools, and documentation. You need Python 3.11+, JDK 21, and the local dependencies for your build. The scripts locate and verify them against the corresponding `tools/*-classpath.lock.json` file.

The examples use Windows PowerShell with `JAVA_HOME` set to JDK 21. Run `python tools/check_release.py` to check recipes, data packs and translation keys. Add `--jars` once you have built both versions. Dependency paths must match the lock files. The scripts do not download dependencies.

From the repository root, run the command for your build. Replace the example paths with your Minecraft root containing `libraries` and `versions` for `--game`, and the JDK 21 `bin` directory for `--jdk-bin`.

```powershell
# Native
python native/build.py --game "$env:APPDATA\.minecraft" --jdk-bin "$env:JAVA_HOME\bin"

# BeLoong 1.4
python beloong-1.4/build.py --game "$env:APPDATA\.minecraft" --jdk-bin "$env:JAVA_HOME\bin"
```

### Source, artwork, and redistribution

The source and original artwork are available for noncommercial use. For material the author has the right to license, you may download, play, share, study, modify the code and artwork, make derivative works, and include the mod in free noncommercial modpacks.

- Keep the project name, author and contributor credits, source information, available original links, full license, and third-party notices. Identify your changes in modified releases.
- Provide the corresponding source, configuration, and build instructions for this project’s portion of the distributed version, free of charge or through a working free link. Keep the same terms for that portion and your changes to it.
- Paid distribution, asset sales, commercial rereleases, and other for-profit uses require permission from the relevant rights holders.

See the [project license](LICENSE) and [third-party notices](THIRD_PARTY_NOTICES.md) for the bilingual license, practical examples and third-party rights information. *Monster Hunter*, Primordial Malzeno, related characters, settings, trademarks, music, sound effects, and other third-party material belong to their respective rights holders and remain subject to their own terms. This project claims no ownership, official authorization, or right to sublicense those works.

You are responsible for how you use and distribute the project under applicable law. Rights holders with concerns can contact me through the project’s download page.

### A final note

This is my first time turning my love of *Monster Hunter*, Minecraft, and dragons into a mod I can share with others. It’s also my first time taking a project this far with a mix of traditional game development and AI-assisted tools.

Thank you to everyone who downloaded the mod, played it, tested it, or took the time to offer thoughtful feedback. I hope you enjoy that first moment when all six Dragon Veins light up and you unleash **Song of Ruin**.

**Made for the love of it. Create freely. Have fun playing.**
