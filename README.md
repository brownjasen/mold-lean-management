# 模具精益管理系统

![Mold Lean Management — full-stack production management system](docs/branding/readme-banner.svg)

<p align="center">
  <a href="https://brownjasen.github.io/mold-lean-management/"><strong>🚀 在线体验</strong></a> &nbsp;·&nbsp; <a href="#界面预览">界面预览</a> &nbsp;·&nbsp; <a href="#核心功能">核心功能</a> &nbsp;·&nbsp; <a href="#技术栈">技术栈</a> &nbsp;·&nbsp; <a href="#快速开始">快速开始</a> &nbsp;·&nbsp; <a href="#api-接口文档">API 文档</a> &nbsp;·&nbsp; <a href="#构建部署">构建部署</a>
</p>

---

一个用于模具生产管理的全栈 Web 应用系统，实现模具生产过程的精益化管理。

## 项目概述

本系统旨在解决模具制造过程中的生产进度跟踪、工序管理、物料管理等核心问题，通过信息化手段提升生产效率和管理水平。

### 核心功能

- **生产总览与交期预警** - KPI 看板、ECharts 状态/进度可视化，自动识别逾期与临期模具订单
- **机台排程甘特图** - 按 CNC/EDM/线切割/磨床/装配/试模展示时间轴排期、重叠避让与计划/实际工时对比
- **模具档案与工序派工** - 客户/产品/模穴/预算档案，六大工序模块联动总进度并支持暂停/异常上报
- **试模与修模闭环** - T0/T1/T2 试模结论、缺陷拍照上传、原因分析与整改验收状态流转
- **物料库存与按模成本** - 安全库存预警、出库关联具体模具自动核算单模物料成本与流水审计
- **车间移动扫码报工** - 面向手机/平板与扫码枪的大按钮开工、暂停报异常、恢复与完工报工终端
- **JWT 鉴权与一键部署** - Spring Security + JWT 登录注册、Swagger 接口文档与 Docker Compose 全栈编排

### 角色权限与排程规则

- 注册用户默认为操作员，可查询业务数据、开工、暂停、恢复、完工、登记试模和办理物料出入库。试模通过时系统自动关闭该条记录，其他结论默认待处理。
- 管理员还可维护模具、工序、图纸和物料档案，修改模具生产状态，编辑试模记录、推进整改验收和删除数据。API 对越权操作返回 HTTP 403。
- 新增或调整排程时，同一机台的未完工工序（含暂停）不能跨模具重叠，允许首尾相接。冲突时 API 返回 HTTP 409，表单显示占用时段、模具编号和工序名。既有排程保留原值。
- 只有指定机台和计划开始时间的工序占用排程。计划完成时间留空时按计划工时推算，工时也留空时按 8 小时计算。更新请求省略日期字段会保留原值，显式传入 `null` 可清空日期。

### 智能排产与待办

1. 在 **机台排程 → 待处理** 查看暂停、超时、未按时开工和缺少机台或排期的工序。点击模具编号可查看派工，点击「去报工」可进入车间终端。
2. 管理员打开 **智能排产**，选择全部待开工模具或单套模具，调整最早开工时间。预览会重排所选模具的全部待开工工序，包括已有排期的工序。看板筛选条件仅影响看板显示。
3. 系统优先安排交期较早的模具，同交期按优先级、模具 ID 排序，未设交期的模具排在最后。同模具按工序创建时间和 ID 串行加工，在指定机台寻找连续空档，按计划工时计算，缺省 8 小时。计算采用连续生产假设，未扣除夜班、休息和换模时间。
4. 在制工序按预计完成时间释放机台。遇到暂停、在制超时或机台信息不全时，预览会列出跳过的模具及原因。可先到模具详情处理，再刷新预览。
5. 核对原排期、建议排期和交期后点击 **确认应用排程**。真实 API 使用北京时间，演示模式使用浏览器时间。后端通过 `PUT /processes/schedule` 整批更新计划起止时间，若预览失效或发生冲突则整批回滚。

## 界面预览

| 生产总览看板与交期预警 | 机台排程甘特图与工时负荷 |
| :---: | :---: |
| ![生产总览看板](docs/screenshots/dashboard.png) | ![机台排程甘特图](docs/screenshots/schedule-gantt.png) |
| **模具档案、工序派工与试模/成本闭环** | **车间移动扫码报工终端** |
| ![模具详情页](docs/screenshots/mold-detail.png) | ![车间扫码报工](docs/screenshots/shop-floor-scan.png) |

---

## 技术栈

### 前端 (frontend/)

