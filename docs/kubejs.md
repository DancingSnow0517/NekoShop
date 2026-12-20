[← Back to README](../README.md) · **English** | [简体中文](kubejs_zh.md) · [Datapack Guide](datapack.md) · [Integrations & Config](integrations_and_config.md)

# KubeJS 6 Integration Guide

When **KubeJS 6** (`2001.6+`) and **Rhino** are installed, NekoShop automatically loads its built-in KubeJS plugin via `kubejs.plugins.txt`.

- **Startup Scripts** (`kubejs/startup_scripts/`): Register custom physical coin items with the `'nekoshop:coin'` item builder.
- **Server Scripts** (`kubejs/server_scripts/`): Register, modify, or remove categories, shared-quota groups, offers, and physical coins in `NekoShopEvents.register(...)`.
- **Hot Reload**: Run `/kubejs reload server_scripts` (or `/reload`) in-game — changes immediately rebuild and sync to all online clients!

---

## 1. Custom Physical Coin Builder (`startup_scripts`)

Use `'nekoshop:coin'` as the item type in `StartupEvents.registry('item', ...)`.
Items created this way subclass `PhysicalCoinItem` directly, so NekoShop automatically adds them to the Balance Manager withdrawal grid and supports right-click depositing without needing any datapack JSON.

```js
// kubejs/startup_scripts/nekoshop_coins.js
StartupEvents.registry('item', event => {
    event.create('diamond_coin', 'nekoshop:coin')
        .value(10000)                  // Virtual currency value per coin (alias: .coinValue(10000))
        .allowWithdraw(true)           // Allow withdrawing balance into this coin (default: true)
        .allowDeposit(true)            // Allow depositing this coin into balance (default: true)
        .displayName('Diamond Coin')   // Standard KubeJS ItemBuilder methods all work
        .texture('nekoshop:item/silver_coin')
        .color(0, '#55EEFF')
        .rarity('epic')
        .glow(true)
        .tooltip(Text.aqua('High-denomination KubeJS coin'))
})
```

> **Tip:** Put `.value(...)` / `.allowWithdraw(...)` / `.allowDeposit(...)` before standard `ItemBuilder` methods (`.displayName(...)`, `.texture(...)`, etc.) for clean chaining.

---

## 2. Registering Shop Content (`server_scripts`)

All shop entries are managed in a single server event: **`NekoShopEvents.register`**.

### Default Namespace Rule
Any bare ID without a namespace (e.g. `'kjs_test'`) automatically resolves to **`kubejs:<id>`** (e.g. `kubejs:kjs_test`). To reference or remove an entry from another namespace (such as a datapack), pass the full ID (e.g. `'mypack:materials'`).

### Auto Translation Keys & Styled Text (`ShopText`)
Every `name(...)`, `description(...)`, and `lockHint(...)` accepts:
1. **Plain string** (with optional `§` formatting codes):
   - Auto-generates a `Component.translatableWithFallback(autoKey, str)` using your string as the fallback!
   - Key format: `nekoshop.<namespace>.<type>.<path>[.<suffix>]`
     - `event.addCategory('special')` → name key `nekoshop.kubejs.category.special`, desc key `nekoshop.kubejs.category.special.desc`
     - `event.addGroup('rocks')` → name key `nekoshop.kubejs.group.rocks`, desc key `nekoshop.kubejs.group.rocks.desc`
     - `event.addOffer('quest_elytra')` → name key `nekoshop.kubejs.offer.quest_elytra`, desc key `nekoshop.kubejs.offer.quest_elytra.desc`, lock hint key `nekoshop.kubejs.offer.quest_elytra.lock_hint`
   - Example: `.name('§dElytra (Quest Unlock)')` renders light purple **and** can be overridden in any resource pack / KubeJS lang file via `nekoshop.kubejs.offer.quest_elytra`!
2. **`Component` / `Text.*`**:
   - Single-node styled literal components like `Text.lightPurple('Elytra')` or `Text.of('Title').color('#FF66CC').bold()` preserve their full `Style` (including RGB hex colors) **and** are automatically wrapped as `translatableWithFallback(autoKey, text)` so they remain localizable!
   - Explicit `Text.translate('my.custom.key')` or composite components with `.append(...)` are kept as-is.
3. **Explicit key + fallback** (2-arg overload):
   - `.name('custom.key.name', 'Fallback Display Name')`

