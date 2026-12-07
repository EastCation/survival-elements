# Survival Elements 扩展包

> 在线阅读与分页版本：<https://docs.moerain.cn/survival-elements/>

将 ZIP 放到实例游戏目录下的 `se/`（与 `mods/` 同级），重启游戏或服务端。安装、移除和更新只需要替换 ZIP。独立服务端从自己的 `se/` 读取脚本和数据。要显示扩展的 HUD、翻译和材质，也将 ZIP 放进客户端的 `se/`；加入服务器时不会自动下载扩展。

`config/survival-elements/addons.json` 由 SE 首次启动时创建：

```json
{
  "disabled": ["example_addon"],
  "load_order": ["base_addon", "another_addon"]
}
```

`load_order` 越靠前越早加载，未列出的扩展按 ID 排序；依赖始终先于使用它的扩展。后加载扩展覆盖路径相同的资源文件，或 ID 相同的扩展规则。重复的扩展 ID、无法满足的依赖、循环依赖、不兼容版本或无效 ZIP 会写入游戏日志并跳过。

## ZIP 结构

```text
soul_resonance_example.zip
├── manifest.json
├── scripts/resonance.js
├── config/resonance.json        （可选）
├── assets/<namespace>/...      （可选，原版资源包格式）
└── data/<namespace>/...        （可选，原版数据包格式）
```

根目录的 `manifest.json`：

```json
{
  "id": "soul_resonance_example",
  "name": "Soul Resonance Example",
  "version": "1.0.0",
  "author": "Example",
  "description": "Adds a small resonance bonus on soul soil.",
  "se_version": "1.0.0",
  "dependencies": [],
  "entrypoint": "scripts/resonance.js"
}
```

- `se_version` 支持精确版本和 `*`。`1.0` 与 `1.0.0` 等价。`dependencies` 填其他 ZIP 的 ID，纯资源包可以省略 `entrypoint`。
- Minecraft 26.3 的目录使用 `data/<namespace>/recipe/`、`loot_table/` 和 `enchantment/`。SE 也接受 `recipes/` 和 `loot_tables/` 作为前两者的别名。
- 文件路径使用 `/`，不接受绝对路径、`.`、`..` 或重复路径。ZIP 不会解压到游戏目录。单包上限 64 MiB（压缩和解压后）、4,096 个条目，单个脚本、清单或配置上限 256 KiB。

## JavaScript API

`scripts/resonance.js`：

```js
const config = SE.getConfig("config/resonance.json") || { bonus: 0.25 };

SE.registerAddon({
  id: "soul_resonance_example",
  onPlayerMove(player) {
    if (player.isWearingSoulSpeedBoots() && player.isWalkingOnSoulSoil()) {
      SE.addSanity(player, config.bonus);
    }
  }
});
```

这里的恢复量会叠加在游戏内置的灵魂共鸣之上。每个脚本入口调用一次 `registerAddon`，且 ID 与清单一致。`onPlayerMove` 是可选的服务端回调：玩家步行时至多每秒触发一次。玩家对象仅在当次回调中有效，也支持 `isWalkingOnSoulSand()` 和 `isWalkingOn("minecraft:gold_block")`。

| 接口 | 用法 |
| --- | --- |
| `SE.getTemperature(player)` | 读取体温（°C）。 |
| `SE.getHumidity(player)` | 读取湿度（0–100）。 |
| `SE.getSanity(player)` / `SE.addSanity(player, delta)` | 读取或修改理智（0–100）；负值扣除，返回修改后的值。 |
| `SE.getHunger(player)` / `SE.getSaturation(player)` | 读取原版饥饿值（0–20）和隐藏的饱食度（0–20）。 |
| `SE.getArmor(player)` | 读取原版盔甲值（0–20）。 |
| `SE.getOxygen(player)` / `SE.getMaxOxygen(player)` | 读取剩余氧气和最大氧气（通常为 0–300）。 |
| `SE.getLuck(player)` | 读取 HUD 上的幸运值（0–100）。 |
| `SE.getConfig(path)` | 读取 ZIP 中 `config/` 下的 JSON；不存在时返回 `undefined`。 |
| `SE.registerEnchantment({ id, sanityCost, xpCost, xpFromLevel })` | 将原版或数据包已有的附魔加入灵魂附魔台。`xpCost` 默认为 0，`xpFromLevel` 默认为 1。 |
| `SE.registerHUD({ id, label, side, stat, color })` | 添加 HUD 条。`side` 为 `left` / `right`；`stat` 为 `temperature`、`humidity`、`health`、`hunger`、`saturation`、`armor`、`oxygen`、`sanity` 或 `luck`；颜色为 `0xRRGGBB`，每侧最多显示四条扩展栏。 |
| `SE.registerBiomeEffect({ biome, temperatureOffset, humidityPerSecond })` | 使用群系 ID。温度暴露系数偏移可在 −3 至 +3 之间；湿度每秒改变量可在 −20 至 +20 个百分点之间。省略的值为 0。 |
| `SE.registerHeatSource({ block, strength, litOnly })` | 使用方块 ID。强度大于 0 且不超过 3；`litOnly: true` 要求方块具有已点亮的 `lit` 状态。 |
| `SE.registerFoodSpoilage({ lifetimeTicks, coldPercent, meatResult, vegetableResult, meatItems, exemptItems, lifetimes })` | 启用食物腐烂。必须与 `registerAddon` 同时调用；只有一个扩展可以注册。 |

