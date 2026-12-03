# 漫域 · 二次元聚集地

> 一个基于 Spring Boot 4 + Vue 3 的二次元漫画阅读与创作分享社区。

[![在线体验](https://img.shields.io/badge/在线体验-manga.lizigao.top-6c5ce7?style=flat-square)](http://manga.lizigao.top)
[![Java](https://img.shields.io/badge/Java-21-orange?style=flat-square)](https://openjdk.org/projects/jdk/21/)
[![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.0.9-6db33f?style=flat-square)](https://spring.io/projects/spring-boot)
[![Vue](https://img.shields.io/badge/Vue-3.5-42b883?style=flat-square)](https://vuejs.org/)
[![MySQL](https://img.shields.io/badge/MySQL-8.4-4479a1?style=flat-square)](https://www.mysql.com/)
[![Redis](https://img.shields.io/badge/Redis-Session-dc382d?style=flat-square)](https://redis.io/)

**网站地址：<http://manga.lizigao.top>**

## 页面截图

![漫域首页](docs/screenshots/home.jpg)

| 图片资源 | 手绘活动 |
| :---: | :---: |
| [![图片资源](docs/screenshots/images.jpg)](http://manga.lizigao.top/images) | [![手绘活动](docs/screenshots/activity.jpg)](http://manga.lizigao.top/activity) |

| 漫画库 | 登录 |
| :---: | :---: |
| [![漫画库](docs/screenshots/comics.jpg)](http://manga.lizigao.top/comics) | [![登录](docs/screenshots/login.jpg)](http://manga.lizigao.top/login) |

<p align="center">
  <img src="docs/screenshots/mobile-home.jpg" width="300" alt="移动端首页" />
  <br />
  <sub>移动端适配</sub>
</p>

## 项目简介

漫域是一个面向二次元爱好者的全栈 Web 社区，围绕「看漫画、逛图库、晒手绘、参加活动」四条主线构建：

- **漫画阅读**：漫画库、章节目录、三种阅读模式与阅读进度记忆；
- **图片资源与手绘图**：公开浏览、类别筛选、最新/最热排序、点赞与批量上传；
- **手绘活动**：活动投稿、一人一票、实时榜单、编号搜索与往期活动；
- **账号与后台**：邮箱验证码注册、Redis Session 登录态、个人中心与管理员控制台。

前端采用 Vue 3 + Vite 构建单页应用，后端为 Spring Boot 4 + MyBatis + MySQL + Redis，图片与漫画页面存放在兼容 S3 协议的对象存储中。

## 功能特性

### 漫画阅读

- 漫画库按名称搜索，支持「话数从多到少 / 从少到多」排序与分页浏览。
- 漫画详情页展示封面、总话数、章节目录，支持输入话号快速跳转。
- 阅读器支持三种模式：**右开翻页**、**左开翻页**、**连续滚动**，模式选择会持久化到本地。
- 支持键盘方向键翻页、滑动/点击翻页、移动端手势操作，工具栏自动隐藏。
- 阅读进度按漫画记录在浏览器本地，个人中心汇总最近阅读记录，可一键继续或删除。
- 漫画库游客可浏览，进入漫画详情页与阅读页需登录。

### 图片资源与手绘图

- 图片库与手绘图区展示全站公开内容，游客无需登录即可浏览。
- 图片、手绘分别使用独立类别表（`category_image` / `category_freehand`），支持类别筛选与分页。
- 支持按「最新 / 最热」排序，点赞数冗余在内容表中，列表查询无需聚合。
- 登录用户可上传图片或手绘：**单次最多 9 张**，支持一次多选与继续追加，单张不超过 10MB。
- 服务端通过文件头魔数识别真实类型，仅接受 `jpg / jpeg / png / webp`，不信任客户端文件名与 `Content-Type`。
- 点赞使用统一记录表并加唯一索引，保证同一用户对同一内容只能点赞一次；再次点击取消。

### 手绘活动

- 首页顶部展示当前活动横幅；无进行中活动时自动隐藏，活动结束后最多保留 7 天。
- 活动由管理员配置标题、主题、投稿类别、封面、规则、起止时间与发布状态，用户投稿时无需选择类别。
- **边投边比**：活动开始后即可投稿与投票，截止时间一到榜单立即定格。
- 每个账号每个活动限投稿 1 张，投稿作品同时进入手绘区与活动投票池。
- 一人一票、不能给自己的作品投票，支持改投。
- 活动页包含领奖台 Top 3、全部作品、编号精确搜索（支持 `12`、`NO.0012`、`#12` 等写法）、赛程、规则与往期活动。

### 账号与权限

- 邮箱验证码注册：验证码 5 分钟有效，同一邮箱 60 秒内只能发送一次，单个验证码最多允许 5 次错误。
- 密码使用 BCrypt 加密存储，兼容历史 MD5 密码的平滑迁移。
- 登录态存放在 Redis Session 中，默认 30 天有效，Cookie 设置 `HttpOnly` 与 `SameSite=Lax`。
- 连续登录失败 5 次触发 15 分钟锁定。
- 通过拦截器与 `@RequireLogin` / `@RequireAdmin` 注解控制鉴权；需要鉴权的请求每次都会校验数据库中的最新角色与状态，账号被禁用立即失效、角色变更即时生效。
- 个人中心支持修改昵称、邮箱、头像，展示阅读记录。

### 管理后台

- 漫画上架、封面上传，返回新漫画 ID 供资源导入脚本使用。
- 图片 / 手绘图类别管理与内容管理（修改类别、删除）。
- 活动创建、编辑、封面上传与发布管理。
- 用户分页查询、关键词搜索、角色与状态调整、删除用户。

## 技术栈

| 层次 | 技术 |
| --- | --- |
| 后端 | Java 21、Spring Boot 4.0.9、Spring MVC、Spring Validation |
| 持久层 | MyBatis 4.0.1、MySQL 8.4、XML Mapper |
| 登录态 | Spring Session + Redis（30 天）、Session Cookie |
| 邮件 | Spring Mail（SMTP，注册验证码） |
| 接口文档 | Knife4j 5.8.1 / OpenAPI 3（`/doc.html`） |
| 对象存储 | 兼容 S3 协议的 RustFS，AWS SDK for Java v2 |
| 工具库 | Hutool、Lombok |
| 前端 | Vue 3.5、Vite 6、Vue Router 4、Pinia 2、Axios |
| 部署 | Nginx（静态资源 + `/api` 反向代理）、对象存储直连 |

## 系统架构

```text
┌─────────────────────────────────────────────────────────────┐
│                          浏览器                              │
│          Vue 3 SPA（首页 / 漫画 / 图片 / 手绘 / 活动）         │
└───────────────┬─────────────────────────────┬───────────────┘
                │ /api（同源）                 │ 图片 / 漫画页直连
                ▼                             ▼
┌───────────────────────────────┐   ┌─────────────────────────┐
│            Nginx              │   │   RustFS 对象存储 :9000  │
│  静态资源 dist + 反向代理 /api │   │  avatar / image /        │
└───────────────┬───────────────┘   │  freehand / cover / comic│
                ▼                   └─────────────────────────┘
┌───────────────────────────────┐
│      Spring Boot 应用服务      │
│   Controller → Service → Mapper│
│   拦截器鉴权 / Knife4j / 邮件   │
└───────┬───────────────┬───────┘
        ▼               ▼
┌───────────────┐ ┌───────────────┐
│    MySQL 8    │ │ Redis（Session）│
└───────────────┘ └───────────────┘
```

生产环境中，图片与漫画页由对象存储直接提供，不经应用服务器反向代理，避免应用服务器出网带宽成为图片加载瓶颈。

## 项目结构

```text
Manga_v1/
├── src/main/java/com/lizi/manga_v1/
│   ├── annotation/          # @RequireLogin、@RequireAdmin
│   ├── common/              # 统一响应、分页、错误码
│   ├── config/              # CORS、OpenAPI、S3 客户端、WebMvc
│   ├── constant/            # 用户、Redis、点赞、排序常量
│   ├── controller/          # 用户、漫画、图片、手绘、活动、点赞、后台
│   ├── entity/              # 数据库实体
│   ├── Exception/           # 全局异常与业务异常
│   ├── interceptor/         # 登录 / 管理员鉴权拦截器
│   ├── mapper/              # MyBatis Mapper 接口
│   ├── model/dto|vo/        # 请求参数与响应模型
│   ├── service/impl/        # 业务实现
│   └── util/                # 图片魔数校验、类别校验
├── src/main/resources/
│   ├── application.yaml     # 通用配置
│   ├── application-local.yaml # 本地数据库 / Redis / 邮箱 / 对象存储（已 gitignore）
│   └── mapper/              # MyBatis XML
├── frontend/
│   ├── src/api/             # Axios 接口封装
│   ├── src/components/      # 页头、页脚、卡片、活动横幅、Toast 等
│   ├── src/views/           # 首页、漫画库、阅读器、图片库、手绘、活动、后台
│   ├── src/stores/          # Pinia 登录态
│   ├── src/router/          # 路由与登录守卫
│   ├── src/styles/          # 设计令牌与基础样式
│   └── tests/               # Node Test 前端单元测试
├── docs/
│   ├── api.md               # 完整接口文档
│   ├── database.md          # 数据库表设计
│   ├── db/                  # 增量迁移脚本
│   └── screenshots/         # README 截图
└── pom.xml
```

## 本地运行

### 环境要求

- JDK 21
- Maven 3.9+（也可直接使用仓库内的 `mvnw`）
- Node.js 18+
- MySQL 8.x
- Redis 6+
- 兼容 S3 协议的对象存储（RustFS / MinIO 均可）

### 1. 初始化数据库

创建数据库（`utf8mb4`）：

```sql
CREATE DATABASE `manga` DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
```

全新环境按以下顺序执行：

1. 执行 [docs/database.md](docs/database.md) 中的建表语句，创建用户、漫画、章节、图片、手绘、类别与点赞表；
2. 执行 [docs/db/20261116_activity.sql](docs/db/20261116_activity.sql)，创建活动、参赛作品与活动投票表。

> `docs/db/` 下的 `20261115_category_refactor.sql`、`20261116_like_record.sql`、`20261116_media_sort_index.sql` 是针对旧库的一次性迁移脚本，全新数据库无需执行。

### 2. 配置后端

在 `src/main/resources/` 下新建 `application-local.yaml`（该文件已被 `.gitignore` 忽略，请勿提交真实密钥）：

```yaml
spring:
  datasource:
    url: jdbc:mysql://localhost:3306/manga?useUnicode=true&characterEncoding=utf8&useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=Asia/Shanghai
    username: root
    password: your_mysql_password
  data:
    redis:
      host: localhost
      port: 6379
      password: your_redis_password
  mail:
    host: smtp.qq.com
    port: 587
    username: your_mail@qq.com
    password: your_smtp_auth_code

rufs:
  url: http://127.0.0.1:9000
  accessKey: your_access_key
  secretKey: your_secret_key
```

在对象存储中创建以下 Bucket：

| Bucket | 用途 |
| --- | --- |
| `avatar` | 用户头像 |
| `image` | 图片资源 |
| `freehand` | 手绘图与活动封面（封面前缀 `activity/cover/`） |
| `cover` | 漫画封面 |
| `comic` | 漫画页面，`objectKey = {comicId}/{epNo}/{page}.webp` |

### 3. 启动后端

```bash
./mvnw spring-boot:run
```

- 服务地址：`http://localhost:8080`
- Knife4j 接口文档：`http://localhost:8080/doc.html`
- OpenAPI JSON：`http://localhost:8080/v3/api-docs`

### 4. 启动前端

```bash
cd frontend
npm install
npm run dev
```

前端默认运行在 `http://localhost:5173`，Vite 会将 `/api` 代理到 `http://localhost:8080`，保证 Session Cookie 同源。

前端对象存储相关配置位于 [frontend/.env](frontend/.env)：

```dotenv
VITE_RUFS_BASE_URL=http://127.0.0.1:9000
VITE_COMIC_BUCKET=comic
VITE_PAGE_EXT=webp
```

漫画页面 URL 由前端按 `{VITE_RUFS_BASE_URL}/{VITE_COMIC_BUCKET}/{comicId}/{epNo}/{page}.{ext}` 拼接，后端只返回本话总页数。

### 5. 运行测试

```bash
# 前端单元测试
cd frontend && npm test

# 后端测试
./mvnw test
```

## 生产部署

1. 构建前端静态资源：

```bash
cd frontend
npm run build
```

2. 将 `frontend/dist/` 交由 Nginx 托管，并将 `/api` 反向代理到 Spring Boot：

```nginx
server {
    listen 80;
    server_name your-domain.com;

    root /var/www/manga/dist;
    index index.html;

    location / {
        try_files $uri $uri/ /index.html;
    }

    location /api/ {
        proxy_pass http://127.0.0.1:8080/;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

3. 后端使用 `application.yaml` + 生产环境的 `application-local.yaml`（或替换为外部配置）启动。
4. 图片与漫画页直接指向对象存储地址，Nginx 不代理对象存储流量。

> 当前线上站点采用 HTTP 直连，以优先保障中国大陆服务器的访问速度；如需 HTTPS，可在 Nginx 配置证书并将站点地址同步调整为 `https://`。

## 接口与数据库文档

- 完整接口说明：[docs/api.md](docs/api.md)
- 数据库表设计：[docs/database.md](docs/database.md)
- 增量迁移脚本：[docs/db](docs/db)
- 在线调试：启动后端后访问 Knife4j `http://localhost:8080/doc.html`

接口统一返回：

```json
{
  "code": 200,
  "message": "ok",
  "data": {}
}
```

登录态通过 `JSESSIONID` Cookie 传递；需要登录或管理员权限的接口分别使用 `@RequireLogin`、`@RequireAdmin` 注解声明。

## 说明

- 仓库中的 `application-local.yaml`、`frontend/node_modules/`、`frontend/dist/`、`target/` 均不纳入版本管理。
- 线上演示站点：<http://manga.lizigao.top>
- 欢迎通过 Issue 反馈问题或提出建议。
