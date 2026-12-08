# 装修记账 Android App 设计与开发规划

## 1. 产品定位与已确认的核心决策

面向个人/家庭装修场景的**纯本地离线 Android 记账与预算管理 App**，核心解决“总预算防超支、合同分期（定金/中期/尾款）与零星支出自由组合、凭证留存与对账”三大痛点。

| 决策维度 | 已确认方案 |
| :--- | :--- |
| **自由组合模型** | **「项目/单子」聚合模式**：可建“窗户”“装修公司”等项目挂多笔分期款；零星开销直接记单笔；事后可随时将零星支出批量归并到已有/新建项目，或从项目拆出 |
| **预算与尾款体系** | **四层总预算漏斗**：总预算 = `已实付` + `已签待付尾款` + `待购预估` + `剩余机动预算`；项目可选填「合同总价」自动算尾款 |
| **未付分期管理** | 项目支持可选**「待付计划节点」**（金额、触发条件、预计日期），付款时一键转已付并可微调实付金额；无计划时直接按合同价算剩余尾款 |
| **横向归类** | 内置可自定义**大类**（硬装/主材/门窗定制/全屋定制/家电/软装等）+ 可选**自由多标签**（如 `#厨房` `#国补`） |
| **记录内容与特殊账务** | 金额、日期、款项节点、备注 + **凭证图片**（合同/发票/收据/转账截图）+ **商家与联系方式** + **付款方式与付款人** + **退款冲减** + **合同外增项** + **手动标记已结清** |
| **扩展范围** | 单账本 + **「待购清单/预估项」**（未下单先填预估价计入预算规划，决定购买后一键转为项目或单笔支付） |
| **存储与备份导出** | 纯本地离线（Room SQLite + 本地压缩图片）+ **一键含图 ZIP 备份/还原** + **Excel (`.xlsx`) / CSV 对账导出** |
| **技术栈** | 原生 Android：**Kotlin + Jetpack Compose (Material 3) + Room**（Min SDK 26 / Android 8.0+，Target SDK 35） |
| **视觉风格** | **Style D · 摩登陶土黑卡风**（炭黑高对比预算主卡 + 陶土红 `#C85A32` 强调色 + 暖画廊底色 `#F2F0EC`，完整支持浅色 & 暗黑模式） |

---

## 2. 核心数据模型（Room SQLite）

> **金额精度原则**：所有金额字段统一使用 `Long` 存储，单位为 **分（Fen，1 元 = 100 分）**，彻底杜绝浮点精度误差。

```mermaid
erDiagram
    BUDGET_CONFIG {
        int id PK
        string bookName
        long totalBudgetFen
        boolean includeWishlistInRemaining
        string themeMode
        long updatedAt
    }

    CATEGORY {
        long id PK
        string name
        string iconKey
        string colorHex
        int sortOrder
        boolean isArchived
    }

    PROJECT {
        long id PK
        string name
        long categoryId FK
        string status "ACTIVE | SETTLED"
        long contractTotalFen "nullable"
        string vendorName
        string vendorContact
        string vendorPhone
        string note
        long createdAt
        long settledAt "nullable"
    }

    PAYMENT_PLAN {
        long id PK
        long projectId FK
        string title
        long amountFen
        string triggerCondition
        long dueDate "nullable"
        string status "PENDING | PAID | SKIPPED"
        long linkedPaymentId "nullable"
        int sortOrder
    }

    PAYMENT {
        long id PK
        long projectId FK "nullable(零星)"
        long categoryId FK
        string type "CONTRACT | ADDON | REFUND | LOOSE"
        string stageLabel
        long amountFen "正数，方向由type决定"
        boolean affectsContract "退款/归并时是否影响原合同余额"
        long paidAt
        string paymentMethod
        string payer
        string vendorName
        string note
        long createdAt
    }

    WISHLIST_ITEM {
        long id PK
        string name
        long categoryId FK
        long estimatedAmountFen
        string status "PLANNED | CONVERTED | DROPPED"
        string convertedType "PROJECT | PAYMENT | null"
        long convertedTargetId "nullable"
        string note
        long createdAt
    }

    TAG {
        long id PK
        string name
    }

    ATTACHMENT {
        long id PK
        string ownerType "PROJECT | PAYMENT | WISHLIST"
        long ownerId
        string relativePath
        string caption
        long createdAt
    }

    CATEGORY ||--o{ PROJECT : classifies
    CATEGORY ||--o{ PAYMENT : classifies
    CATEGORY ||--o{ WISHLIST_ITEM : classifies
    PROJECT ||--o{ PAYMENT_PLAN : schedules
    PROJECT ||--o{ PAYMENT : aggregates
```

