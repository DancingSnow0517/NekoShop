<div align="center">

# NekoShop

**面向 Minecraft Forge 1.20.1 的数据驱动 & KubeJS 虚拟货币商店模组**

[English](README.md) | **简体中文**

</div>

---

## 文档目录

| 文档 | 简体中文 | English |
| :--- | :--- | :--- |
| **数据包配置指南**（实体货币、分类、商品组、商品与规则） | [docs/datapack_zh.md](docs/datapack_zh.md) | [docs/datapack.md](docs/datapack.md) |
| **KubeJS 6 脚本指南**（货币构建器、`NekoShopEvents.register`、类型包装器） | [docs/kubejs_zh.md](docs/kubejs_zh.md) | [docs/kubejs.md](docs/kubejs.md) |
| **模组联动与配置文件**（FTB Teams / Quests / Library、双端配置、存储说明） | [docs/integrations_and_config_zh.md](docs/integrations_and_config_zh.md) | [docs/integrations_and_config.md](docs/integrations_and_config.md) |

---

## 核心特性

- **统一虚拟货币系统**
  - **个人账户**：直接存储于玩家实体 Capability 中，按需加载，死亡不丢失。
  - **团队账户**（可选，需安装 **FTB Teams**）：存储于队伍 `extraData` 中；支持在 FTB Teams 队伍设置中配置普通成员提现/转出权限（`allow_member_withdraw`）；队伍解散时余额自动退还给队长。
  - **实体货币系统**：内置铜猫币（`1`）、银猫币（`10`）、金猫币（`100`）、白金猫币（`1000`），并支持通过数据包或 KubeJS（`'nekoshop:coin'`）扩展任意面额。手持右键存入 1 枚（潜行+右键存入整组），自动存入客户端当前选中的偏好账户（个人或团队）。
- **四种交易模式**
  - **货币购买（Buy）**：虚拟货币 → 物品
  - **物品出售（Sell）**：物品 / 标签 / Ingredient → 虚拟货币
  - **以物易物（Barter）**：物品 / 标签 / Ingredient → 物品
  - **混合交易（Mixed）**：支持货币与多物品在输入/输出两侧任意组合
- **完善的限购规则与商品组**
  - 支持单商品限购与 **商品组共享额度**（`player` 个人 / `team` 团队 / `global` 全服），支持多种重置策略（`interval` 间隔、`daily` 每日、`weekly` 每周、`monthly` 每月、`mc_day` 游戏日、`never` 永久），支持单次冷却、线性/指数阶梯涨价、账户类型限制，以及进度、维度、权限、FTB 任务、解锁键等前置条件。
  - 同组商品自动相邻排列，悬浮时在列表/卡片模式下同步触发分组高亮光晕；进入冷却或等待额度重置时叠加暗色倒计时遮罩。
- **现代化 LDLib 1 商店界面**
  - 半透明暗色玻璃主题，支持搜索、列表/卡片视图切换、智能/名称排序、商品收藏、鼠标离开后延迟重排（防止连点买错），并持久化客户端 UI 偏好（`config/nekoshop-client.toml`）。
  - **可拖动「余额管理」浮动面板**：支持弹窗内一键切换个人/团队账户、点击硬币面额取出、指定金额智能拆币取出、一键全存以及个人与团队账户双向划转。
  - 可通过 **便携商店终端**（自带 3D 手持模型与双手捧持动作）或 **FTB Library** 侧边栏按钮打开商店。
- **数据驱动 + 原生 KubeJS 6 支持**
  - 支持数据包（`data/<命名空间>/nekoshop/...`）与 KubeJS 6 脚本两种配置方式，并支持 `/reload` 与 `/kubejs reload server_scripts` 热重载实时同步给所有在线玩家。

---

## 依赖说明

| 依赖模组 | 类型 | 说明 |
| :--- | :--- | :--- |
| **Minecraft Forge 1.20.1**（`47.4+`） | 必需 | 基于 `47.4.29` 构建与测试 |
| **LDLib 1**（`1.0.52+`） | 必需 | 提供商店界面与双端同步 |
| **FTB Library** | 可选 | 在背包界面侧边栏添加 NekoShop 快捷入口按钮 |
| **FTB Teams** | 可选 | 启用团队共享账户、团队共享额度与队伍提现权限设置 |
| **FTB Quests** | 可选 | 添加「解锁商店商品（`nekoshop:unlock_offer`）」与「虚拟货币奖励（`nekoshop:currency`）」两种任务奖励 |
| **KubeJS 6**（`2001.6+`）与 **Rhino** | 可选 | 启用 `'nekoshop:coin'` 货币物品构建器与 `NekoShopEvents.register` 服务端事件 |
| **JEI**（`15.2+`） | 可选 | 支持按 `R` / `U` 查询可购买、可出售、以物易物与混合兑换，并随热重载实时更新 |

---

## 快速上手

### 1. 使用数据包添加商品
创建 `data/mypack/nekoshop/offers/buy_diamond.json`：

```json
{
  "category": "mypack:materials",
  "name": "钻石",
  "description": "使用虚拟货币购买钻石。",
  "inputs": {
    "currency": 50
  },
  "outputs": {
    "items": [
      { "item": "minecraft:diamond", "count": 1 }
    ]
  },
  "rules": {
    "max_uses": 5,
    "limit_scope": "player",
    "reset_policy": "daily"
  }
}
```

在游戏内执行 `/reload` 即可生效并自动同步给所有玩家。完整字段详见 [docs/datapack_zh.md](docs/datapack_zh.md)。

### 2. 使用 KubeJS 6 注册货币与商品
`kubejs/startup_scripts/nekoshop_coins.js`：
```js
StartupEvents.registry('item', event => {
    event.create('diamond_coin', 'nekoshop:coin')
        .value(10000)
        .displayName('钻石币')
        .texture('nekoshop:item/silver_coin')
        .color(0, '#55EEFF')
        .glow(true)
})
```

`kubejs/server_scripts/nekoshop.js`：
```js
NekoShopEvents.register(event => {
    const supplies = event.addCategory('supplies')
        .name('日常补给')
        .icon('minecraft:chest')

    event.buy('starter_iron', 15, '4x minecraft:iron_ingot')
        .category(supplies)

    event.sell('sell_logs', '16x #minecraft:logs', 25)
        .category(supplies)
})
```

修改服务端脚本后在游戏内执行 `/kubejs reload server_scripts` 即可热重载生效。完整 API 详见 [docs/kubejs_zh.md](docs/kubejs_zh.md)。
