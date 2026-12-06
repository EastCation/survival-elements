# ZIP 扩展包

ZIP 扩展包用于在不重新编译模组的前提下添加资源、数据、配置和 JavaScript 逻辑。

将 ZIP 放到实例游戏目录下的 `se/`（与 `mods/` 同级），重启游戏或服务端。安装、移除和更新只需要替换 ZIP。独立服务端从自己的 `se/` 读取脚本和数据。要显示扩展的 HUD、翻译和材质，也将 ZIP 放进客户端的 `se/`；加入服务器时不会自动下载扩展。

## 加载顺序与禁用

`config/survival-elements/addons.json` 由 SE 首次启动时创建：

```json
{
  "disabled": ["example_addon"],
  "load_order": ["base_addon", "another_addon"]
}
```

`load_order` 越靠前越早加载，未列出的扩展按 ID 排序；依赖始终先于使用它的扩展。后加载扩展覆盖路径相同的资源文件，或 ID 相同的扩展规则。

重复的扩展 ID、无法满足的依赖、循环依赖、不兼容版本或无效 ZIP 会写入游戏日志并跳过，不会阻止游戏启动。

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

- `id` 必须唯一，并与脚本中 `registerAddon` 的 ID 一致。
- `se_version` 支持精确版本和 `*`。`1.0` 与 `1.0.0` 等价。
- `dependencies` 填其他 ZIP 的 ID；纯资源包可以省略 `entrypoint`。
- Minecraft 26.3 的目录使用 `data/<namespace>/recipe/`、`loot_table/` 和 `enchantment/`。SE 也接受 `recipes/` 和 `loot_tables/` 作为前两者的别名。
- 文件路径使用 `/`，不接受绝对路径、`.`、`..` 或重复路径。ZIP 不会解压到游戏目录。
- 单包上限 64 MiB（压缩和解压后）、4,096 个条目，单个脚本、清单或配置上限 256 KiB。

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

这里的恢复量会叠加在游戏内置的灵魂共鸣之上。每个脚本入口调用一次 `registerAddon`，且 ID 与清单一致。

`onPlayerMove` 是可选的服务端回调：玩家步行时至多每秒触发一次。玩家对象仅在当次回调中有效，也支持 `isWalkingOnSoulSand()` 和 `isWalkingOn("minecraft:gold_block")`。

### 接口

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

### 执行约束

注册函数在启动时调用。脚本只能通过上述接口访问玩家和 SE 功能。启动脚本失败时整包不注册；移动回调抛出错误或超出指令限制时，会记录并停用该回调。

## Java 扩展

如果扩展本身是一个 Fabric / NeoForge 模组，可以直接使用 Java API，而不需要 ZIP 打包。见 [Java API](java-api.md)。
