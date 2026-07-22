# 桌面视觉重构实施计划

> **面向智能代理执行者：** 必须使用 `superpowers:executing-plans`（或推荐的 `superpowers:subagent-driven-development`）逐任务执行。本计划使用复选框跟踪进度。

**目标：** 在不改变任何预约、审批、报表、路由或请求行为的前提下，完成会议室预约系统的桌面优先视觉重构，并将登录页收敛为纯登录入口。

**架构：** 保留 Vue 3、Element Plus 与现有组件层级，以 `main.css` 的设计 token 和共享工作面样式统一桌面视觉。页面组件仅调整模板中的展示性结构、图标和类名；组合式请求状态、接口调用、数据写入与响应式断点不变。

**技术栈：** Vue 3、Vue Router、Element Plus、ECharts、Vite、Node 内置测试运行器。

## 全局约束

- 桌面主验收宽度为 `1280x720` 和 `1024x768`；移动端仍使用 `820px` 断点与既有抽屉、表格局部滚动。
- 仅使用纸白 `#fbfbf8`、中性底 `#edf1ee`、墨色 `#13292b`、次级文字 `#617274`、结构线 `#dbe4de`、主操作 `#0d625d`、悬停 `#084843`、浅蓝绿 `#dcefe9` 与信息蓝 `#2b6fb8` 作为本次核心 token。
- 工作面圆角为 `8px`，控件圆角为 `7px`；阴影仅用于登录面板和浮层。
- 不改 `frontend/src/services/api.js`、后端、数据库、路由、角色权限、预约规则、请求状态、错误提示、分页或数据写入行为。
- 不增加移动端卡片渲染器；`768x1024`、`390x844`、`320x568` 下文档 `scrollWidth` 必须等于 `clientWidth`。
- 登录页不得包含静态会议室、预约、楼宇、日程或流程示例数据；保留体验账号、提交、注册弹窗与 Enter 提交。
- 所有新建或修改的 Markdown 文档使用中文。

---

## 文件边界

- `frontend/test/visual-contract.test.js`：以静态源码契约防止登录页示例数据、导航文字标记和主题 token 回退。
- `frontend/src/styles/main.css`：全局色彩 token、Element Plus 覆盖、桌面布局、共享工作面和保留的移动端约束。
- `frontend/src/components/AppNavigation.vue`：侧栏品牌图标与产品文字，不修改菜单过滤和导航事件。
- `frontend/src/layouts/MainLayout.vue`：仅调整顶栏辅助说明的展示文案与语义层级。
- `frontend/src/components/MetricTile.vue`：工作台指标的展示结构类名。
- `frontend/src/views/OverviewView.vue`：工作台引导区和信息区的桌面视觉类名。
- `frontend/src/views/RoomsView.vue`：会议室卡片、筛选与可用时段工作面的展示类名。
- `frontend/src/views/BookingsView.vue`、`frontend/src/views/ApprovalsView.vue`、`frontend/src/views/AccountView.vue`、`frontend/src/views/ReportsView.vue`：表格、账户与报表工作面的桌面视觉类名和图表色彩。
- `frontend/src/views/LoginView.vue`：移除误导性的静态运营数字与日程示例，保留所有登录及注册逻辑。

## 任务 1：建立视觉源码契约

**文件：**
- 新建：`frontend/test/visual-contract.test.js`
- 修改：无

**接口：**
- 消费：`node:test`、`node:assert/strict`、`node:fs`。
- 产出：`visual-contract.test.js` 中的 3 个静态契约测试，供后续视觉任务回归使用。

- [ ] **步骤 1：编写失败测试**

```js
import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'

const source = (path) => readFileSync(new URL(path, import.meta.url), 'utf8')

test('登录页不渲染静态运营数据或日程示例', () => {
  const loginView = source('../src/views/LoginView.vue')
  for (const marker of ['login-insight', 'insight-strip', 'day-board', 'schedule-line', 'flow-row']) {
    assert.equal(loginView.includes(marker), false, `不应包含 ${marker}`)
  }
})

test('导航品牌使用办公楼图标而非单字标记', () => {
  const navigation = source('../src/components/AppNavigation.vue')
  assert.match(navigation, /<OfficeBuilding\s*\/>/)
  assert.doesNotMatch(navigation, /class="brand-mark">会</)
})

test('全局主题提供深蓝绿和中性纸白 token', () => {
  const styles = source('../src/styles/main.css')
  for (const token of ['#fbfbf8', '#edf1ee', '#13292b', '#0d625d', '#084843', '#dcefe9', '#2b6fb8']) {
    assert.match(styles, new RegExp(token, 'i'))
  }
})
```