*(此外通过 `project_tags(projectId, tagId)` 与 `payment_tags(paymentId, tagId)` 两张关联表支持自由多标签。)*

---

## 3. 核心账务口径与组合流转规则

### 3.1 项目级计算公式
对于任意项目 $P$：
- **合同内已付净额** $= \sum \text{CONTRACT} - \sum (\text{REFUND where affectsContract = true})$
- **增项净额** $= \sum \text{ADDON} - \sum (\text{REFUND where affectsContract = false})$
- **项目实际总已付** $= \text{合同内已付净额} + \text{增项净额}$
- **项目待付尾款**：
  1. 若 `status == SETTLED`（已结清）：`待付尾款 = 0`（防止实际尾款抹零少付几百块导致尾款长期虚挂）
  2. 若 `status == ACTIVE` 且 `contractTotalFen != null`：`待付尾款 = max(0, contractTotalFen - 合同内已付净额)`  
     > **关键设计**：标记为 `ADDON`（合同外增项）的款项会增加“项目实际总已付”并扣减总预算，但**不会**错误冲抵原合同的待付尾款。
  3. 若 `status == ACTIVE` 且 `contractTotalFen == null`：`待付尾款 = sum(status == PENDING 的计划节点金额)`（若既无合同价也无计划节点，则待付为 `0`，项目仅做已付汇总）。

### 3.2 总预算四层漏斗
- **已实付（Paid）** $= \sum \text{全部项目实际总已付} + \sum \text{零星支出} - \sum \text{零星退款}$
- **已签待付（Committed Due）** $= \sum \text{全部进行中项目的待付尾款}$
- **待购预估（Wishlist Planned）** $= \sum \text{全部 PLANNED 状态待购项预估价}$
- **剩余机动预算（Remaining）** $= \text{总预算} - \text{已实付} - \text{已签待付} - (\text{待购预估，可一键开关是否计入})$  
  当结果 `< 0` 时，主卡高亮提示 **预计超支 ¥X**。

### 3.3 自由组合与流转闭环
1. **待付计划 → 一键转已付**：点击项目里的“尾款 ¥15,000（确认已付）”，弹出预填好的记账面板，可直接修改实付金额（例如验收扣款后实付 ¥14,800）、补充付款方式和转账截图，保存后自动生成正式 `PAYMENT` 并将该计划节点标为 `PAID`。
2. **零星支出 ⇄ 项目自由组合**：
   - 在「明细」页长按多选若干条零星支出 → **「归入已有项目」**或**「合并为新项目」**；归入含合同价的项目时可一键选择“计入原合同进度”或“作为合同外增项”。
   - 在「项目详情」页可对任意一条支付执行**「移出为零星支出」**或**「转移至其他项目」**。
3. **待购清单 → 正式购买**：点击待购项（如“美的嵌入式冰箱 估 ¥6,500”）→ 选择**「转为分期项目」**（预估价可带入合同价或重填）或**「转为单笔支付」**（一次买断），原待购项自动归档为 `CONVERTED`，避免在预算里重复占用。

---

## 4. 页面结构与核心交互（4 Tab 架构）

```mermaid
flowchart LR
    NAV[底部 4 Tab 导航 + 悬浮记一笔]
    NAV --> T1[总览 Home]
    NAV --> T2[项目 Projects]
    NAV --> T3[明细 Ledger]
    NAV --> T4[统计与备份 Stats]

    T1 --> H1[黑卡四层预算仪表盘]
    T1 --> H2[近期待付快捷确认]
    T1 --> H3[重点进行中项目]
    T1 --> H4[待购 & 最近零星]

    T2 --> P1[进行中 / 已结清 / 待购清单]
    P1 --> PD[项目详情页: 进度/商家拨号/合同照/待付计划/已付流水/归并/结清]

    T3 --> L1[搜索 + 多维筛选]
    T3 --> L2[长按多选 → 自由归并成项目]

    T4 --> S1[分类占比 / 月度趋势 / 项目排行 / 付款人汇总]
    T4 --> S2[ZIP 含图备份还原 + Excel/CSV 导出 + 词典设置]
```

### 快速记一笔（Bottom Sheet，目标 5 秒完成）
- **顶部类型切换**：`项目付款` / `零星单笔` / `合同增项` / `退款`
- **必填核心区**：大号金额输入 + 所属项目选择器（支持当下直接新建项目）+ 节点快捷胶囊（`定金` `预付款` `中期款` `尾款` `全款` + 自定义输入）+ 大类（选项目时自动继承）+ 付款日期
- **一键添凭证**：直接调用系统拍照或相册多选，缩略图横向预览
- **轻量化选填区**：付款方式（微信/支付宝/银行卡/信用卡/现金）、付款人（我/伴侣等）、商家、标签、备注

