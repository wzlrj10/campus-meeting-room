# GitHub 仓库发布准备实施计划

> **面向智能代理执行者：** 使用 `superpowers:executing-plans` 逐项执行，步骤使用复选框跟踪。

**目标：** 创建适合公开 GitHub 仓库的忽略规则和项目首页文档，验证项目后初始化本地 Git 仓库并创建首次提交。

**架构：** 根级 `.gitignore` 统一控制仓库边界；README 作为公开项目入口，仅记录可移植的相对命令；后端配置继续通过环境变量覆盖本地数据库连接。Git 仅配置当前仓库身份，不创建远程仓库或推送。

**技术栈：** Git、Markdown、Spring Boot/Maven、Vue 3/Vite/npm、PowerShell。

## 全局约束

- `reports/`、`.agents/`、`.impeccable/`、`.superpowers/`、依赖、构建产物、上传文件、日志和环境变量文件不得进入 Git 索引。
- README 和本次新增 Markdown 文档使用中文，不包含作者电脑绝对路径、姓名、学号或个人数据库密码。
- Git 身份仅配置在当前仓库：`user.name=wzlrj10`、`user.email=3526057653@qq.com`。
- 默认分支为 `main`；首次提交信息为 `feat: 初始化校园会议室预约系统`。
- 不创建远程仓库，不配置 `origin`，不执行 `git push`。

---

### 任务 1：创建并验证根级忽略规则

**文件：**
- 新建：`.gitignore`

**接口：**
- 产出：项目根目录统一的 Git 忽略边界。

- [ ] **步骤 1：创建 `.gitignore`**

```gitignore
# 构建产物与依赖
**/target/
**/dist/
**/node_modules/

# 运行时文件
**/uploads/
*.log

# 本地配置
.env
.env.*
!.env.example

# IDE 与操作系统文件
.idea/
.vscode/
*.iml
.DS_Store
Thumbs.db

# 本地工作目录与实训报告
.agents/
.impeccable/
.superpowers/
reports/
```

- [ ] **步骤 2：初始化 Git 并配置当前仓库身份**

运行：`git init -b main`

运行：`git config user.name "wzlrj10"`

运行：`git config user.email "3526057653@qq.com"`

预期：`git branch --show-current` 输出 `main`，两个配置值与上述内容一致。

- [ ] **步骤 3：验证关键目录被忽略**

运行：`git check-ignore -v reports frontend/node_modules frontend/dist backend/target .superpowers`

预期：每个路径均由根级 `.gitignore` 命中。

### 任务 2：整理公开 README 与数据库示例配置

**文件：**
- 修改：`README.md`
- 修改：`backend/src/main/resources/application.yml`

**接口：**
- 产出：从仓库根目录可执行的快速启动与测试说明；环境变量可覆盖的通用数据库示例密码。

- [ ] **步骤 1：确认当前文档存在不可移植内容**

运行：`rg -n "D:\\Jerry|lrj060811" README.md backend/src/main/resources/application.yml`

预期：命中 README 的本机绝对路径和后端配置中的个人化默认密码。

- [ ] **步骤 2：重写 README**

README 按以下顺序组织：项目简介、核心功能、技术栈、项目结构、快速开始、体验账号、测试与构建、主要文档、常见问题。所有命令从仓库根目录执行，例如：

```powershell
cd backend
mvn spring-boot:run
```

```powershell
cd frontend
npm install
npm run dev
```

后端测试使用 `mvn clean test`，前端验证使用 `npm test` 和 `npm run build`；说明当前基线为后端 41 项、前端 19 项测试通过。

- [ ] **步骤 3：统一数据库默认示例密码**

将配置改为：

```yaml
username: ${MYSQL_USERNAME:root}
password: ${MYSQL_PASSWORD:123456}
```

保留其他配置和环境变量名称不变。

- [ ] **步骤 4：验证文档不含本机路径或个人密码**

运行：`rg -n "D:\\Jerry|lrj060811" README.md backend/src/main/resources/application.yml`

预期：无匹配。

### 任务 3：验证、审查索引并创建首次提交

**文件：**
- 暂存：除忽略项以外的项目源码与文档。

**接口：**
- 产出：`main` 分支上的首次本地提交。

- [ ] **步骤 1：运行后端测试**

运行：`mvn clean test`（工作目录 `backend`）

预期：41 项测试通过，构建成功。

- [ ] **步骤 2：运行前端测试和构建**

运行：`npm test`（工作目录 `frontend`）

预期：19 项测试通过。

运行：`npm run build`（工作目录 `frontend`）

预期：Vite 构建成功。

- [ ] **步骤 3：暂存并审查仓库内容**

运行：`git add .`

运行：`git status --short`

运行：`git diff --cached --stat`

预期：不包含 `reports/`、`.agents/`、`.impeccable/`、`.superpowers/`、`node_modules/`、`dist/`、`target/`、`uploads/` 或 `.env`。

- [ ] **步骤 4：扫描暂存内容中的本机信息**

运行：`git grep --cached -n -E "D:\\Jerry|lrj060811"`

预期：无匹配。

- [ ] **步骤 5：创建首次提交并核对状态**

运行：`git commit -m "feat: 初始化校园会议室预约系统"`

运行：`git log -1 --oneline`

运行：`git status --short`

预期：提交创建成功，最新提交信息正确，工作区为空。