- [ ] **步骤 2：运行测试并确认失败**

运行：`npm test -- --test-name-pattern="登录页不渲染|导航品牌使用|全局主题提供"`

预期：失败；当前源码仍包含 `login-insight` 与单字品牌标记，且尚未包含所需的十六进制 token。

- [ ] **步骤 3：保留测试文件，不修改生产源码**

确认测试只读取 `src` 文件，不模拟网络、路由或组件挂载；后续任务以最小生产改动让其通过。

- [ ] **步骤 4：完成该任务后执行完整前端测试**

运行：`npm test`

预期：视觉契约失败，其余既有功能测试通过。

- [ ] **步骤 5：提交检查点**

运行：`git status --short`

预期：只记录本任务范围内的新增测试；若仓库可提交且无用户无关改动，执行：`git add frontend/test/visual-contract.test.js && git commit -m "test: add desktop visual contracts"`。

## 任务 2：替换全局主题与共享桌面工作面

**文件：**
- 修改：`frontend/src/styles/main.css`
- 测试：`frontend/test/visual-contract.test.js`

**接口：**
- 消费：任务 1 的主题 token 契约与现有页面类名。
- 产出：`--bg`、`--surface`、`--ink`、`--muted`、`--line`、`--primary`、`--primary-deep`、`--primary-soft`、`--accent` 的新色彩值，以及可由全部页面复用的桌面工作面规则。

- [ ] **步骤 1：执行主题契约并确认失败**

运行：`npm test -- --test-name-pattern="全局主题提供"`

预期：失败，因为当前样式使用旧的 OKLCH 橄榄绿主题。

- [ ] **步骤 2：以明确十六进制 token 替换根变量和 Element Plus 主色变量**

```css
:root {
  --bg: #edf1ee;
  --surface: #fbfbf8;
  --surface-strong: #f3f6f3;
  --ink: #13292b;
  --muted: #617274;
  --line: #dbe4de;
  --primary: #0d625d;
  --primary-deep: #084843;
  --primary-soft: #dcefe9;
  --accent: #2b6fb8;
  --el-color-primary: #0d625d;
  --el-color-primary-dark-2: #084843;
}
```

将 `body` 改为纯中性背景，移除渐变和径向装饰；将主按钮改为白色文字配深蓝绿背景，保留现有禁用、焦点和 reduced-motion 规则。

- [ ] **步骤 3：重构共享工作面与桌面表格规则**

```css
.hero-panel,
.toolbar-panel,
.surface-block,
.room-card,
.login-panel {
  border-radius: 8px;
  background: var(--surface);
}

@media (min-width: 821px) {
  .surface-block,
  .toolbar-panel {
    border: 0;
    border-left: 3px solid var(--line);
  }

  .el-table {
    border-top: 1px solid var(--line);
    border-bottom: 1px solid var(--line);
  }
}
```

把指标块改为左侧强调线而非完整卡片边框；会议室 hover 仅改变边框或轻阴影，删除 `translateY`；保留 `@media (max-width: 820px)` 中现有的网格、抽屉、对话框与溢出规则。

- [ ] **步骤 4：运行主题契约和完整测试**

运行：`npm test`

预期：主题 token 契约通过；登录与导航契约仍失败；既有 16 个功能测试保持通过。

- [ ] **步骤 5：提交检查点**

运行：`git status --short`

预期：只包含本任务范围内的样式变更；若允许提交，执行：`git add frontend/src/styles/main.css && git commit -m "style: establish desktop visual foundation"`。

## 任务 3：重构导航、顶栏与工作台桌面层级

**文件：**
- 修改：`frontend/src/components/AppNavigation.vue`
- 修改：`frontend/src/layouts/MainLayout.vue`
- 修改：`frontend/src/components/MetricTile.vue`
- 修改：`frontend/src/views/OverviewView.vue`
- 修改：`frontend/src/styles/main.css`
- 测试：`frontend/test/visual-contract.test.js`

**接口：**
- 消费：`AppNavigation` 的 `manager` prop 与 `navigate(path)` 事件、`MetricTile` 的 `label`、`value`、`hint`、`icon` props。
- 产出：保留以上 props 和事件不变的品牌图标、紧凑顶栏与工作台信息层级。

- [ ] **步骤 1：运行导航契约并确认失败**

运行：`npm test -- --test-name-pattern="导航品牌使用"`

预期：失败，因为品牌标记仍为单字“会”。

- [ ] **步骤 2：替换导航品牌标记并保持菜单逻辑不变**

在 `AppNavigation.vue` 中把品牌标记改为：