---

## 5. 视觉设计规范（Style D · 摩登陶土黑卡风）

| Token | 浅色模式 (Light) | 暗黑模式 (Dark) | 用途 |
| :--- | :--- | :--- | :--- |
| `Canvas` | `#F2F0EC` | `#101113` | 页面画廊暖灰/深黑底色 |
| `Surface` | `#FFFFFF` | `#1A1B1E` | 项目卡、列表卡、弹窗表面 |
| `Border` | `#E5E1D9` | `#2A2B30` | 细腻 1dp 卡片描边 |
| `HeroCard` | `#212226 → #151619` | `#282320 → #1B1817` | 首页/项目详情高对比炭黑主卡 |
| `Primary (Terracotta)` | `#C85A32` | `#E8764B` | FAB、主操作按钮、选中态强调 |
| `Semantic Paid` | `#4CAF88` | `#5AC49B` | 已实付进度条与状态胶囊 |
| `Semantic Due` | `#E07043` | `#EC8257` | 已签待付尾款、增项徽标 |
| `Semantic Planned` | `#9DA7B8` | `#A8B3C6` | 待购清单预估段 |
| `Semantic Overrun` | `#D9383A` | `#F06062` | 预算超支警告 |

- **排版**：金额一律使用 `fontFeatureSettings = "tnum"` 等宽对齐数字，突出“真正剩余机动预算”与“待付尾款”视觉重心。
- **组件质感**：卡片 `16dp` 圆角、黑卡柔和投影、胶囊形悬浮「+ 记一笔」按钮、简洁底栏图标+文字。

---

## 6. 技术实现与备份/导出细节

- **架构模式**：单 Activity + Jetpack Compose + MVVM + Clean Repository + `StateFlow`（使用轻量 `AppContainer` 依赖注入，编译快且零多余框架复杂度）
- **图片凭证处理**：
  - 使用 Android 官方 `PickVisualMedia`（无需敏感存储权限）与 `TakePicture` + `FileProvider`
  - 存入应用私有目录 `files/attachments/` 前自动压缩（长边 ≤ 1920px、JPEG 85%），保留发票清晰度同时控制单张约 150–300KB
  - 全屏查看支持双指缩放与左右翻页
- **一键完整备份与还原（ZIP）**：
  - 通过 Android 系统文件选择器（SAF `CreateDocument` / `OpenDocument`）导出/导入 `.zip`
  - 包内结构：`backup_meta.json` + `data.json`（全表结构化快照，升级版本兼容更稳）+ `attachments/*`
  - 还原前先做校验与原子事务写入，失败不破坏现有数据
- **对账导出（Excel `.xlsx` & CSV）**：
  - 纯 Kotlin 轻量 OpenXML 生成标准 `.xlsx`（无臃肿依赖），内置 4 张 Sheet：**预算总览、项目进度、支付明细、待购清单**
  - 同时提供 UTF-8 BOM `.csv` 单表导出，支持直接通过系统分享发微信/存网盘

---

## 7. 开发与本地打包路线图

1. **阶段 0 · 环境与工程初始化**：通过 Homebrew 安装轻量 `android-commandlinetools` 及 Android SDK 35，在 `/Users/ningmeng/Desktop/装修` 初始化 Gradle + Kotlin + Compose 工程并验证 APK 编译跑通。
2. **阶段 1 · 数据层与账务引擎**：落地 Room 全套表结构、DAO、预置分类词典、核心算账引擎，并编写 JVM 单元测试验证所有边界（增项不扣原合同尾款、退款冲减、结清清零、合并/拆出、四层预算）。
3. **阶段 2 · 摩登陶土黑卡 UI 与核心流程**：实现 Theme/组件库、总览页、项目页（含待购清单）、项目详情页（含待付转已付）、明细页（筛选 + 多选合并）与快速记一笔 Sheet。
4. **阶段 3 · 凭证、统计与备份导出**：接入拍照/选图/缩放查看、分类/月度/项目/付款人统计图表、ZIP 含图备份还原与 Excel/CSV 导出。
5. **阶段 4 · 真机 APK 打包交付**：编译自签名 Release APK（直接传手机即可安装使用），并在真机安装清单和演示数据（可选一键清空）上做好验收入口。