### Passing Builder Objects Directly (`CategoryRef` / `GroupRef` / `OfferRef`)
You do **not** have to repeat string IDs. `.category(...)`, `.group(...)`, and all `event.remove*` helpers accept **Builder objects**, data objects, `ResourceLocation`, or string IDs interchangeably:

```js
const cat = event.addCategory('supplies').name('Supplies')
const grp = event.addGroup('rocks').name('Rock Bundle').maxUses(16).intervalReset(3600)

event.buy('rock_stone', 5, '16x minecraft:stone')
    .category(cat)   // Passes CategoryBuilder directly!
    .group(grp)      // Passes OfferGroupBuilder directly!
```

### Counted Tags & Ingredients (`InputItem`)
`event.sell(...)`, `event.barter(...)`, and `offer.costItem(...)` accept KubeJS **`InputItem`** natively — so counted item stacks, counted tags, NBT filters, and ingredients all work out of the box:
- `'16x minecraft:rotten_flesh'`
- `'16x #minecraft:logs'` (automatically displays `#minecraft:logs` in tooltips!)
- `Item.of('minecraft:diamond_sword', '{Damage:0}').weakNBT()`
- `Ingredient.of('#forge:ingots/iron').withCount(4)`

---

## 3. Complete Server Script Example

```js
// kubejs/server_scripts/nekoshop_example.js
NekoShopEvents.register(event => {
    // 1. Category (ID: kubejs:kjs_test)
    const testCat = event.addCategory('kjs_test')
        .name('KJS Test')
        .description('Category registered via KubeJS')
        .icon('minecraft:command_block')
        .sortOrder(100)

    // 2. Shared-Quota Offer Group (ID: kubejs:rocks)
    const rockGroup = event.addGroup('rocks')
        .name(Text.aqua('Rock Supply Group'))
        .description('All rocks share 16 purchases per hour')
        .maxUses(16)
        .playerLimit()
        .intervalReset(3600)
        .highlightColor('#66CCFF')
        .sortOrder(10)

    // 3. Grouped Buy Offers
    const rocks = [
        { id: 'rock_stone',     cost: 5, item: '16x minecraft:stone',     name: 'Stone',     order: 1 },
        { id: 'rock_deepslate', cost: 8, item: '16x minecraft:deepslate', name: 'Deepslate', order: 2 },
        { id: 'rock_granite',   cost: 5, item: '16x minecraft:granite',   name: 'Granite',   order: 3 }
    ]
    for (const r of rocks) {
        event.buy(r.id, r.cost, r.item)
            .category(testCat)
            .group(rockGroup)
            .name(r.name)
            .sortOrder(r.order)
    }

    // 4. Sell Items / Tags for Currency
    event.sell('sell_logs', '16x #minecraft:logs', 25)
        .category(testCat)
        .name('Sell Logs')
        .maxUses(20)
        .playerLimit()
        .dailyReset()
        .sortOrder(20)

    event.sell('sell_diamond', 'minecraft:diamond', 200)
        .category(testCat)
        .name(Text.aqua('Sell Diamond'))
        .cooldown(5)
        .sortOrder(21)

    // 5. Barter (Item/Tag -> Item) & Multi-Input / Mixed
    event.barter('planks_to_charcoal', '16x #minecraft:planks', '4x minecraft:charcoal')
        .category(testCat)
        .name('Planks to Charcoal')
        .sortOrder(30)

    event.addOffer('mixed_netherite_scrap')
        .category(testCat)
        .name(Text.red('Refined Netherite Scrap'))
        .costItem('minecraft:diamond')
        .costCurrency(500)
        .rewardItem('minecraft:netherite_scrap')
        .linearScaling(0.25, 3.0)
        .maxUses(5)
        .playerLimit()
        .dailyReset()
        .sortOrder(31)

    // 6. Quest-Unlocked Offer (selectable inside FTB Quests reward picker as kubejs:quest_elytra)
    event.buy('quest_elytra', 10000, 'minecraft:elytra')
        .category(testCat)
        .name('§dElytra (Quest Unlock)')
        .description('§7Costs §b1 Diamond Coin (10000 NC)§7 after unlocking.')
        .requireUnlock()
        .lockHint('§eComplete the corresponding FTB Quest to unlock.')
        .maxUses(1)
        .playerLimit()
        .neverReset()
        .allowBulk(false)
        .sortOrder(100)
})
```

---

## 4. API Reference

### `NekoShopRegisterEventJS` (`event`)