```vue
<div class="brand-mark" aria-hidden="true">
  <el-icon><OfficeBuilding /></el-icon>
</div>
<div>
  <strong>会议室预约</strong>
  <span>Campus Operations</span>
</div>
```

保留 `menuItems`、`visibleMenuItems`、`handleSelect`、`manager` prop 和 `navigate` event 原样不变。

- [ ] **步骤 3：收紧顶栏和工作台视觉结构**

在 `MainLayout.vue` 中保留 `pageTitle`、角色标签、用户信息、退出确认和移动抽屉，仅将顶部辅助文案调整为简洁的“校园运营工作区”。在 `MetricTile.vue` 保留所有 props，将图标容器和内容容器赋予 `metric-tile-icon`、`metric-tile-copy` 等表现类；在 `OverviewView.vue` 保留 `loadDashboard`、`viewAllBookings` 和数据绑定，仅用紧凑的 `workspace-intro` 类包装现有引导内容。

- [ ] **步骤 4：补齐对应桌面样式**

```css
.metric-tile {
  border: 0;
  border-left: 3px solid var(--primary);
  border-radius: 0;
  background: transparent;
}

.workspace-intro h2 {
  max-width: 44rem;
  font-size: 24px;
  line-height: 1.3;
}
```

保留移动端 `.hero-panel` 纵向排列；不得修改按钮点击事件、路由跳转或任何接口调用。

- [ ] **步骤 5：运行视觉与功能测试**

运行：`npm test`

预期：导航契约通过；登录页契约仍失败；全部既有功能测试通过。

- [ ] **步骤 6：提交检查点**

运行：`git status --short`

预期：仅含导航、顶栏、指标、工作台及样式文件的本任务变更；若允许提交，执行：`git add frontend/src/components/AppNavigation.vue frontend/src/layouts/MainLayout.vue frontend/src/components/MetricTile.vue frontend/src/views/OverviewView.vue frontend/src/styles/main.css && git commit -m "style: refine desktop navigation and dashboard"`。

## 任务 4：统一会议室、列表、账户与报表的桌面工作面

**文件：**
- 修改：`frontend/src/views/RoomsView.vue`
- 修改：`frontend/src/views/BookingsView.vue`
- 修改：`frontend/src/views/ApprovalsView.vue`
- 修改：`frontend/src/views/AccountView.vue`
- 修改：`frontend/src/views/ReportsView.vue`
- 修改：`frontend/src/styles/main.css`
- 测试：`frontend/test/availability.test.js`、`frontend/test/paged-query.test.js`、`frontend/test/request-state.test.js`

**接口：**
- 消费：现有 API 调用、`createPagedQuery`、`createAvailabilityLoader`、分页回调、审批抽屉与 ECharts 实例。
- 产出：只改变表现类、图表色彩和桌面密度的会议室卡片、表格工具栏、账户面板和报表工作面。

- [ ] **步骤 1：运行受影响功能测试作为基线**

运行：`npm test -- --test-name-pattern="availability|paged|request"`

预期：全部通过，确认视觉任务开始前可用性隔离、分页陈旧响应保护与请求状态行为正常。

- [ ] **步骤 2：调整会议室卡片与可用性工作面**

在 `RoomsView.vue` 只新增表现性类，例如 `room-record-head`、`room-meta`、`room-availability` 与 `room-record-footer`，并保留现有筛选值、分页、预约抽屉、逐房间加载失败和重试事件。配套 CSS 使用名称/状态行、弱化元信息、紧凑标签、浅色可用时段区和稳定页脚；hover 不得使用位移动画。

- [ ] **步骤 3：调整表格、账户和报表的表现层**

在四个列表页面保留 `AsyncDataState`、查询函数、动作按钮、分页和抽屉；为工具栏、表格容器、统计摘要和报表图区增加统一的 `table-workspace`、`report-workspace` 或等价表现类。将 `ReportsView.vue` 图表 palette 指定为 `['#0d625d', '#2b6fb8', '#d19a3c', '#b84949']`，但不得改变图表数据、series 或请求。

- [ ] **步骤 4：以共享 CSS 完成桌面密度调整**

```css
@media (min-width: 821px) {
  .table-workspace {
    padding: 4px 0 0;
  }

  .el-table th.el-table__cell {
    color: var(--muted);
    font-size: 12px;
    font-weight: 700;
  }

  .el-tag {
    border-radius: 999px;
    font-weight: 650;
  }
}
```

不得删除移动端的表格局部横向滚动、`responsive-dialog`、`responsive-drawer` 或任何现有断点。

- [ ] **步骤 5：运行受影响与完整测试**

运行：`npm test`

