[← 返回主页](../README_zh.md) · [English](kubejs.md) | **简体中文** · [数据包指南](datapack_zh.md) · [联动与配置](integrations_and_config_zh.md)

# KubeJS 6 集成指南

安装 **KubeJS 6**（`2001.6+`）与 **Rhino** 后，NekoShop 会通过 `kubejs.plugins.txt` 自动加载内置插件。

- **启动脚本**（`kubejs/startup_scripts/`）：使用 `'nekoshop:coin'` 物品构建器注册自定义实体货币。
- **服务端脚本**（`kubejs/server_scripts/`）：在 `NekoShopEvents.register(...)` 中注册、修改或移除分类、商品组、商品与实体货币。
- **热重载**：修改服务端脚本后在游戏内执行 `/kubejs reload server_scripts`（或 `/reload`）即可即时生效并同步给所有在线玩家。

---

## 1. 注册自定义实体货币（`startup_scripts`）

在 `StartupEvents.registry('item', ...)` 中指定类型为 `'nekoshop:coin'`。
通过该构建器创建的物品直接继承自 `PhysicalCoinItem`，会自动出现在余额管理面板的取出网格中，并支持右键/潜行右键直接存入当前偏好账户，无需额外编写数据包。

```js
// kubejs/startup_scripts/nekoshop_coins.js
StartupEvents.registry('item', event => {
    event.create('diamond_coin', 'nekoshop:coin')
        .value(10000)                  // 单枚对应的虚拟货币面额（别名：.coinValue(10000)）
        .allowWithdraw(true)           // 允许从余额取出（默认 true）
        .allowDeposit(true)            // 允许存入余额（默认 true）
        .displayName('钻石币')          // 以下均为标准 KubeJS ItemBuilder 方法
        .texture('nekoshop:item/silver_coin')
        .color(0, '#55EEFF')
        .rarity('epic')
        .glow(true)
        .tooltip(Text.aqua('由 KubeJS 注册的高面额实体货币'))
})
```

> **提示**：建议将 `.value(...)` / `.allowWithdraw(...)` / `.allowDeposit(...)` 放在普通 `ItemBuilder` 方法（如 `.displayName(...)`、`.texture(...)`）之前链式调用。

---

## 2. 注册商店分类、商品组与商品（`server_scripts`）

所有商店数据操作统一在 **`NekoShopEvents.register`** 服务端事件中完成。

### 默认命名空间规则
在 KubeJS 事件中，任何不带命名空间的简写 ID（如 `'kjs_test'`）都会自动补全为 **`kubejs:<id>`**（即 `kubejs:kjs_test`）。如果要引用或移除数据包及其他命名空间下的条目，请填写完整 ID（如 `'mypack:materials'`）。

### 自动翻译键与彩色文本（`ShopText`）
所有 `name(...)`、`description(...)`、`lockHint(...)` 均由自定义 `ShopText` 包装器处理，无重载歧义，支持三种写法：
1. **普通字符串（可直接带 `§` 颜色/格式码）**：
   - 自动转为 `Component.translatableWithFallback(自动翻译键, 你传入的字符串)`！
   - 自动翻译键格式：`nekoshop.<命名空间>.<类型>.<路径>[.<后缀>]`
     - `event.addCategory('special')` → 名称键 `nekoshop.kubejs.category.special`、描述键 `nekoshop.kubejs.category.special.desc`
     - `event.addGroup('rocks')` → 名称键 `nekoshop.kubejs.group.rocks`、描述键 `nekoshop.kubejs.group.rocks.desc`
     - `event.addOffer('quest_elytra')` → 名称键 `nekoshop.kubejs.offer.quest_elytra`、描述键 `nekoshop.kubejs.offer.quest_elytra.desc`、锁定提示键 `nekoshop.kubejs.offer.quest_elytra.lock_hint`
   - 示例：`.name('§d鞘翅（任务解锁）')` 既直接显示紫色文本，又可在资源包或 KubeJS 语言文件中用 `nekoshop.kubejs.offer.quest_elytra` 覆写翻译。
2. **直接传 `Component` / `Text.*`**：
   - 单节点纯文本样式组件（例如 `Text.lightPurple('鞘翅（任务解锁）')` 或 `Text.of('标题').color('#FF66CC').bold()`）会自动保留其完整 `Style`（包括 RGB 十六进制颜色），并转为 `translatableWithFallback(自动翻译键, 原文本)`，**同样支持本地化**！
   - 显式传入的 `Text.translate('my.custom.key')` 或 `.append(...)` 拼接组件则保持原样不变。
