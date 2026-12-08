# 生存要素开发者文档

**生存要素（Survival Elements）** 是面向 Minecraft **26.4** 的生存向模组，同时支持 **Fabric** 与 **NeoForge**。本页面向扩展开发者，介绍可用的扩展方式、数据与配置位置，以及各模块的行为约定。

!!! info "玩家安装说明"
    普通玩家请直接从 [GitHub Releases](https://github.com/EastCation/survival-elements/releases) 或 [Modrinth](https://modrinth.com/mod/survival-elements) 下载对应加载器的 JAR。当前版本为 **1.3.0**。

## 环境要求

| 项目 | 版本 |
| --- | --- |
| Minecraft | 26.4 |
| Java | 25+ |
| Fabric Loader | 0.20.1+ |
| Fabric API | 0.169.2+26.4 |
| NeoForge | 26.4.0.0-beta+ |
| Architectury API | 22.1.7+ |
| Celestia's Setting Screen | 0.1.1+ |
| Mod Menu（Fabric，可选） | 22.0.0-beta.2+ |

Fabric 需要 Fabric API、Architectury API 与 Celestia's Setting Screen；NeoForge 需要 Architectury API 与 Celestia's Setting Screen。专用服务器安装对应加载器的服务端 JAR 和 Celestia's Setting Screen 即可。设置界面本身由 Celestia's Setting Screen 提供，生存要素只向它注册自己的分类。

## 扩展方式

| 方式 | 适用场景 | 文档 |
| --- | --- | --- |
| ZIP 扩展包 | 资源、数据包、配置与 JavaScript 脚本，不重新编译模组 | [ZIP 扩展包](addons.md) |
| JavaScript API | 在 ZIP 内注册附魔、HUD、群系效果、热源和移动回调 | [ZIP 扩展包](addons.md#javascript-api) |
| Java API | 独立的 Fabric / NeoForge 模组在初始化阶段注册内容 | [Java API](java-api.md) |
| 官方食物腐烂扩展 | 食物随时间变质，肉类变腐肉，冰窖延缓腐烂 | [ZIP 扩展包](addons.md) |
| 倒下的树模块 | 调整内置倒树模块的触发、伤害与连锁行为 | [倒下的树](falling-trees.md) |

## 配置文件

所有配置都位于游戏目录的 `config/survival-elements/`。单人游戏中客户端设置页与这里操作的是同一份文件；专用服务器请直接编辑服务器实例下的文件。

| 文件 | 内容 |
| --- | --- |
| `config.json` | HUD 显示项与兼容模式 |
| `mechanics.json` | 食物腐烂、体温、冰窖、冷藏、理智与幸运的总开关 |
| `addons.json` | ZIP 扩展的禁用列表与加载顺序 |
| `falling_trees.json` | 倒下的树模块开关与行为 |

`config.json` 的默认内容：

```json
{
  "compatibility_mode": false,
  "show_temperature": true,
  "show_humidity": true,
  "show_sanity": true,
  "show_luck": true,
  "hud_position": "top_left",
  "hud_layout": "vertical",
  "hud_columns": 2,
  "hunger_blink": true,
  "sanity_effects": true,
  "cellar_wind": true,
  "freezing_effect": true,
  "heat_effect": true,
  "restyle_vanilla_screens": true
}
```

`compatibility_mode` 开启后，生命、饥饿、护甲和氧气保留原版显示，SE 只绘制温度、湿度、理智和幸运；关闭后由 SE 接管全部八项状态。该选项适合与其他修改 HUD 的模组共存。

`hud_position` 可取 `top_left`、`top_right`、`bottom_left`、`bottom_right`、`above_hotbar`；`hud_layout` 取 `vertical` 或 `horizontal`；`hud_columns` 为 1–4。底部布局会自动把原版状态栏向上让位，不会盖住快捷栏；`above_hotbar` 会恢复前几个版本的双列经典布局，固定把生命/护甲/温度/理智放在快捷栏左上方，把饥饿/氧气/湿度/幸运放在右上方。

`hunger_blink` 在饥饿值低于三格时让饥饿条闪烁；`sanity_effects`、`cellar_wind`、`freezing_effect`、`heat_effect` 分别控制低理智干扰、地窖开门冷风、低温结冰与高温燥热效果。`restyle_vanilla_screens` 控制原版设置子页面（视频、声音、控制等）是否套用 SE 外壳；关闭后恢复 Minecraft 原始页面。

`mechanics.json` 的默认内容：

```json
{
  "food_spoilage": true,
  "temperature": true,
  "ice_cellar": true,
  "cold_storage": true,
  "sanity": true,
  "luck": true
}
```

这六项对应设置页“游戏机制”里的开关，修改后立即生效：`food_spoilage` 控制食物变质，`temperature` 控制体温模拟与严寒/中暑伤害，`ice_cellar` 控制冰窖识别与冰雪融化，`cold_storage` 控制冷水转化与冷藏减速腐烂，`sanity` 控制理智流失，`luck` 控制幸运掉落、矿脉与探索奖励。

`falling_trees.json` 的字段见 [倒下的树](falling-trees.md#配置)。

## 模块概览

### 体温与湿度

群系、天气、时间、海拔、方块热源和装备共同影响体温；过冷或过热会造成伤害。湿度随降雨、游泳和炎热环境变化，并影响体温变化速度。扩展可以通过 JavaScript 或 Java API 注册群系效果与热源。

### 冷热水与冰窖

把水瓶放在点燃的营火上烤制可以得到**热水**；把水瓶放进寒冷群系或冰窖里的箱子/木桶，会逐渐变成**冷水**。两者都像药水一样饮用并返还玻璃瓶。

- **热水**：把体温向舒适范围提升 5°C（结果限制在 34–37°C），随后固定维持 45 秒；期间 HUD 温度条会显示剩余秒数，结束后恢复环境计算。
- **冷水**：把体温向舒适范围降低 5°C（结果限制在 35–38°C），同样固定维持 45 秒。
- **冰窖**：至少 3×3×3 的密闭房间，门、活板门和栅栏门可以作为边界；房间内部与墙体中的冰/雪数量超过内部体积的 10% 时生效。冰窖会持续降低玩家的环境温度。
- **冷光源**：只允许海晶灯、红石灯和萤石灯。其他光源会让冰窖失效并弹出 toast 提示，同时冰块与雪会逐渐融化。

冰窖检测使用洪泛填充（最大 4096 格），只在玩家身处房间内时扫描并限频提示；扩展不需要额外注册冰窖方块。

### 理智

黑暗、夜晚、怪物、洞穴和睡眠影响理智。理智过低会出现视野与音效干扰，睡眠可以恢复理智。灵魂附魔与灵魂疾行会消耗或恢复理智。

### 幸运

原版幸运值映射为 SE 幸运（中性值 50），影响矿石、生物和钓鱼掉落。幸运护符与幸运药水可以提供帮助。

### 灵魂附魔

灵魂附魔台用理智和经验为装备追加一级附魔。服务端会校验物品、理智与等级，兼容原版附魔上限；附魔列表由服务端下发，扩展可以注册新的可附魔条目。

### 生存 HUD 与设置界面

生命、饥饿/饱食、护甲、氧气、温度、湿度、理智与幸运条。状态栏支持四角定位、纵向/横向排布、1–4 列，以及物品栏上方的双列经典布局；兼容模式下生命、饥饿、护甲、氧气保留原版显示。饥饿值过低时可以让饥饿条闪烁提醒。

游戏内的“选项”入口会打开带左侧分类栏的生存要素设置页：界面与视觉、游戏机制、原版设置、其他。原版的视频、声音、控制、语言、聊天、资源包、辅助功能、皮肤、遥测、在线选项与鸣谢页面仍可从“原版设置”进入；扩展管理、扩展文件夹与更新检查位于“其他”。所有设置项悬停时都有说明。

安装 Sodium 或 Iris 后，左侧栏会多出“高级图形选项”页：原版视频设置按“显示”“品质与性能”“偏好设置”三个分类列出，Sodium 的每个设置页都会以 SE 原生控件呈现并通过 SE 自己的滚动条浏览，Iris 提供光影包入口；任何其他通过 Sodium 注册配置的模组（例如 Sodium Extra）也会自动追加到页面下方并显示自己的设置页。

### 游戏进度

模组添加独立的“生存要素”进度页签。进入世界后自动解锁根进度，其余条目记录主要玩法里程碑：

- **暖身一饮**：在营火上烤热一瓶水并喝下。
- **透心凉**：在寒冷群系或冰窖里冷藏一瓶水并喝下。
- **冰窖**：让一间装满冰或雪的密闭房间成为冰窖。
- **顺山倒**：砍倒自然树最底部的原木，让整棵树倒下。
- **灵魂附魔**：用理智和经验为装备追加一级附魔。
- **幸运护符**：获得一枚幸运护符。

冰窖、倒树和灵魂附魔没有对应的原版触发器，由服务端在事件发生时授予；其余条目使用原版 `consume_item` 与 `inventory_changed` 触发器。

### 倒下的树

玩家用工具破坏自然树最底部的原木时，整棵树绕树桩倒下，落地后才生成掉落物。爆炸、活塞、命令和自然生成都不会触发，玩家建造的木质结构不会被推倒。详见 [倒下的树](falling-trees.md)。

### 食物腐烂（官方扩展包）

把官方 `FoodSpoilage` 扩展放进 `se/`，食物会随时间变质：肉类和鱼类变成腐肉，其他食物变成毒马铃薯；小麦、胡萝卜、马铃薯等初级农作物和种子不会腐烂。放在寒冷群系或冰窖里的箱子、木桶和潜影盒中可把腐烂速度降到 1/4。详见 [ZIP 扩展包](addons.md)。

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