| Method | Description |
| :--- | :--- |
| `addCategory(id)` / `category(id, builder => ...)` | Create & register a `CategoryBuilder` |
| `removeCategory(ref)` | Remove a category by `CategoryBuilder`, `ShopCategory`, `ResourceLocation`, or ID string |
| `addGroup(id)` / `group(id, builder => ...)` | Create & register an `OfferGroupBuilder` |
| `removeGroup(ref)` | Remove a group by `OfferGroupBuilder`, `OfferGroup`, `ResourceLocation`, or ID string |
| `addOffer(id)` / `offer(id, builder => ...)` | Create & register an `OfferBuilder` |
| `buy(id, currencyCost, rewardItemStack)` | Shorthand for `addOffer(id).costCurrency(cost).rewardItem(stack)` |
| `sell(id, inputItem, currencyReward)` | Shorthand for `addOffer(id).costItem(input).rewardCurrency(reward)` |
| `barter(id, inputItem, rewardItemStack)` | Shorthand for `addOffer(id).costItem(input).rewardItem(stack)` |
| `removeOffer(ref)` | Remove an offer by `OfferBuilder` or ID |
| `removeOffersByCategory(categoryRef)` | Remove all offers belonging to a category |
| `removeOffersByGroup(groupRef)` | Remove all offers belonging to a group |
| `clearOffers()` / `clearAll()` | Clear all offers (or all categories, groups, offers, and datapack coins) |
| `addCoin(itemStack, value)` / `addCoin(itemStack, value, allowWithdraw, allowDeposit)` | Map an ordinary item to a physical currency entry |
| `removeCoin(itemId)` | Remove a datapack/script physical coin mapping |

### `CategoryBuilder`
- `name(text)` / `name(key, fallback)` · `description(text)` / `description(key, fallback)`
- `icon(itemStack)` / `iconItem(itemId)`
- `sortOrder(int)` · `enabled(boolean)` · `requiredAdvancement(advId)` · `minPermissionLevel(int)`

### `OfferGroupBuilder`
- `name(text)` / `name(key, fallback)` · `description(text)` / `description(key, fallback)`
- `maxUses(int)` · `limitScope(str)` / `playerLimit()` / `teamLimit()` / `globalLimit()`
- `resetPolicy(str)` / `neverReset()` / `dailyReset()` / `weeklyReset()` / `monthlyReset()` / `intervalReset(seconds)` / `mcDayReset(days)`
- `resetInterval(seconds)` · `alignFixedWindow(boolean)` · `mcDayInterval(days)` · `cooldown(seconds)`
- `highlightColor(color)` *(accepts `'#66CCFF'`, `'aqua'`, `0x66CCFF`, `Color.CYAN`)* · `sortOrder(int)`

### `OfferBuilder`
- **Placement & Text**: `category(categoryRef)` · `group(groupRef)` · `name(text)` · `description(text)` · `type(str)` · `sortOrder(int)` · `enabled(boolean)`
- **Inputs & Outputs**:
  - `costCurrency(long)` *(alias `currencyInput`)* · `costItem(inputItem)` · `costItem(itemStack, strictNbt)` · `costIngredient(ingredient, count)` · `costTag(tagId, count)`
  - `rewardCurrency(long)` *(alias `currencyOutput`)* · `rewardItem(itemStack)` *(alias `outputItem`)*
- **Quotas & Resets**:
  - `maxUses(int)` · `limitScope(str)` / `playerLimit()` / `teamLimit()` / `globalLimit()`
  - `resetPolicy(str)` / `neverReset()` / `dailyReset()` / `weeklyReset()` / `monthlyReset()` / `intervalReset(seconds)` / `mcDayReset(days)`
  - `alignFixedWindow(boolean)` · `cooldown(seconds)`
- **Pricing & Account**:
  - `accountPolicy(str)` / `personalOnly()` / `teamOnly()`
  - `priceScaling(mode, step, maxMultiplier)` / `linearScaling(step, maxMultiplier)` / `multiplicativeScaling(step, maxMultiplier)`
- **Unlocks & Conditions**:
  - `requiredAdvancement(advId)` · `minPermissionLevel(int)` · `allowedDimension(dimId)` · `allowedDimensions(dims...)`
  - `requireUnlock()` / `requireUnlock(boolean)` · `unlockKey(key)` · `lockHint(text)` · `requiredFtbQuest(questHexId)`
- **UX & Delivery**:
  - `hideWhenLocked(boolean)` · `hideWhenSoldOut(boolean)` · `allowBulk(boolean)` · `maxPerTransaction(int)` · `dropOverflow(boolean)`