注册函数在启动时调用。脚本只能通过上述接口访问玩家和 SE 功能。启动脚本失败时整包不注册；移动回调抛出错误或超出指令限制时，会记录并停用该回调。

## 倒下的树

“倒下的树”（Falling Trees）是 SE 内置的独立模块，不需要额外安装。它只会在玩家用工具破坏一棵**自然生成树木最底部的原木**时触发：`Block.playerDestroy` 之外没有任何入口，所以爆炸、活塞、命令和自然生成都不会让树倒下。触发后树干和树冠会作为一个整体绕树桩倾斜、倒下，落地后才生成掉落物；原版玩家已经挖掉的最底部原木仍然按原版立即掉落。

为避免误拆建筑，模块会同时检查：

- 底部原木下方必须是泥土、沙、苔藓、菌岩等自然地面，且下方没有另一根原木；
- 相连原木至少 4 根、高度至少 4 格，树冠至少有 12 片树叶且不少于原木数量；
- 原木或树叶旁边不能紧贴木板、楼梯、台阶、栅栏、门、玻璃、羊毛等玩家制造方块。

触发时默认潜行会禁用倒树，方便玩家只取一格原木。底部原木被破坏后，其余原木和树叶会立刻从世界中移除，由 `BlockDisplay` 实体播放倒树动画；因此不会出现“树还没倒完就已经掉了一地”的情况。

不同树种有独立的倾斜速度、加速度和压伤范围：橡木/白桦普通，云杉更高更宽，丛林树巨大且更慢，深色橡木是 2×2 粗树干，金合欢沿自身倾斜方向倒下，樱花树会持续飘落花瓣。倒下的树会撞倒路径上的另一棵自然树（最多连锁两层），并携带灰尘、木裂声和落地声；大型树会发出更响的声音、产生更强的镜头震动并压坏路径上的花草与作物。

`config/survival-elements/falling_trees.json`：

```json
{
  "enabled": true,
  "crush_damage": true,
  "chain_reactions": true,
  "sneak_disables": true,
  "wet_wood": true
}
```

- `enabled`：模块总开关。
- `crush_damage`：树干落地时是否对路径上的生物造成 `survival_elements:tree_crush` 伤害；小树不造成伤害，普通树造成伤害，巨树造成更高伤害，玩家可观察倾斜方向躲开。
- `chain_reactions`：倒下的树是否撞倒附近的自然树。
- `sneak_disables`：潜行破坏底部原木时是否只破坏这一格。
- `wet_wood`：下雨时倒下的原木是否带有 `survival_elements:wet_wood` 数据组件，并在提示中显示为“被雨水浸湿”。

设置页中也有对应的“Falling Trees”分组。该文件由服务端读取；单人游戏和客户端设置页操作的是同一个文件，专用服务器请直接编辑服务器实例下的文件。寒冷群系中倒树会让玩家稍微回暖，夜间森林中倒树会额外消耗少量理智。

## 食物腐烂（官方扩展）

官方扩展 `FoodSpoilage-1.0.0.zip` 放进 `se/` 后，食物会随时间变质：

- 默认在 **3 个游戏日**（72,000 tick）后腐烂；肉类和鱼类变成**腐肉**，其他食物变成**毒马铃薯**。
- 小麦、胡萝卜、马铃薯、甜菜根、种子等初级农作物不会腐烂；腐肉、蜘蛛眼、毒马铃薯、金苹果、金胡萝卜、蜂蜜瓶等也默认排除。
- 食物放在**寒冷群系**或**冰窖**里的箱子、木桶、潜影盒中时，腐烂速度降为 25%。
- 物品提示中会显示“新鲜度”百分比。
- 只处理玩家背包，以及玩家附近已加载区块中的箱子、木桶和潜影盒；未加载区块里的食物不会变化。

`config/food_spoilage.json` 字段：

| 字段 | 默认值 | 说明 |
| --- | --- | --- |
| `lifetime_ticks` | `72000` | 常温下腐烂所需的 tick 数。 |
| `cold_percent` | `25` | 冷藏时的腐烂速度百分比（1–100）。 |
| `meat_result` | `minecraft:rotten_flesh` | 肉类/鱼类的腐烂产物。 |
| `vegetable_result` | `minecraft:poisonous_potato` | 其他食物的腐烂产物。 |
| `meat_items` | `[]` | 额外视为肉类的物品 ID。 |
| `exempt_items` | 见默认配置 | 永不腐烂的物品 ID。 |
| `lifetimes` | `{}` | 单个物品的寿命覆盖，例如 `{"minecraft:cooked_beef": 96000}`。 |

修改 ZIP 内的 `config/food_spoilage.json` 并替换 ZIP 后，需要重启游戏或服务端。该扩展依赖核心的 `SE.registerFoodSpoilage`，需要 SE 1.2.2 或更新版本；旧版本会跳过扩展并在日志中说明。

## Java 模组 API

在模组初始化时调用 `cn.moerain.survival_elements.api.SurvivalElementsApi.registerAddon(id, registration -> { ... })`。`Registration` 提供相同的附魔、HUD、群系和热源注册方法，以及接收 `ServerPlayer` 的 `onPlayerMove` 回调。体温、湿度、幸运、理智、饥饿、饱食度、盔甲、氧气的读取方法在 `SurvivalElementsApi` 上；`addSanity` 在服务端线程调用。设置页的“兼容模式”开启时，生命值、饥饿值、盔甲值、氧气值保留原版显示；关闭时替换为 SE 的条状显示，方便与其他修改 HUD 的模组共存。独立 Java 模组在各自加载器的元数据里声明对 `survival_elements` 的依赖。