| 技术 | 版本 | 说明 |
|------|------|------|
| Vue.js | 3.3.4 | 渐进式 JavaScript 框架 |
| Vite | 4.4.5 | 新一代前端构建工具 |
| Vue Router | 4.2.4 | 官方路由管理器 |
| Pinia | 2.1.6 | Vue 官方状态管理库 |
| Element Plus | 2.3.8 | Vue 3 组件库 |
| Axios | 1.4.0 | HTTP 客户端 |
| Day.js | 1.11.9 | 轻量级日期处理库 |

### 后端 (backend/)

| 技术 | 版本 | 说明 |
|------|------|------|
| Java | 17 | 编程语言 |
| Spring Boot | 3.2.0 | 应用框架 |
| Spring Data JPA | - | ORM 持久层框架 |
| MySQL | 8.0+ | 关系型数据库 |
| Maven | - | 项目管理工具 |
| Lombok | - | 简化 Java 代码 |

---

## 项目结构

```
mold-lean-management/
├── frontend/                    # 前端项目
│   ├── src/
│   │   ├── api/                # API 请求封装
│   │   │   └── index.js        # 统一的 API 接口定义
│   │   ├── components/         # 公共组件
│   │   │   ├── BlueprintList.vue       # 图纸列表组件
│   │   │   ├── MoldProgress.vue        # 进度条组件
│   │   │   ├── ProcessList.vue         # 工序表格组件
│   │   │   └── ProcessStatusTag.vue    # 状态标签组件
│   │   ├── views/              # 页面组件
│   │   │   ├── Dashboard.vue          # 生产总览页
│   │   │   ├── MaterialManagement.vue # 物料管理页
│   │   │   └── MoldDetail.vue         # 模具详情页
│   │   ├── router/             # 路由配置
│   │   │   └── index.js
│   │   ├── assets/             # 静态资源
│   │   ├── App.vue             # 根组件
│   │   └── main.js             # 入口文件
│   ├── public/                 # 公共资源
│   ├── index.html              # HTML 模板
│   ├── package.json            # 项目配置
│   └── vite.config.js          # Vite 配置
│
└── backend/                     # 后端项目
    ├── src/main/java/com/mold/
    │   ├── MoldManagementApplication.java    # 启动类
    │   ├── controller/           # 控制器层
    │   │   ├── MoldController.java
    │   │   ├── ProcessController.java
    │   │   ├── BlueprintController.java
    │   │   └── MaterialController.java
    │   ├── service/              # 业务逻辑层
    │   │   ├── MoldService.java
    │   │   ├── ProcessService.java
    │   │   ├── BlueprintService.java
    │   │   └── MaterialService.java
    │   ├── repository/           # 数据访问层
    │   │   ├── MoldRepository.java
    │   │   ├── ProcessRepository.java
    │   │   ├── BlueprintRepository.java
    │   │   └── MaterialRepository.java
    │   ├── entity/               # 实体类
    │   │   ├── Mold.java
    │   │   ├── Process.java
    │   │   ├── Blueprint.java
    │   │   └── Material.java
    │   ├── dto/                  # 数据传输对象
    │   │   ├── ApiResponse.java
    │   │   ├── MoldStatistics.java
    │   │   ├── MaterialStatistics.java
    │   │   └── ...
    │   ├── config/               # 配置类
    │   │   └── CorsConfig.java
    │   └── exception/            # 异常处理
    │       └── GlobalExceptionHandler.java
    ├── src/main/resources/
    │   ├── application.yml      # 应用配置
    │   ├── data.sql             # 初始化数据
    │   └── init.sql             # 建表脚本
    └── pom.xml                  # Maven 配置
```

---

## 环境要求

### 前端环境
- Node.js >= 16.0.0
- npm >= 8.0.0

### 后端环境
- JDK 17+
- Maven 3.6+
- MySQL 8.0+

---

## 快速开始

### 方式一：Docker Compose 一键启动（推荐）

```bash
docker compose up -d --build
```

启动完成后：
- **前端页面**：http://localhost:8088
- **后端 API / Swagger 文档**：http://localhost:8080/api/swagger-ui.html
- **健康检查**：http://localhost:8080/api/actuator/health

#### 默认测试账号
- 管理员：`admin` / `admin123`
- 车间操作员：`operator` / `operator123`

### 方式二：本地手动启动

#### 1. 数据库配置

新建数据库时执行初始化脚本。已有数据库升级时，默认的 Hibernate `ddl-auto: update` 会创建 `machine_schedule_lock` 表，用于串行处理同一机台的排程。若已禁用自动建表，仅执行 [init.sql](backend/src/main/resources/init.sql) 中该表的 `CREATE TABLE` 语句。完整初始化脚本会删除已有业务表。

```sql
CREATE DATABASE mold_lean_management DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE mold_lean_management;

-- 执行 backend/src/main/resources/init.sql 建表并写入演示数据
```