3. **手动指定翻译键 + fallback（双参数）**：
   - `.name('custom.key.name', '默认显示名称')`

### 直接传入 Builder 对象（`CategoryRef` / `GroupRef` / `OfferRef`）
`.category(...)`、`.group(...)` 以及全部 `event.remove*` 方法均可直接传入前面创建的 **Builder 对象**，也兼容字符串 ID 或 `ResourceLocation`：

```js
const cat = event.addCategory('supplies').name('日常补给')
const grp = event.addGroup('rocks').name('岩石补给组').maxUses(16).intervalReset(3600)

event.buy('rock_stone', 5, '16x minecraft:stone')
    .category(cat)   // 直接传 CategoryBuilder！
    .group(grp)      // 直接传 OfferGroupBuilder！
```

### 原生支持带数量的标签与 `InputItem`
`event.sell(...)`、`event.barter(...)` 与 `offer.costItem(...)` 直接接收 KubeJS 的 **`InputItem`**（底层 `ItemRequirement` 原生封装 `Ingredient`）：
- `'16x minecraft:rotten_flesh'`
- `'16x #minecraft:logs'`（商店 Tooltip 会自动展示 `#minecraft:logs` 标签名！）
- `Item.of('minecraft:diamond_sword', '{Damage:0}').weakNBT()`
- `Ingredient.of('#forge:ingots/iron').withCount(4)`

---

## 3. 完整服务端脚本示例

```js
// kubejs/server_scripts/nekoshop_example.js
NekoShopEvents.register(event => {
    // 1. 添加分类（ID: kubejs:kjs_test）
    const testCat = event.addCategory('kjs_test')
        .name('KJS 测试')
        .description('通过 KubeJS 注册的测试分类')
        .icon('minecraft:command_block')
        .sortOrder(100)

    // 2. 添加共享限额商品组（ID: kubejs:rocks）
    const rockGroup = event.addGroup('rocks')
        .name(Text.aqua('岩石补给组'))
        .description('所有岩石类商品共享每小时 16 次购买额度')
        .maxUses(16)
        .playerLimit()
        .intervalReset(3600)
        .highlightColor('#66CCFF')
        .sortOrder(10)

    // 3. 添加同组购买商品
    const rocks = [
        { id: 'rock_stone',     cost: 5, item: '16x minecraft:stone',     name: '石头',   order: 1 },
        { id: 'rock_deepslate', cost: 8, item: '16x minecraft:deepslate', name: '深板岩', order: 2 },
        { id: 'rock_granite',   cost: 5, item: '16x minecraft:granite',   name: '花岗岩', order: 3 }
    ]
    for (const r of rocks) {
        event.buy(r.id, r.cost, r.item)
            .category(testCat)
            .group(rockGroup)
            .name(r.name)
            .sortOrder(r.order)
    }

    // 4. 出售物品/标签换取货币
    event.sell('sell_logs', '16x #minecraft:logs', 25)
        .category(testCat)
        .name('原木收购（标签）')
        .maxUses(20)
        .playerLimit()
        .dailyReset()
        .sortOrder(20)

    event.sell('sell_diamond', 'minecraft:diamond', 200)
        .category(testCat)
        .name(Text.aqua('回收钻石'))
        .cooldown(5)
        .sortOrder(21)

    // 5. 以物易物与混合兑换
    event.barter('planks_to_charcoal', '16x #minecraft:planks', '4x minecraft:charcoal')
        .category(testCat)
        .name('木板换木炭')
        .sortOrder(30)

    event.addOffer('mixed_netherite_scrap')
        .category(testCat)
        .name(Text.red('精炼下界合金碎片'))
        .costItem('minecraft:diamond')
        .costCurrency(500)
        .rewardItem('minecraft:netherite_scrap')
        .linearScaling(0.25, 3.0)
        .maxUses(5)
        .playerLimit()
        .dailyReset()
        .sortOrder(31)

    // 6. 需要任务解锁的商品（可在 FTB Quests 商店解锁奖励选择器中直接搜到 kubejs:quest_elytra）
    event.buy('quest_elytra', 10000, 'minecraft:elytra')
        .category(testCat)
        .name('§d鞘翅（任务解锁）')
        .description('§7售价刚好 §b1 枚钻石币（10000 NC）§7，完成对应任务后解锁购买')
        .requireUnlock()
        .lockHint('§e需要完成 FTB Quests 中的对应解锁任务')
        .maxUses(1)
        .playerLimit()
        .neverReset()
        .allowBulk(false)
        .sortOrder(100)
})
```

---

## 4. API 速查表

### `NekoShopRegisterEventJS`（`event`）

