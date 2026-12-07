<p align="center">
  <img src="https://raw.githubusercontent.com/EastCation/survival-elements/master/common/src/main/resources/assets/survival_elements/icon.png" width="160" alt="Survival Elements">
</p>

# 生存要素 · Survival Elements

把体温、湿度、理智、幸运和灵魂附魔带进 Minecraft，并内置一个可独立开关的**倒下的树**模块。Minecraft **26.3**，同时支持 **Fabric** 与 **NeoForge**。

所有数值由服务端计算并同步，单人游戏和专用服务器行为一致。

## 核心特性

### 体温与湿度
群系、天气、时间、海拔、方块热源和装备共同影响体温。过冷或过热会造成伤害；湿度会随降雨、游泳和炎热环境变化。寒冷群系里砍倒树木会短暂回暖。

### 冷热水与冰窖
- 把水瓶放在点燃的营火上烤制，得到**热水**；喝下后体温向舒适范围提升 5°C，并固定维持 45 秒。
- 把水瓶放进寒冷群系或冰窖里的箱子/木桶，会逐渐变成**冷水**；喝下后体温降低 5°C，同样维持 45 秒。
- 用冰和雪建造至少 3×3×3 的密闭房间即可形成**冰窖**，门、活板门和栅栏门可以保留。冰窖会持续降低环境温度，也可以冷藏水瓶。
- 冰窖只接受海晶灯、红石灯和萤石灯作为光源；其他光源会让冰窖失效并弹出提示，同时冰雪会慢慢融化。
- HUD 温度条会显示冷热水效果的剩余维持时间。

### 理智
黑暗、夜晚、怪物、洞穴和睡眠都会影响理智。理智过低时会出现视野和音效干扰，睡眠可以恢复理智。灵魂附魔和灵魂疾行也会消耗或恢复理智。

### 幸运
原版幸运值映射为 SE 幸运（中性值 50），影响矿石、生物和钓鱼掉落。幸运护符与幸运药水都能提供帮助。

### 灵魂附魔
灵魂附魔台用理智和经验为装备追加一级附魔。服务端会校验物品、理智与等级，兼容原版附魔上限；附魔列表由服务端下发。

### 生存 HUD
生命、饥饿/饱食、护甲、氧气、温度、湿度、理智与幸运条。开启**兼容模式**后，生命、饥饿、护甲、氧气保留原版显示，方便与其他 HUD 模组共存；关闭后由 SE 接管这四项。

### 倒下的树
只会在玩家用工具破坏**自然树最底部的原木**时触发：爆炸、活塞、命令和自然生成都不会让树倒下。

- 树干与树冠作为整体绕树桩倾斜、倒下，落地后才生成掉落物
- 橡木/白桦、云杉、丛林、深色橡木、金合欢、樱花树有各自的倾斜速度与范围
- 大型树会连锁撞倒附近的自然树，造成压伤、灰尘和镜头震动
- 雨天倒下的原木会带上“被雨水浸湿”状态；寒冷群系中倒树会让玩家回暖
- 潜行破坏底部原木时只取这一格；玩家建造的木板、楼梯、栅栏等结构不会触发倒树

### ZIP 扩展包
把扩展 ZIP 放进游戏目录的 `se/`，即可加载资源、数据、配置和 JavaScript 脚本。支持版本校验、依赖、加载顺序、单项禁用、重复 ID 拒绝与确定性排序。后加载的扩展覆盖同名资源。详见[开发者文档](https://docs.moerain.cn/survival-elements/)。

## 安装

| 项目 | 版本 |
| --- | --- |
| Minecraft | 26.3 |
| Java | 25+ |
| Fabric Loader | 0.20.1+ |
| Fabric API | 0.167.0+26.3 |
| NeoForge | 26.3.0.119+ |
| Architectury API | 22.1.7+ |

1. 安装对应加载器、Minecraft 26.3 和 **Architectury API**。
2. Fabric 玩家还需要 **Fabric API**；Mod Menu 为可选。
3. 将对应加载器的 JAR 放进 `mods/`。
4. 从原版选项、Mod Menu 或 NeoForge 模组列表打开设置页。

专用服务器只需安装服务端 JAR。扩展包需要同时放进客户端与服务端的 `se/` 才会同步资源与脚本。

## 配置

- `config/survival-elements/config.json` — HUD 显示项与兼容模式
- `config/survival-elements/addons.json` — 扩展禁用列表与加载顺序
- `config/survival-elements/falling_trees.json` — 倒树、压伤、连锁、潜行单格与湿木

## 链接

- 源码与问题反馈：https://github.com/EastCation/survival-elements
- 开发者文档：https://docs.moerain.cn/survival-elements/
- 扩展包格式速查：https://github.com/EastCation/survival-elements/blob/master/docs/se-addons.md

## 许可

GPL-3.0