预期：全部测试通过，无接口行为或状态管理回归。

- [ ] **步骤 6：提交检查点**

运行：`git status --short`

预期：仅包含各页面展示层及共享样式的本任务变更；若允许提交，执行：`git add frontend/src/views/RoomsView.vue frontend/src/views/BookingsView.vue frontend/src/views/ApprovalsView.vue frontend/src/views/AccountView.vue frontend/src/views/ReportsView.vue frontend/src/styles/main.css && git commit -m "style: unify desktop workspaces"`。

## 任务 5：将登录页收敛为纯入口

**文件：**
- 修改：`frontend/src/views/LoginView.vue`
- 修改：`frontend/src/styles/main.css`
- 测试：`frontend/test/visual-contract.test.js`

**接口：**
- 消费：任务 1 的登录页契约，`quickAccounts`、`form`、`handleLogin`、`openRegister`、`handleRegister`。
- 产出：只含品牌、产品名称、真实用途说明和登录表单的登录入口；所有账号与注册交互保持原接口。

- [ ] **步骤 1：运行登录页契约并确认失败**

运行：`npm test -- --test-name-pattern="登录页不渲染"`

预期：失败，因为模板仍包含 `login-insight`、静态数字和日程示例。

- [ ] **步骤 2：删除静态运营展示，保留纯入口内容**

从 `LoginView.vue` 删除以下完整模板块：

```vue
<div class="login-insight">...</div>
```

同时移除其内部的 `insight-strip`、`day-board`、`schedule-line` 与 `flow-row`。将左侧视觉区保留为品牌标记、产品名称“会议室预约”和简短用途说明；不得保留 `4`、`1`、`3` 或任何看似实时的会议室、审批、楼宇、日程示例文本。保留 `quickAccounts`、表单、`@keyup.enter`、登录、注册对话框和所有脚本逻辑。

- [ ] **步骤 3：移除已废弃的样式并完成纯入口布局**

从 `main.css` 移除 `.login-insight`、`.insight-strip`、`.day-board`、`.board-head`、`.schedule-line`、`.flow-row` 的规则。将 `.login-page` 改为不使用渐变的中性底色，将 `.login-visual` 改为深蓝绿纯色工作面；仅 `.login-panel` 保留 `var(--shadow-sm)`。在 `max-width: 820px` 下保留单列、内边距和表单可用性规则。

- [ ] **步骤 4：运行所有前端单元测试**

运行：`npm test`

预期：所有测试通过，登录页契约、导航契约、主题契约和既有功能测试均为 PASS。

- [ ] **步骤 5：提交检查点**

运行：`git status --short`

预期：仅含登录页、样式与视觉测试的本任务变更；若允许提交，执行：`git add frontend/src/views/LoginView.vue frontend/src/styles/main.css frontend/test/visual-contract.test.js && git commit -m "style: simplify login entry"`。

## 任务 6：构建与浏览器视觉回归

**文件：**
- 修改：无（仅在发现验收问题时修复对应样式或表现性模板）
- 测试：前端现有全部测试与浏览器人工验收。

**接口：**
- 消费：任务 1 至任务 5 的完成产物。
- 产出：可构建的前端产物及桌面/移动端无文档级横向溢出的验收证据。

- [ ] **步骤 1：运行完整测试与生产构建**

运行：`npm test`

预期：全部 PASS。

运行：`npm run build`

预期：Vite 生产构建成功，退出码为 `0`。

- [ ] **步骤 2：启动临时前端服务**

运行：`npm run dev -- --port 5173`

预期：服务监听 `http://127.0.0.1:5173`；若端口被占用，使用未占用端口并记录实际地址。

- [ ] **步骤 3：验证桌面视觉和关键交互**

在 `1280x720`、`1024x768` 打开登录、工作台、会议室、我的预约、审批、账户、报表。截图检查文字不重叠、侧栏品牌为办公楼图标、工作面层级统一、主按钮为深蓝绿、登录页无静态运营数据；验证登录 Enter 提交、会议室预约入口、表格操作和审批详情抽屉仍可用。

- [ ] **步骤 4：验证既有移动端约束**

在 `768x1024`、`390x844`、`320x568` 打开既有关键路由。对每页执行：

```js
document.documentElement.scrollWidth === document.documentElement.clientWidth
```

预期：结果均为 `true`。确认导航仍是抽屉、表格仍可局部滚动，未出现新的移动端卡片视图。

- [ ] **步骤 5：停止临时服务并记录最终状态**

停止启动的 Vite 进程；运行：`git status --short`。

预期：没有构建产物或截图等无关文件被加入工作区；最终说明列出测试和浏览器回归结果。
