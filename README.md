# XiYingArmory · 曦荧武库技能插件 1.1.1

**插件作者：xxhh**

曦荧服自研的独立武库技能插件。负责 26 件五星武库装备的主动/被动技能、召唤物与技能冷却，并通过 `XiYingBoss` 的 `WeaponGate` / `Window` 共享冷却表与 Boss 一侧的武器特效（长弓、战弩、壁垒、羽翼、断空等）联动，避免同一把武器的技能被重复触发或叠加冷却（作者 xxhh）。

## 功能概览

- **依赖**：`XiYingBoss`（必需，提供 `com.xiying.boss.WeaponGate` 及共享冷却实现）；软依赖 `XiYingDungeon`、`LuckyPray`。
- **26 件五星武器技能**（与 `LuckyPray` 的 `xiying_armory` 武库池发放的 SNBT 物品对应）：
  战弩、长弓、壁垒、羽翼、断空、破晓、噬魂、寂灭、永夜、时序、万象、镜花、封魔、逆鳞、命运、碎星、沧澜、引力、神机、无间、圣裁、血狱、影刃、造物、百鬼、天罚。
- **引力（钓鱼竿）**：潜行收竿触发 14 格黑洞，3 秒后坍缩（按代码中的体积/伤害节奏结算）；钩住方块收竿正常牵星。
- **共享冷却**：`WeaponGate.cast/charge/summon` 统一走 `Window` 的按玩家冷却表；击杀减冷却、重置与清理均经同一入口，避免多插件各自计时。
- **双端一致**：全部基于 Bukkit/Paper API，无 NMS；Java 与基岩（Geyser）共用同一套技能。

## 命令

本插件不添加独立玩家命令；武器技能由手持对应物品触发（左键/右键/潜行右键/收竿等），菜单与详情由 `CommandPanels` 面板展示。

## 构建

需要 JDK 27（`--release 25`）、Purpur API 26.1.2 `libraries` 以及 `XiYingBoss-0.13.4.jar`（提供 `com.xiying.boss.WeaponGate`）。默认从 `..\XiYingBoss\jars\XiYingBoss-0.13.4.jar` 读取，可用 `-BossJar` 指定。

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\build.ps1 -Server "C:\XiYingTest" -Jdk "C:\Program Files\Java\jdk-27.0.1.0.3" -BossJar "..\XiYingBoss\jars\XiYingBoss-0.13.4.jar"
```

## 目录结构

```text
XiYingArmory/
├── src/xy/armory/Armory.java   插件源码
├── plugin.yml                 插件描述（1.1.1）
├── legacy.txt / skills.txt    技能说明与旧条目对照文本
├── build.ps1                  构建脚本
├── jars/XiYingArmory.jar      预编译 JAR（与线上一致）
└── README.md
```

## 作者

xxhh
