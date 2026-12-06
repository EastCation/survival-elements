# 生存要素开发者文档

**生存要素（Survival Elements）** 是面向 Minecraft **26.3** 的生存向模组，同时支持 **Fabric** 与 **NeoForge**。本页面向扩展开发者，介绍可用的扩展方式、数据与配置位置，以及各模块的行为约定。

!!! info "玩家安装说明"
    普通玩家请直接从 [GitHub Releases](https://github.com/EastCation/survival-elements/releases) 或 [Modrinth](https://modrinth.com/mod/survival-elements) 下载对应加载器的 JAR。当前版本为 **1.0.0**。

## 环境要求

| 项目 | 版本 |
| --- | --- |
| Minecraft | 26.3 |
| Java | 25+ |
| Fabric Loader | 0.20.1+ |
| Fabric API | 0.167.0+26.3 |
| NeoForge | 26.3.0.119+ |
| Architectury API | 22.1.7+ |
| Mod Menu（Fabric，可选） | 21.0.1+ |

Fabric 需要 Fabric API 与 Architectury API；NeoForge 只需要 Architectury API。专用服务器安装对应加载器的服务端 JAR 即可。

## 扩展方式

| 方式 | 适用场景 | 文档 |
| --- | --- | --- |
| ZIP 扩展包 | 资源、数据包、配置与 JavaScript 脚本，不重新编译模组 | [ZIP 扩展包](addons.md) |
| JavaScript API | 在 ZIP 内注册附魔、HUD、群系效果、热源和移动回调 | [ZIP 扩展包](addons.md#javascript-api) |
| Java API | 独立的 Fabric / NeoForge 模组在初始化阶段注册内容 | [Java API](java-api.md) |
| 倒下的树模块 | 调整内置倒树模块的触发、伤害与连锁行为 | [倒下的树](falling-trees.md) |

## 配置文件

所有配置都位于游戏目录的 `config/survival-elements/`。单人游戏中客户端设置页与这里操作的是同一份文件；专用服务器请直接编辑服务器实例下的文件。

| 文件 | 内容 |
| --- | --- |
| `config.json` | HUD 显示项与兼容模式 |
| `addons.json` | ZIP 扩展的禁用列表与加载顺序 |
| `falling_trees.json` | 倒下的树模块开关与行为 |

`config.json` 的默认内容：

```json
{
  "compatibility_mode": false,
  "show_temperature": true,
  "show_humidity": true,
  "show_sanity": true,
  "show_luck": true
}
```

`compatibility_mode` 开启后，生命、饥饿、护甲和氧气保留原版显示，SE 只绘制温度、湿度、理智和幸运；关闭后由 SE 接管全部八项状态。该选项适合与其他修改 HUD 的模组共存。

`falling_trees.json` 的字段见 [倒下的树](falling-trees.md#配置)。

## 模块概览

### 体温与湿度

群系、天气、时间、海拔、方块热源和装备共同影响体温；过冷或过热会造成伤害。湿度随降雨、游泳和炎热环境变化，并影响体温变化速度。扩展可以通过 JavaScript 或 Java API 注册群系效果与热源。

### 理智

黑暗、夜晚、怪物、洞穴和睡眠影响理智。理智过低会出现视野与音效干扰，睡眠可以恢复理智。灵魂附魔与灵魂疾行会消耗或恢复理智。

### 幸运

原版幸运值映射为 SE 幸运（中性值 50），影响矿石、生物和钓鱼掉落。幸运护符与幸运药水可以提供帮助。

### 灵魂附魔

灵魂附魔台用理智和经验为装备追加一级附魔。服务端会校验物品、理智与等级，兼容原版附魔上限；附魔列表由服务端下发，扩展可以注册新的可附魔条目。

### 生存 HUD

生命、饥饿/饱食、护甲、氧气、温度、湿度、理智与幸运条。兼容模式下生命、饥饿、护甲、氧气保留原版显示。

### 倒下的树

玩家用工具破坏自然树最底部的原木时，整棵树绕树桩倒下，落地后才生成掉落物。爆炸、活塞、命令和自然生成都不会触发，玩家建造的木质结构不会被推倒。详见 [倒下的树](falling-trees.md)。

## 从源码构建

```powershell
$env:JAVA_HOME='<JDK 25 路径>'
gradle build
```

产物位于 `fabric/build/libs/` 与 `neoforge/build/libs/`。

## 链接

- 源码与问题反馈：[EastCation/survival-elements](https://github.com/EastCation/survival-elements)
- 版本下载：[GitHub Releases](https://github.com/EastCation/survival-elements/releases) · [Modrinth](https://modrinth.com/mod/survival-elements)
- 扩展包示例与脚本：见 [ZIP 扩展包](addons.md)
