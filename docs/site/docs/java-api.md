# Java API

如果扩展本身是一个 Fabric / NeoForge 模组，可以直接调用 `cn.moerain.survival_elements.api.SurvivalElementsApi`，不需要打成 ZIP。

!!! note "加载器依赖"
    在扩展模组的元数据中声明对 `survival_elements` 的依赖。Fabric 写在 `fabric.mod.json` 的 `depends`，NeoForge 写在 `neoforge.mods.toml` 的 `[[dependencies.<modid>]]`。

## 注册扩展

在模组初始化阶段调用一次 `registerAddon`：

```java
import cn.moerain.survival_elements.api.SurvivalElementsApi;
import cn.moerain.survival_elements.api.SurvivalElementsApi.BiomeEffect;
import cn.moerain.survival_elements.api.SurvivalElementsApi.HeatSource;
import cn.moerain.survival_elements.api.SurvivalElementsApi.HudBar;
import cn.moerain.survival_elements.api.SurvivalElementsApi.HudSide;
import cn.moerain.survival_elements.api.SurvivalElementsApi.HudStat;
import cn.moerain.survival_elements.api.SurvivalElementsApi.SoulEnchantment;
import net.minecraft.resources.Identifier;

public final class ExampleAddon {
    public static void init() {
        SurvivalElementsApi.registerAddon("example_addon", registration -> {
            registration.registerHUD(new HudBar(
                    Identifier.fromNamespaceAndPath("example", "warmth"),
                    "Warmth", HudSide.LEFT, HudStat.TEMPERATURE, 0xE08844));

            registration.registerEnchantment(new SoulEnchantment(
                    Identifier.withDefaultNamespace("sharpness"), 10, 3, 30));

            registration.registerBiomeEffect(
                    Identifier.withDefaultNamespace("desert"),
                    new BiomeEffect(1.5f, -0.5f));

            registration.registerHeatSource(
                    Identifier.withDefaultNamespace("campfire"),
                    new HeatSource(1.5f, true));

            registration.onPlayerMove(player ->
                    SurvivalElementsApi.addSanity(player, 0.5f));
        });
    }
}
```

`id` 必须匹配 `[a-z][a-z0-9_.-]{0,63}`，且不能重复。注册回调返回后才应用贡献；回调抛出异常时不会注册任何内容。单个扩展最多提交 64 项贡献。

## Registration

| 方法 | 说明 |
| --- | --- |
| `registerEnchantment(SoulEnchantment)` | 把已存在于附魔注册表中的附魔加入灵魂附魔台。 |
| `registerHUD(HudBar)` | 添加 HUD 条。每侧最多显示四条扩展栏。 |
| `registerBiomeEffect(Identifier, BiomeEffect)` | 为群系设置温度暴露偏移与湿度变化。 |
| `registerHeatSource(Identifier, HeatSource)` | 把方块注册为热源。 |
| `registerFoodSpoilage(FoodSpoilage)` | 启用食物腐烂。只能由一个扩展注册。 |
| `onPlayerMove(Consumer<ServerPlayer>)` | 玩家步行时在服务端触发，最多每秒一次。 |

## 玩家数据

| 方法 | 返回值 |
| --- | --- |
| `getTemperature(player)` | 体温（°C）。 |
| `getHumidity(player)` | 湿度（0–100）。 |
| `getSanity(player)` | 理智（0–100）。 |
| `addSanity(ServerPlayer, delta)` | 修改理智并返回修改后的值；只能在服务端线程调用。 |
| `getHunger(player)` | 原版饥饿值（0–20）。 |
| `getSaturation(player)` | 原版饱食度（0–20）。 |
| `getArmor(player)` | 原版盔甲值（0–20）。 |
| `getOxygen(player)` / `getMaxOxygen(player)` | 剩余氧气与最大氧气（原版通常为 0–300）。 |
| `getLuck(player)` | HUD 幸运值（0–100）。 |

!!! warning "线程"
    `onPlayerMove` 回调在服务端执行，玩家对象只在当次回调内有效。不要在回调外保存 `ServerPlayer` 或跨线程访问。

## 数据类型与范围

### SoulEnchantment

```java
new SoulEnchantment(Identifier id, int sanityCost, int xpCost, int xpFromLevel)
```

- `sanityCost`：1–100。
- `xpCost`：0–100，达到 `xpFromLevel` 后每级消耗的经验。
- `xpFromLevel`：1–255。

### HudBar

```java
new HudBar(Identifier id, String label, HudSide side, HudStat stat, int rgb)
```

- `label` 不能为空，最多 32 个字符。
- `side`：`LEFT` 或 `RIGHT`。
- `stat`：`TEMPERATURE`、`HUMIDITY`、`HEALTH`、`HUNGER`、`SATURATION`、`ARMOR`、`OXYGEN`、`SANITY`、`LUCK`。
- `rgb`：`0x000000`–`0xFFFFFF`。

### BiomeEffect

```java
new BiomeEffect(float temperatureOffset, float humidityPerSecond)
```

- `temperatureOffset`：−3 到 +3。
- `humidityPerSecond`：−20 到 +20 个百分点每秒。
- 使用 `BiomeEffect.NONE` 表示无效果。

### HeatSource

```java
new HeatSource(float strength, boolean litOnly)
```

- `strength`：大于 0 且不超过 3。
- `litOnly: true` 时要求方块具有已点亮的 `lit` 状态。

### FoodSpoilage

```java
new FoodSpoilage(int lifetimeTicks, int coldPercent, Identifier meatResult,
                 Identifier vegetableResult, Set<Identifier> meatItems,
                 Set<Identifier> exemptItems, Map<Identifier, Integer> lifetimes)
```

- `lifetimeTicks`：常温寿命，1–630,720,000 tick。
- `coldPercent`：冷藏时的腐烂速度百分比，1–100。
- `meatResult` / `vegetableResult`：肉类/鱼类与其他食物的腐烂产物。
- `meatItems`：额外视为肉类的物品 ID。
- `exemptItems`：永不腐烂的物品 ID；`minecraft:villager_plantable_seeds` 标签中的物品也会自动排除。
- `lifetimes`：单个物品的寿命覆盖。
- `FoodSpoilage.defaults()` 返回 3 个游戏日、冷藏 25%、腐肉/毒马铃薯的默认规则。

只有带有食物组件的物品会腐烂。规则由服务端每 5 秒检查一次玩家背包和附近已加载的箱子、木桶、潜影盒。

## 与 HUD 兼容模式的关系

设置页的“兼容模式”开启时，生命、饥饿、护甲和氧气保留原版显示；关闭时替换为 SE 的条状显示。Java API 读取的数值不受该选项影响。