也可通过环境变量 `DB_URL`、`DB_USERNAME`、`DB_PASSWORD`、`JWT_SECRET` 覆盖 `backend/src/main/resources/application.yml` 默认配置。

#### 2. 启动后端服务

```bash
cd backend
mvn spring-boot:run
```

后端服务启动后访问：http://localhost:8080/api （Swagger UI: http://localhost:8080/api/swagger-ui.html）

#### 3. 启动前端服务

```bash
cd frontend
npm install
npm run dev
```

前端服务启动后访问：http://localhost:5173

---

## API 接口文档

### 基础信息

- **Base URL**: `http://localhost:8080/api`
- **Swagger UI**: `http://localhost:8080/api/swagger-ui.html`
- **鉴权方式**: 除登录/注册外，请求需携带 `Authorization: Bearer <token>`
- **响应格式**: JSON
- **统一响应结构**:
```json
{
  "code": 200,
  "message": "success",
  "data": {}
}
```

### 模具接口

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/molds` | 获取模具列表 |
| GET | `/molds/{id}` | 获取模具详情 |
| GET | `/molds/statistics` | 获取统计数据 |
| POST | `/molds` | 创建模具 |
| PUT | `/molds/{id}` | 更新模具 |
| DELETE | `/molds/{id}` | 删除模具 |
| POST | `/molds/{id}/start` | 开始生产 |
| POST | `/molds/{id}/complete` | 完成生产 |
| PUT | `/molds/{id}/progress` | 更新进度 |

### 工序接口

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/processes/mold/{moldId}` | 获取模具的工序列表 |
| GET | `/processes/mold/{moldId}/module/{type}` | 获取指定模块的工序 |
| GET | `/processes/{id}` | 获取工序详情 |
| POST | `/processes` | 创建工序 |
| PUT | `/processes/{id}` | 更新工序 |
| DELETE | `/processes/{id}` | 删除工序 |
| POST | `/processes/{id}/start` | 开始工序 |
| POST | `/processes/{id}/complete` | 完成工序 |

### 图纸接口

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/blueprints/mold/{moldId}` | 获取模具的图纸列表 |
| GET | `/blueprints/{id}` | 获取图纸详情 |
| POST | `/blueprints` | 创建图纸 |
| PUT | `/blueprints/{id}` | 更新图纸 |
| DELETE | `/blueprints/{id}` | 删除图纸 |

### 物料接口

| 方法 | 路径 | 说明 |
|------|------|------|
| GET | `/materials` | 获取物料列表 |
| GET | `/materials/{id}` | 获取物料详情 |
| GET | `/materials/statistics` | 获取统计数据 |
| GET | `/materials/search` | 搜索物料 |
| POST | `/materials` | 添加物料 |
| PUT | `/materials/{id}` | 更新物料 |
| DELETE | `/materials/{id}` | 删除物料 |
| POST | `/materials/{id}/in` | 物料入库 |
| POST | `/materials/{id}/out` | 物料出库 |

---

## 开发规范

### 代码规范

#### 前端
- 组件命名采用 PascalCase
- 文件命名采用 PascalCase (组件) 或 kebab-case (工具)
- 使用 Composition API 编写组件
- 样式采用 scoped 避免污染

#### 后端
- 类名采用 PascalCase
- 方法名和变量名采用 camelCase
- 常量名采用 UPPER_SNAKE_CASE
- 遵循 RESTful API 设计规范

### Git 提交规范

```
<type>(<scope>): <subject>

<body>

<footer>
```

**type 类型**:
- `feat`: 新功能
- `fix`: 修复 bug
- `docs`: 文档更新
- `style`: 代码格式调整
- `refactor`: 重构代码
- `test`: 测试相关
- `chore`: 构建/工具变动

**示例**:
```
feat(frontend): 添加物料管理页面

- 实现物料列表展示
- 添加入库/出库功能
- 实现库存预警逻辑

Closes #123
```

---

## 构建部署

### 前端构建

```bash
cd frontend
npm run build
```

构建产物位于 `frontend/dist/` 目录，可部署到 Nginx 或其他静态服务器。

### 后端打包

```bash
cd backend
mvn clean package
```

打包后的 JAR 文件位于 `backend/target/` 目录。

运行 JAR 文件：
```bash
java -jar target/mold-lean-management-1.0.0.jar
```

---

## 常见问题

### 1. 跨域问题

后端已配置 CORS 允许跨域访问，如需修改请编辑 `CorsConfig.java`。

### 2. 数据库连接失败

检查 MySQL 服务是否启动，用户名密码是否正确，数据库是否已创建。

### 3. 前端 API 请求失败

确认后端服务已启动，检查 `frontend/src/api/index.js` 中的 baseURL 配置。

---

## 许可证

[MIT License](LICENSE)

---

## 联系方式

如有问题或建议，请提交 Issue。
