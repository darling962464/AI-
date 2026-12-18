# SRM 供应商关系管理系统

一个由 **Spring Boot + FastAPI + Vue 3** 组成的全栈 SRM 示例项目，覆盖供应商档案、物料分类与档案、价目表、采购申请、询价定标、合同、采购订单、到货收货等业务流程，并提供接入大模型的采购多 Agent 助手。

## 项目结构

```text
srm/
├── fastapi/      # AI 采购助手服务（FastAPI + LangGraph），默认端口 8000
├── springboot/   # SRM 业务后端（Spring Boot 3 + MyBatis-Plus），默认端口 8080
├── vue/          # 前端管理端（Vue 3 + Vite + Pinia），默认端口 90
└── srm.sql       # MySQL 数据库结构与演示数据
```

## 技术栈

- **前端**：Vue 3、Vite、Pinia、Vue Router、Tailwind CSS、ECharts、WangEditor
- **业务后端**：Spring Boot 3.5、Java 21、MyBatis-Plus、Druid、MySQL、JWT
- **AI 服务**：FastAPI、SQLAlchemy、LangGraph、LangChain、SSE
- **大模型**：通过 OpenAI 兼容接口接入，默认示例为 DeepSeek

## 本地运行

以下步骤假设 MySQL 8 已启动，且当前目录为仓库根目录下的 `srm/`。

### 1. 初始化数据库

```sql
CREATE DATABASE srm DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
```

然后导入 `srm.sql`（可用 Navicat、DataGrip 或 MySQL Workbench）。如果使用 Windows 的 cmd 命令行，可在 `srm/` 目录执行：

```bat
mysql -u root -p --default-character-set=utf8mb4 srm < srm.sql
```

> `srm.sql` 内含演示账号、供应商和业务数据，仅用于演示环境。部署到公网前请修改默认账号密码，并替换或清理不需要的演示数据。

### 2. 启动 Spring Boot 业务后端

`springboot/src/main/resources/application.yml` 中的数据库连接和 JWT 密钥均通过环境变量提供，不再包含真实密码。启动前设置：

| 环境变量 | 说明 | 示例 |
| --- | --- | --- |
| `SRM_DB_HOST` | MySQL 主机 | `localhost`（默认） |
| `SRM_DB_PORT` | MySQL 端口 | `3306`（默认） |
| `SRM_DB_NAME` | 数据库名 | `srm`（默认） |
| `SRM_DB_USERNAME` | MySQL 用户名 | `root`（默认） |
| `SRM_DB_PASSWORD` | MySQL 密码 | 必填 |
| `SRM_TOKEN_SECRET` | JWT 签名密钥 | 必填，至少 32 位随机字符串 |

PowerShell 示例：

```powershell
$env:SRM_DB_PASSWORD = "你的数据库密码"
$env:SRM_TOKEN_SECRET = "你的随机密钥"
cd springboot
mvn spring-boot:run
```

也可以用 IntelliJ IDEA 打开 `springboot`，在运行配置的 Environment variables 中填写上述变量后启动。启动后访问 `http://localhost:8080/docs` 查看接口文档。

### 3. 启动 FastAPI AI 服务

```powershell
cd fastapi
python -m venv .venv
.\.venv\Scripts\Activate.ps1
pip install -r requirements.txt
Copy-Item .env.example .env
# 编辑 .env，至少填写数据库密码、JWT 密钥和大模型 API Key
python main.py
```

服务默认监听 `http://localhost:8000`，接口文档为 `http://localhost:8000/docs`。

### 4. 启动 Vue 前端

需要 Node.js 20.19+ 或 22.12+（Vite 7 的要求）。

```powershell
cd vue
npm install
npm run dev
```

浏览器打开 `http://localhost:90`。开发环境下：

- `/base` 由 Vite 代理到 `http://localhost:8080`
- `/agent` 由 Vite 代理到 `http://localhost:8000`

生产环境请修改 `vue/.env.production` 中的后端地址后执行 `npm run build`。

## 配置与安全说明

- `fastapi/.env` 仅保存在本地，已被 `.gitignore` 忽略；仓库只提交 `.env.example`。
- Spring Boot 的数据库密码、JWT 密钥通过环境变量注入，请不要把它们写回 `application.yml`。
- `.env.example` 中的 `change-me` 等值只是占位符，部署前必须替换为真实且足够随机的值。
- 不要把真实 API Key、数据库密码、私钥或 `*.pem` / `*.key` 提交到仓库。
- 建议在正式部署时关掉 `DOCS_ENABLED`，并配置 HTTPS、限制数据库账户权限。

## 已忽略的本地目录

以下目录体积大或包含本机环境/运行数据，未纳入仓库，克隆后按上面的步骤重新生成：

```text
fastapi/.venv/        fastapi/.env
vue/node_modules/     vue/dist/
springboot/target/    file/
.idea/                __pycache__/
```
