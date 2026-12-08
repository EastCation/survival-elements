<p align="center">
  <img src="common/src/main/resources/assets/survival_elements/icon.png" width="128" alt="Survival Elements icon">
</p>

<h1 align="center">生存要素 · Survival Elements</h1>

<p align="center">Minecraft 26.4 · Fabric / NeoForge · Architectury</p>

生存要素把体温、湿度、理智、幸运和灵魂附魔带进 Minecraft，并内置一个可独立开关的**倒下的树**模块。所有数值都由服务端计算并同步，单人游戏和专用服务器行为一致。

## 特性

- **体温与湿度**：群系、天气、时间、海拔、方块热源和装备共同影响体温；过冷或过热会造成伤害。湿度随降雨、游泳和炎热环境变化。
- **冷热水、冰窖与温室**：营火烤制热水、寒冷箱子/木桶冷藏冷水，喝下后固定维持体温 45 秒；用冰/雪建造 3×3×3 以上的密闭冰窖可持续降温，非冷光源会让冰窖失效并慢慢融化冰雪；3×3 以上、有耕地和热光源的密闭温室会让作物加速生长。进入疑似结构时会询问是否注册，注册后跨区块和重启持续生效，每位玩家最多拥有 16 个温室和 16 个冰窖。打开已注册结构的门会吹出冷风：冰窖把外面的玩家推开，温室把里面的玩家推向室内，并伴随风声与粒子。
- **理智**：黑暗、夜晚、怪物、洞穴和睡眠影响理智；理智过低会出现视野与音效干扰。睡眠可以恢复理智。
- **幸运**：原版幸运值映射为 SE 幸运（中性值 50），影响矿石、生物和钓鱼掉落。
- **灵魂附魔**：灵魂附魔台可以用理智和经验为装备追加一级附魔；服务端校验物品、理智和等级，兼容原版附魔上限。
- **生存 HUD**：生命、饥饿/饱食、护甲、氧气、温度、湿度、理智和幸运条。兼容模式开启时生命、饥饿、护甲、氧气保留原版显示，方便与其他 HUD 模组共存。
- **统一设置界面**：用侧边栏替换原版选项页，保留视频、声音、控制、语言、资源包、辅助功能等入口；安装 Sodium 或 Iris 后，侧边栏会出现“高级图形选项”，集中列出原版视频的显示/品质与性能/偏好设置、Sodium 的各个设置页、Iris 光影包，以及任何通过 Sodium 注册配置的扩展模组（例如 Sodium Extra）。
- **游戏进度**：独立的“生存要素”进度页签，记录冷热水、冰窖、倒下的树、灵魂附魔与幸运护符等里程碑。
- **倒下的树**：砍掉自然树最底部的原木会让整棵树绕树桩倒下，落地后才掉落原木和树叶；支持不同树种、连锁倒树、压伤、镜头震动、雨天湿木和寒冷群系回暖。玩家建造的木头结构不会被推倒。
- **ZIP 扩展包**：把扩展 ZIP 放进 `se/` 即可加载资源、数据、配置和 JavaScript 脚本；支持版本校验、依赖、加载顺序、单项禁用与确定性排序。
- **在线插件商店**：在“其他”页打开插件商店，像基岩版市场一样浏览轮播推荐与卡片列表，查看作者、版本、截图和说明，一键下载到 `se/`（自动校验 SHA-256），重启后生效。
- **食物腐烂（官方扩展包）**：把官方 `FoodSpoilage` 扩展放进 `se/`，食物会随时间变质；肉类和鱼类变成腐肉，其他食物变成毒马铃薯，冰窖和寒冷群系可延缓腐烂。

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

## 安装

1. 安装对应加载器的 Minecraft 26.4、Architectury API 与 Celestia's Setting Screen。
2. Fabric 还需要 Fabric API；NeoForge 不需要额外前置。
3. 把 `SurvivalElements-fabric-1.4.1.jar` 或 `SurvivalElements-neoforge-1.4.1.jar` 放进 `mods/`。
4. 设置页可以从原版选项、Fabric Mod Menu 或 NeoForge 模组列表进入。
5. 想要食物腐烂，打开游戏内的“设置 → 其他 → 插件市场”一键下载，或把发布页的 `FoodSpoilage-1.0.0.zip` 放进 `se/`。

专用服务器需要同时安装服务端的 JAR 与 Celestia's Setting Screen；扩展包需要同时放进客户端和服务端的 `se/` 才会同步资源与脚本。

## 配置

- `config/survival-elements/config.json`：HUD 显示项与兼容模式。
- `config/survival-elements/mechanics.json`：食物腐烂、体温、冰窖、温室、冷藏、理智与幸运的总开关。
- `config/survival-elements/addons.json`：扩展禁用列表与加载顺序。
- `config/survival-elements/falling_trees.json`：倒树总开关、压伤、连锁、潜行单格和湿木。

以上开关都可以在游戏内的“生存要素”设置页里直接切换，修改会立即生效。

完整扩展包格式与 JavaScript API 见 [docs/se-addons.md](docs/se-addons.md)。

## 从源码构建

```powershell
$env:JAVA_HOME='<JDK 25 路径>'
gradle build
```

设置界面由独立的 [Celestia's Setting Screen](https://github.com/EastCation/celestias-setting-screen) 提供。首次构建前需要先在该项目里执行一次 `gradle publishToMavenLocal`，本项目的 `mavenLocal()` 依赖才能解析。

产物位于 `fabric/build/libs/` 与 `neoforge/build/libs/`。

## 链接

- Modrinth：https://modrinth.com/mod/survival-elements
- 源码与问题反馈：https://github.com/EastCation/survival-elements
- 开发者文档：https://docs.moerain.cn/survival-elements/
- 扩展包格式速查：[docs/se-addons.md](docs/se-addons.md)

## 许可

GPL-3.0，见 [LICENSE.txt](LICENSE.txt)。
