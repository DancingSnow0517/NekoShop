[← 返回主页](../README_zh.md) · [English](integrations_and_config.md) | **简体中文** · [数据包指南](datapack_zh.md) · [KubeJS 指南](kubejs_zh.md)

# 模组联动与配置指南

以下联动模组均为**可选软依赖**；仅安装 Forge 1.20.1 与 LDLib 1 即可独立运行 NekoShop 全部核心功能。

---

## 1. FTB Library 联动

安装 **FTB Library** 后：
- 自动在背包界面侧边栏添加 **NekoShop 商店** 快捷入口按钮（使用便携商店终端图标）。
- 服务端可通过 `shop.allowFtbSidebarOpen`（默认 `true`）控制是否允许通过侧边栏打开商店。

---

## 2. FTB Teams 联动

安装 **FTB Teams** 且服务端启用 `team.enableTeamAccount = true` 时：
- 加入多人队伍（Party Team）后，玩家可同时使用 **个人账户** 与 **团队账户**。
- 可在商店左下角图标或可拖动的「余额管理」弹窗顶部账户卡片中一键切换当前账户。
- **右键存币自动遵循账户偏好**：手持实体货币右键（或潜行+右键整组存入）时，会自动存入客户端当前偏好的账户（个人或团队；未入队或关闭团队功能时自动安全退回个人账户）。
- **队伍提现 / 转出权限设置**：
  - 在 **FTB Teams 队伍设置 → NekoShop 商店 → 允许成员提现/转出团队账户**（`nekoshop:allow_member_withdraw`，默认开启）中可逐队控制权限。
  - 关闭后，仅**队长与官员**可以从团队账户提现为实体货币或将团队资金划转至个人账户；普通队员仍可使用团队余额兑换商品或向团队账户存钱。
- **队伍解散自动退还**：
  - 当多人队伍解散时，团队账户中剩余的全部余额会自动退还至队长的个人账户（队长离线时会暂存待领队列，上线即到账）。

---

## 3. FTB Quests 联动

安装 **FTB Quests** 后，NekoShop 提供两种自定义任务奖励：

### A. 解锁商店商品（`nekoshop:unlock_offer`）
- 用于解锁启用了 `require_unlock: true` 的指定商品 ID（如 `kubejs:quest_elytra`）或共享解锁键 `unlock_key`（如 `mypack:tier_2`）。
- **固定立即自动生效**（`RewardAutoClaim.ENABLED`），完成任务即刻解锁，无需玩家额外点击领取。
- **内置可搜索选择器界面**：在任务编辑模式点击目标字段时，会弹出带搜索栏的选择列表，支持按「全部 / 仅商品 / 仅解锁键」筛选，也支持手动输入尚未添加的自定义 ID 或解锁键。
- 奖励图标以对应商品为主体，并在右下角叠加迷你商店终端角标，避免被玩家误认为直接发放物品的奖励。

### B. 虚拟货币奖励（`nekoshop:currency`）
- 领取后直接发放指定数量的虚拟货币。
- 支持勾选「发放到团队账户（无队伍时退回个人）」。

### C. 商品直接绑定前置任务
- 除了解锁奖励外，也可以在商品规则中直接配置 `rules.required_ftb_quest`（数据包）或 `.requiredFtbQuest('任务十六进制ID')`（KubeJS），玩家完成对应任务后自动开放购买。

---

## 4. JEI 联动

客户端安装 **JEI**（`15.2+`）后自动启用：
- **查合成/获取（`R` 键）**：对任意物品按 `R` 即可查看商店中所有可**购买**、**以物易物**或**混合兑换**获得该物品的条目。
- **查用途/出售（`U` 键）**：对任意物品（含标签匹配物品，如 `#minecraft:logs` 下的任意原木）按 `U` 即可查看商店中所有可**出售**、**以物易物**或**混合消耗**该物品的条目。
- **催化入口**：对 **便携商店终端** 或任意 **实体货币**（含内置猫币与 KubeJS `'nekoshop:coin'` 注册的货币）按 `U`，可直接打开 NekoShop 商店全条目列表。
- **热重载实时同步**：执行 `/reload` 或 `/kubejs reload server_scripts` 后，客户端会自动通过 `ModIntegrations` 刷新 JEI 中的商店条目，无需重启游戏。
- **完整规则展示**：界面显示交易类型标签、货币消耗/收益、商品组高亮条与限购/冷却/涨价/解锁提示；标记了 `hide_when_locked: true` 的隐藏商品会自动从 JEI 中排除。

---

## 5. 配置文件说明

### 服务端配置（`<存档目录>/serverconfig/nekoshop-server.toml`）

| 配置项 | 默认值 | 说明 |
| :--- | :--- | :--- |
| `currency.symbol` | `"NC"` | 货币金额后显示的单位符号 |
| `currency.initialBalance` | `0` | 新玩家首次进入存档发放的初始个人余额 |
| `currency.maxBalance` | `9223372036854775807` | 单个个人/团队账户允许的最高余额上限 |
| `currency.withdrawTaxRate` | `0.0` | 虚拟余额取出为实体货币时的税率（`0.0`–`0.95`） |
| `currency.depositTaxRate` | `0.0` | 实体货币存入虚拟余额时扣除的税率（`0.0`–`0.95`） |
| `team.enableTeamAccount` | `true` | 是否在服务端启用 FTB Teams 团队共享账户功能 |
| `shop.enableRightClickDeposit` | `true` | 是否允许手持实体货币右键/潜行右键直接存入 |
| `shop.allowFtbSidebarOpen` | `true` | 是否允许通过 FTB Library 侧边栏按钮打开商店 |

### 客户端配置（`config/nekoshop-client.toml`）

在商店界面内切换以下选项时会自动持久化保存：

| 配置项 | 可选值 / 默认值 | 说明 |
| :--- | :--- | :--- |
| `ui.displayMode` | `LIST` / `CARD`（默认 `LIST`） | 记忆商店列表 / 卡片视图模式 |
| `ui.sortMode` | `SMART` / `NAME`（默认 `SMART`） | 记忆商店智能 / 名称排序方式 |
| `ui.selectedCategory` | `""` | 记忆上次选中的商品分类 ID（空字符串表示「全部」） |
| `ui.preferredAccount` | `PERSONAL` / `TEAM`（默认 `PERSONAL`） | 记忆偏好的当前账户，同时用于商店交易与右键存币 |

---

## 6. 数据存储结构（按需加载）

NekoShop 将不同作用域的数据拆分存储，避免将所有玩家数据堆砌在单一全局存档文件中：
- **个人余额、收藏、已解锁项与个人限购记录**：通过 Forge Capability 存储在玩家自身实体存档中（`ForgeCaps → nekoshop:player_shop_data`），随玩家上线按需加载、死亡重生自动保留。
- **团队余额与团队限购记录**：直接存储在 FTB Teams 队伍数据的 `extraData`（`nekoshop` 复合标签）中。
- **全服限购记录与离线待发放队列**：存储在轻量 `SavedData`（`data/nekoshop_global.dat`）中，玩家上线时自动结算离线退还与任务解锁。
