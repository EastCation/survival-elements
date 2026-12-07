// Survival Elements official add-on: food spoilage.
// The rules live in config/food_spoilage.json; this script only forwards them
// to the core ageing system.

const defaults = {
  lifetimeTicks: 72000,
  coldPercent: 25,
  meatResult: "minecraft:rotten_flesh",
  vegetableResult: "minecraft:poisonous_potato",
  meatItems: [],
  exemptItems: [
    "minecraft:rotten_flesh",
    "minecraft:spider_eye",
    "minecraft:poisonous_potato",
    "minecraft:golden_apple",
    "minecraft:enchanted_golden_apple",
    "minecraft:golden_carrot",
    "minecraft:chorus_fruit",
    "minecraft:popped_chorus_fruit",
    "minecraft:honey_bottle",
    "minecraft:beetroot"
  ],
  lifetimes: {}
};

const config = SE.getConfig("config/food_spoilage.json") || {};

function value(key, fallback) {
  const found = config[key];
  return found === undefined || found === null ? fallback : found;
}

SE.registerAddon({
  id: "food_spoilage"
});

SE.registerFoodSpoilage({
  lifetimeTicks: value("lifetime_ticks", defaults.lifetimeTicks),
  coldPercent: value("cold_percent", defaults.coldPercent),
  meatResult: value("meat_result", defaults.meatResult),
  vegetableResult: value("vegetable_result", defaults.vegetableResult),
  meatItems: value("meat_items", defaults.meatItems),
  exemptItems: value("exempt_items", defaults.exemptItems),
  lifetimes: value("lifetimes", defaults.lifetimes)
});