| 方法 | 说明 |
| :--- | :--- |
| `addCategory(id)` / `category(id, builder => ...)` | 创建并返回 `CategoryBuilder` |
| `removeCategory(ref)` | 移除分类（支持传 `CategoryBuilder`、`ShopCategory`、`ResourceLocation` 或字符串 ID） |
| `addGroup(id)` / `group(id, builder => ...)` | 创建并返回 `OfferGroupBuilder` |
| `removeGroup(ref)` | 移除商品组（支持传 `OfferGroupBuilder` 或 ID） |
| `addOffer(id)` / `offer(id, builder => ...)` | 创建并返回 `OfferBuilder` |
| `buy(id, currencyCost, rewardItemStack)` | 快捷创建购买条目（货币 → 物品） |
| `sell(id, inputItem, currencyReward)` | 快捷创建出售条目（物品/标签 → 货币） |
| `barter(id, inputItem, rewardItemStack)` | 快捷创建以物易物条目（物品/标签 → 物品） |
| `removeOffer(ref)` | 移除单个商品（支持传 `OfferBuilder` 或 ID） |
| `removeOffersByCategory(categoryRef)` | 移除指定分类下的全部商品 |
| `removeOffersByGroup(groupRef)` | 移除指定商品组下的全部商品 |
| `clearOffers()` / `clearAll()` | 清空所有商品（或清空全部分类、商品组、商品与数据包货币） |
| `addCoin(itemStack, value)` / `addCoin(itemStack, value, allowWithdraw, allowDeposit)` | 将普通物品映射为实体货币 |
| `removeCoin(itemId)` | 移除数据包/脚本注册的实体货币映射 |

### `CategoryBuilder`
- `name(text)` / `name(key, fallback)` · `description(text)` / `description(key, fallback)`
- `icon(itemStack)` / `iconItem(itemId)`
- `sortOrder(int)` · `enabled(boolean)` · `requiredAdvancement(advId)` · `minPermissionLevel(int)`

### `OfferGroupBuilder`
- `name(text)` / `name(key, fallback)` · `description(text)` / `description(key, fallback)`
- `maxUses(int)` · `limitScope(str)` / `playerLimit()` / `teamLimit()` / `globalLimit()`
- `resetPolicy(str)` / `neverReset()` / `dailyReset()` / `weeklyReset()` / `monthlyReset()` / `intervalReset(seconds)` / `mcDayReset(days)`
- `resetInterval(seconds)` · `alignFixedWindow(boolean)` · `mcDayInterval(days)` · `cooldown(seconds)`
- `highlightColor(color)` *（支持 `'#66CCFF'`、`'aqua'`、`0x66CCFF`、`Color.CYAN`）* · `sortOrder(int)`

### `OfferBuilder`
- **归属与文本**：`category(categoryRef)` · `group(groupRef)` · `name(text)` · `description(text)` · `type(str)` · `sortOrder(int)` · `enabled(boolean)`
- **输入与输出**：
  - `costCurrency(long)` *（别名 `currencyInput`）* · `costItem(inputItem)` · `costItem(itemStack, strictNbt)` · `costIngredient(ingredient, count)` · `costTag(tagId, count)`
  - `rewardCurrency(long)` *（别名 `currencyOutput`）* · `rewardItem(itemStack)` *（别名 `outputItem`）*
- **限购与重置**：
  - `maxUses(int)` · `limitScope(str)` / `playerLimit()` / `teamLimit()` / `globalLimit()`
  - `resetPolicy(str)` / `neverReset()` / `dailyReset()` / `weeklyReset()` / `monthlyReset()` / `intervalReset(seconds)` / `mcDayReset(days)`
  - `alignFixedWindow(boolean)` · `cooldown(seconds)`
- **涨价与账户**：
  - `accountPolicy(str)` / `personalOnly()` / `teamOnly()`
  - `priceScaling(mode, step, maxMultiplier)` / `linearScaling(step, maxMultiplier)` / `multiplicativeScaling(step, maxMultiplier)`
- **解锁与前置条件**：
  - `requiredAdvancement(advId)` · `minPermissionLevel(int)` · `allowedDimension(dimId)` · `allowedDimensions(dims...)`
  - `requireUnlock()` / `requireUnlock(boolean)` · `unlockKey(key)` · `lockHint(text)` · `requiredFtbQuest(questHexId)`
- **展示与交付**：
  - `hideWhenLocked(boolean)` · `hideWhenSoldOut(boolean)` · `allowBulk(boolean)` · `maxPerTransaction(int)` · `dropOverflow(boolean)`
