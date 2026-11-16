# Manga_v1 接口文档

> 供前端开发使用。后端：Spring Boot 4 + Spring Session(Redis) + MyBatis。
> 在线调试：启动后端后访问 Knife4j `http://localhost:8080/doc.html`，或 OpenAPI JSON `http://localhost:8080/v3/api-docs`。
> 最近更新：图片库、手绘图类别改为独立类别表（`category_image` / `category_freehand`），列表筛选改用 `categoryId`，并补齐类别管理接口。

## 1. 基础约定

| 项目 | 说明 |
| --- | --- |
| Base URL | `http://localhost:8080`（默认端口 8080） |
| 数据格式 | `application/json; charset=UTF-8`；文件上传为 `multipart/form-data` |
| 登录态 | Session + Cookie（`JSESSIONID`），有效期 30 天 |
| Cookie 属性 | `HttpOnly`、`SameSite=Lax`、仅通过 Cookie 传递（不重写 URL） |
| 跨域 | 已配置 CORS：允许 `localhost` / `127.0.0.1` / 局域网网段（`10.*`、`192.168.*`、`172.*`）任意端口，`allowCredentials=true` |
| 时间格式 | `yyyy-MM-dd'T'HH:mm:ss`（`LocalDateTime` 默认序列化） |
| 图片上传 | 按文件头魔数识别真实类型，仅支持 jpg / jpeg / png / webp；单文件 ≤10MB，单请求 ≤20MB |

### 1.1 统一响应结构

```json
{
  "code": 200,
  "message": "ok",
  "data": {}
}
```

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| code | int | 业务码，成功为 200，失败时与 HTTP 状态码一致 |
| message | string | 提示信息，可直接展示给用户 |
| data | any | 业务数据，无返回值时为 `null` |

### 1.2 错误码

| code | 含义 |
| --- | --- |
| 200 | 成功 |
| 400 | 请求参数错误 / 验证码错误或过期 |
| 401 | 未登录或登录已过期 / 账号密码错误 |
| 403 | 没有访问权限 / 非管理员 / 账号被禁用 |
| 404 | 资源不存在 |
| 405 | 请求方法不支持 |
| 409 | 数据已存在或冲突（用户名、邮箱重复） |
| 413 | 上传文件过大 |
| 429 | 请求过于频繁（验证码限频、登录失败锁定） |
| 500 | 系统内部错误 |
| 503 | 服务暂不可用 |

错误响应示例：

```json
{ "code": 401, "message": "用户未登录", "data": null }
```

### 1.3 鉴权说明（重要）

后端通过拦截器 + 注解实现鉴权，前端按下表处理：

| 注解 | 含义 | 未登录 | 已登录但无权限 |
| --- | --- | --- | --- |
| 无 | 公开接口 | 正常访问 | 正常访问 |
| `@RequireLogin` | 需登录 | 401 `用户未登录` | 放行 |
| `@RequireAdmin` | 需管理员 | 401 `用户未登录` | 403 `没有管理员权限` |

其他鉴权行为：

- 每次请求都会查库校验最新角色与状态：**账号被禁用立即失效**（403 `账号已被禁用，请联系管理员`，Session 被销毁）；角色变更即时生效。
- 登录成功后会轮换 SessionId，前端无需处理。
- 前端建议对 401 统一跳登录页，对 403 提示无权限。

### 1.4 前端接入注意

1. **必须携带 Cookie**：fetch 用 `credentials: 'include'`，axios 设 `axios.defaults.withCredentials = true`。
2. **跨域已支持**，可直连后端；也可用 Vite 代理保持同源。注意 Cookie 为 `SameSite=Lax`，跨站场景请优先使用代理方案。
3. 刷新页面后调用 `GET /user/me` 判断登录态；修改资料 / 头像后 Session 快照会自动刷新，重新调 `/user/me` 即可拿到最新数据。
4. 之前的 `EpisodeVO` 序列化问题已修复（已加 `@Data`），`/comic/Episode` 可正常返回，但**现在需要登录**。
5. `/comic/list` 已改为**分页接口**，原全量列表用法需调整。
6. 原 `/user/list`、`/user/update/{id}`、`/user/delete/{id}` 已迁移到 `/admin/user/**`，仅管理员可用。

---

## 2. 邮箱验证码 `/email`

### 2.1 发送注册验证码

`POST /email/send`（公开）

请求体：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| email | string | 是 | 邮箱，需符合格式 |

```json
{ "email": "lizi@example.com" }
```

响应：

```json
{ "code": 200, "message": "ok", "data": null }
```

规则：
- 验证码为 6 位数字，5 分钟内有效，**校验通过后立即作废**（一次性）。
- 同一邮箱 **60 秒内只能发送一次**。
- 同一验证码连续输错 **5 次后作废**，需重新获取。

常见错误：
- 400：邮箱为空 / 格式不正确
- 429：验证码发送过于频繁，请稍后再试（前端建议做 60s 倒计时）
- 500：邮件发送失败，请稍后再试

---

## 3. 用户 `/user`

### 3.1 注册

`POST /user/register`（公开）

请求体：

| 字段 | 类型 | 必填 | 规则 | 说明 |
| --- | --- | --- | --- | --- |
| username | string | 是 | 2-20 字符 | 用户名，唯一 |
| password | string | 是 | 6-20 字符 | 密码（后端 BCrypt 加密存储） |
| nickname | string | 是 | ≤20 字符 | 昵称 |
| email | string | 是 | 邮箱格式 | 邮箱，唯一 |
| avatar | string | 否 | - | 头像 URL，先调预上传接口获取 |
| code | string | 是 | 6 位 | 邮箱验证码 |

```json
{
  "username": "lizi",
  "password": "123456",
  "nickname": "栗子",
  "email": "lizi@example.com",
  "avatar": "http://8.148.82.230:9000/avatar/xxxx.png",
  "code": "123456"
}
```

响应：

```json
{ "code": 200, "message": "ok", "data": null }
```

常见错误：
- 400：参数校验失败 / 验证码错误 / 验证码不存在或已过期 / 验证码错误次数过多，请重新获取
- 409：该用户名已被注册 / 该邮箱已经被注册

### 3.2 登录

`POST /user/login`（公开）

请求体：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| username | string | 是 | 用户名 |
| password | string | 是 | 密码 |

```json
{ "username": "lizi", "password": "123456" }
```

响应 `data`（UserVO）：

```json
{
  "code": 200,
  "message": "ok",
  "data": {
    "id": 1,
    "username": "lizi",
    "nickname": "栗子",
    "email": "lizi@example.com",
    "avatar": "http://8.148.82.230:9000/avatar/xxxx.png",
    "role": 1,
    "status": 1,
    "createTime": "2026-11-14T10:00:00"
  }
}
```

常见错误：
- 401：账号或密码错误
- 403：账号已被禁用，请联系管理员
- 429：密码错误次数过多，请15分钟后再试（**同一用户名连续失败 5 次锁定 15 分钟**，登录成功后清零）

### 3.3 登出

`POST /user/logout`（需登录）

无请求体。

```json
{ "code": 200, "message": "ok", "data": true }
```

### 3.4 获取当前登录用户

`GET /user/me`（需登录）

无参数，响应 `data` 为 UserVO（同 3.2）。修改资料 / 头像后 Session 快照已自动刷新。

常见错误：
- 401：用户未登录

### 3.5 根据 ID 查询用户

`GET /user/{id}`（需登录，**仅本人或管理员**）

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| id | path | long | 是 | 用户 ID |

响应 `data` 为 UserVO（同 3.2）。

常见错误：
- 401：用户未登录
- 403：没有访问权限（查询他人且非管理员）
- 404：用户不存在

### 3.6 更新当前登录用户资料

`POST /user/update/me`（需登录）

请求体（**仅昵称、邮箱**，至少传一个；角色 / 状态只能由管理员修改）：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| nickname | string | 昵称，≤20 字符 |
| email | string | 邮箱，需符合格式且未被他人使用 |

```json
{ "nickname": "新昵称", "email": "new@example.com" }
```

响应：

```json
{ "code": 200, "message": "ok", "data": null }
```

常见错误：
- 400：没有需要更新的字段 / 邮箱不能为空 / 邮箱格式不正确
- 401：用户未登录
- 409：该邮箱已经被注册

### 3.7 预上传头像（注册前）

`POST /user/avatar/pre-upload`（公开）

`multipart/form-data`，字段名 `file`。仅上传对象存储并返回 URL，不写数据库。

限制：按文件头魔数校验，支持 jpg / jpeg / png / webp，单文件 ≤10MB。

```json
{ "code": 200, "message": "ok", "data": "http://8.148.82.230:9000/avatar/xxxxxxxx.png" }
```

常见错误：
- 400：文件为空 / 仅支持 jpg / jpeg / png / webp 图片
- 413：上传文件过大
- 500：头像上传失败

### 3.8 修改当前用户头像

`POST /user/avatar`（需登录）

`multipart/form-data`，字段名 `file`。上传成功后更新当前用户 `avatar`，并刷新 Session 快照。

```json
{ "code": 200, "message": "ok", "data": "http://8.148.82.230:9000/avatar/xxxxxxxx.png" }
```

常见错误：401 未登录；其余同 3.7。

---

## 4. 管理员 - 用户管理 `/admin/user`

> 整类接口均需 **管理员**（`@RequireAdmin`）：未登录 401，非管理员 403 `没有管理员权限`。

### 4.1 分页查询用户列表

`GET /admin/user/list`

| 参数 | 位置 | 类型 | 必填 | 默认 | 说明 |
| --- | --- | --- | --- | --- | --- |
| keyword | query | string | 否 | - | 模糊匹配用户名或昵称 |
| pageNum | query | int | 否 | 1 | 页码，≥1 |
| pageSize | query | int | 否 | 10 | 每页条数，1-100 |

示例：`GET /admin/user/list?keyword=lizi&pageNum=1&pageSize=10`

响应 `data`（PageResult<UserVO>）：

```json
{
  "code": 200,
  "message": "ok",
  "data": {
    "list": [
      {
        "id": 1,
        "username": "lizi",
        "nickname": "栗子",
        "email": "lizi@example.com",
        "avatar": "http://8.148.82.230:9000/avatar/xxxx.png",
        "role": 1,
        "status": 1,
        "createTime": "2026-11-14T10:00:00"
      }
    ],
    "total": 1,
    "pageNum": 1,
    "pageSize": 10
  }
}
```

列表按创建时间倒序。

### 4.2 查看用户详情

`GET /admin/user/{id}`

响应 `data` 为 UserVO。常见错误：404 用户不存在。

### 4.3 修改用户角色 / 状态

`POST /admin/user/update/{id}`

请求体（至少传一个字段）：

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| role | int | 角色：1-普通用户，2-管理员 |
| status | int | 状态：1-正常，0-禁用 |

```json
{ "role": 2, "status": 1 }
```

响应：

```json
{ "code": 200, "message": "ok", "data": null }
```

常见错误：
- 400：没有需要更新的字段 / 角色只能是 1 或 2 / 状态只能是 0 或 1
- 403：不能修改自己的角色或状态
- 404：用户不存在

说明：被禁用用户的 Session 会在下次请求时立即失效；角色变更实时生效。

### 4.4 删除用户

`POST /admin/user/delete/{id}`

响应：

```json
{ "code": 200, "message": "ok", "data": null }
```

常见错误：
- 403：不能删除当前登录账号
- 404：用户不存在

---

## 5. 漫画 `/comic`

### 5.1 漫画分页列表

`GET /comic/list`（公开）

| 参数 | 位置 | 类型 | 必填 | 默认 | 说明 |
| --- | --- | --- | --- | --- | --- |
| keyword | query | string | 否 | - | 模糊匹配漫画名 |
| sortBy | query | string | 否 | default | 排序：`default` 按 ID 升序；`chapters-desc` 话数从多到少；`chapters-asc` 话数从少到多；`title` 按名称 |
| pageNum | query | int | 否 | 1 | 页码，≥1 |
| pageSize | query | int | 否 | 10 | 每页条数，1-100 |

示例：`GET /comic/list?keyword=海贼&sortBy=chapters-desc&pageNum=1&pageSize=12`

响应 `data`（PageResult<ComicVO>）：

```json
{
  "code": 200,
  "message": "ok",
  "data": {
    "list": [
      {
        "id": 1,
        "title": "海贼王",
        "cover": "http://8.148.82.230:9000/cover/xxxxxxxx.png",
        "totalChapters": 1100,
        "sort": 1
      }
    ],
    "total": 1,
    "pageNum": 1,
    "pageSize": 12
  }
}
```

仅返回未删除漫画；空结果时 `list` 为空数组、`total` 为 0（不再抛 404）。

### 5.2 漫画详情

`GET /comic/{id}`（公开）

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| id | path | long | 是 | 漫画 ID |

响应 `data` 为 ComicVO（同上）。

常见错误：
- 404：漫画不存在

### 5.3 查询漫画章节列表

`GET /comic/Episode`（**需登录**）

| 参数 | 位置 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- | --- |
| comicID | query | long | 是 | 漫画 ID（注意大写 `ID`） |

示例：`GET /comic/Episode?comicID=1`

响应 `data`（List<EpisodeVO>，按话号升序）：

```json
{
  "code": 200,
  "message": "ok",
  "data": [
    { "epNo": 1, "totalPage": 18 },
    { "epNo": 2, "totalPage": 20 }
  ]
}
```

常见错误：
- 401：用户未登录
- 404：暂无内容，敬请期待

### 5.4 上传封面

`POST /comic/uploadCover`（**需管理员**）

`multipart/form-data`，字段名 `file`。返回封面 URL，供添加漫画使用。

```json
{ "code": 200, "message": "ok", "data": "http://8.148.82.230:9000/cover/xxxxxxxx.png" }
```

常见错误：
- 401 / 403：未登录 / 没有管理员权限
- 400：文件为空 / 仅支持 jpg / jpeg / png / webp 图片
- 413：上传文件过大
- 500：封面上传失败

### 5.5 添加漫画

`POST /comic/add`（**需管理员**）

请求体（ComicDTO）：

| 字段 | 类型 | 必填 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| title | string | 是 | - | 漫画名，不能为空 |
| cover | string | 否 | `""` | 封面 URL（来自 5.4） |
| totalChapters | int | 否 | 0 | 总话数 |
| sort | int | 否 | 1 | 排序值 |

```json
{
  "title": "海贼王",
  "cover": "http://8.148.82.230:9000/cover/xxxxxxxx.png",
  "totalChapters": 1100,
  "sort": 1
}
```

响应 `data`（ComicVO，含自增主键 `id`，可用于后续脚本写入章节）：

```json
{
  "code": 200,
  "message": "ok",
  "data": {
    "id": 1,
    "title": "海贼王",
    "cover": "http://8.148.82.230:9000/cover/xxxxxxxx.png",
    "totalChapters": 1100,
    "sort": 1
  }
}
```

常见错误：
- 400：漫画名不能为空
- 401 / 403：未登录 / 没有管理员权限

---

## 6. 图片库 `/image`

> 列表与类别列表公开，游客可浏览；上传、详情、修改、删除需 **登录**。修改 / 删除仅针对**当前登录用户自己的图片**，操作他人图片按 404 处理。

### 6.1 上传图片

`POST /image/add`

`multipart/form-data`：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| file | file | 是 | 图片文件，jpg / jpeg / png / webp，≤10MB |
| category | string | 是 | 类别名称，≤50 字符，不能包含 `/`、`\`、`..`、`?`、`#`；不存在时自动创建 |

响应 `data`（ImageVO）：

```json
{
  "code": 200,
  "message": "ok",
  "data": {
    "id": 1,
    "categoryId": 1,
    "category": "portrait",
    "userId": 1,
    "url": "http://8.148.82.230:9000/image/1/portrait/xxxxxxxx.png"
  }
}
```

常见错误：
- 400：类别不能为空 / 类别长度不能超过50 / 类别不能包含 /、\、..、? 或 # / 文件为空 / 图片类型不支持
- 500：图片上传失败

### 6.2 图片详情

`GET /image/{id}`（需登录）

任意登录用户可查看，返回上传用户信息。响应 `data` 为 ImageVO。

常见错误：404 图片不存在。

### 6.3 全站图片分页列表

`GET /image/list`（公开）

| 参数 | 位置 | 类型 | 必填 | 默认 | 说明 |
| --- | --- | --- | --- | --- | --- |
| categoryId | query | long | 否 | - | 按类别 ID 过滤，不传查全部 |
| pageNum | query | int | 否 | 1 | 页码，≥1 |
| pageSize | query | int | 否 | 10 | 每页条数，1-100 |
| sort | query | string | 否 | latest | 排序：`latest` 最新（id 倒序）/ `likes` 点赞最多（点赞数相同时 id 倒序）；未知值按 `latest` 处理 |

响应 `data` 为 PageResult<ImageVO>。

### 6.4 修改图片类别

`POST /image/update/{id}`

请求体：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| category | string | 是 | 类别名称，≤50 字符，不能包含 `/`、`\`、`..`、`?`、`#`；不存在时自动创建 |

```json
{ "category": "landscape" }
```

响应：

```json
{ "code": 200, "message": "ok", "data": null }
```

常见错误：400 类别校验失败；404 图片不存在。

### 6.5 删除图片

`POST /image/delete/{id}`

删除数据库记录，并同步删除对象存储中的文件。

响应：

```json
{ "code": 200, "message": "ok", "data": null }
```

常见错误：404 图片不存在；500 删除文件失败。

### 6.6 图片类别列表

`GET /image/categories`（公开）

仅返回有图片引用的类别，用于筛选标签与上传联想。

响应 `data`（List<CategoryVO>）：

```json
[
  { "id": 1, "name": "portrait" }
]
```

### 6.7 全部图片类别

`GET /image/categories/all`（**管理员**）

返回全部类别，包括暂时没有图片引用的空类别。响应同 6.6。

### 6.8 新增图片类别

`POST /image/categories/add`（需登录）

请求体：

```json
{ "name": "portrait" }
```

响应 `data` 为 CategoryVO。同名类别已存在时返回 409。

### 6.9 修改图片类别名称

`POST /image/categories/update/{id}`（**管理员**）

请求体：

```json
{ "name": "landscape" }
```

类别改名后，所有引用该类别的内容会自动显示新名称。

常见错误：404 类别不存在；409 类别已存在。

### 6.10 删除图片类别

`POST /image/categories/delete/{id}`（**管理员**）

仅允许删除没有被图片引用的类别。

常见错误：404 类别不存在；409 类别正在使用，无法删除。

### 6.11 管理员修改任意图片类别

`POST /admin/image/update/{id}`（**管理员**）

请求体同 6.4：

```json
{ "category": "landscape" }
```

类别不存在时自动创建。常见错误：400 类别校验失败；404 图片不存在。

### 6.12 管理员删除任意图片

`POST /admin/image/delete/{id}`（**管理员**）

删除任意作者的图片数据库记录，并同步删除对象存储中的文件与点赞记录。

常见错误：404 图片不存在；500 删除文件失败。

---

## 7. 手绘图 `/freehand`

> 列表与类别列表公开，游客可浏览；上传、详情、修改、删除需 **登录**。列表展示全站手绘图，详情返回上传者信息；修改 / 删除仅针对自己的手绘图。

### 7.1 上传手绘图

`POST /freehand/add`

`multipart/form-data`：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| file | file | 是 | 图片文件，jpg / jpeg / png / webp，≤10MB |
| category | string | 是 | 类别名称，≤50 字符，不能包含 `/`、`\`、`..`、`?`、`#`；不存在时自动创建 |

响应 `data`（FreehandVO）：

```json
{
  "code": 200,
  "message": "ok",
  "data": {
    "id": 1,
    "categoryId": 1,
    "category": "sketch",
    "userId": 1,
    "url": "http://8.148.82.230:9000/freehand/1/sketch/xxxxxxxx.png",
    "uploader": null
  }
}
```

常见错误：同 6.1。

### 7.2 手绘图详情（含上传者）

`GET /freehand/{id}`

任意登录用户可查看。响应 `data` 为 FreehandVO，`uploader` 含上传者信息：

```json
{
  "code": 200,
  "message": "ok",
  "data": {
    "id": 1,
    "categoryId": 1,
    "category": "sketch",
    "userId": 1,
    "url": "http://8.148.82.230:9000/freehand/1/sketch/xxxxxxxx.png",
    "uploader": {
      "id": 1,
      "nickname": "栗子",
      "avatar": "http://8.148.82.230:9000/avatar/xxxx.png"
    }
  }
}
```

常见错误：404 手绘图不存在。

### 7.3 全站手绘图分页列表

`GET /freehand/list`（公开）

| 参数 | 位置 | 类型 | 必填 | 默认 | 说明 |
| --- | --- | --- | --- | --- | --- |
| categoryId | query | long | 否 | - | 按类别 ID 过滤，不传查全部 |
| pageNum | query | int | 否 | 1 | 页码，≥1 |
| pageSize | query | int | 否 | 10 | 每页条数，1-100 |
| sort | query | string | 否 | latest | 排序：`latest` 最新（id 倒序）/ `likes` 点赞最多（点赞数相同时 id 倒序）；未知值按 `latest` 处理 |

响应 `data` 为 PageResult<FreehandVO>（列表项不含 `uploader`，为 `null`）。

### 7.4 修改手绘图类别

`POST /freehand/update/{id}`

请求体：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| category | string | 是 | 类别名称，≤50 字符，不能包含 `/`、`\`、`..`、`?`、`#`；不存在时自动创建 |

```json
{ "category": "color" }
```

响应：

```json
{ "code": 200, "message": "ok", "data": null }
```

常见错误：400 类别校验失败；404 手绘图不存在（含他人作品）。

### 7.5 删除手绘图

`POST /freehand/delete/{id}`

删除数据库记录，并同步删除对象存储中的文件。

响应：

```json
{ "code": 200, "message": "ok", "data": null }
```

常见错误：404 手绘图不存在；500 删除文件失败。

### 7.6 手绘图类别列表

`GET /freehand/categories`（公开）

仅返回有手绘图引用的类别，用于筛选标签与上传联想。

响应 `data`（List<CategoryVO>）：

```json
[
  { "id": 1, "name": "sketch" }
]
```

### 7.7 全部手绘图类别

`GET /freehand/categories/all`（**管理员**）

返回全部类别，包括暂时没有手绘图引用的空类别。响应同 7.6。

### 7.8 新增手绘图类别

`POST /freehand/categories/add`（需登录）

请求体：

```json
{ "name": "sketch" }
```

响应 `data` 为 CategoryVO。同名类别已存在时返回 409。

### 7.9 修改手绘图类别名称

`POST /freehand/categories/update/{id}`（**管理员**）

请求体：

```json
{ "name": "color" }
```

类别改名后，所有引用该类别的内容会自动显示新名称。

常见错误：404 类别不存在；409 类别已存在。

### 7.10 删除手绘图类别

`POST /freehand/categories/delete/{id}`（**管理员**）

仅允许删除没有被手绘图引用的类别。

常见错误：404 类别不存在；409 类别正在使用，无法删除。

### 7.11 管理员修改任意手绘图类别

`POST /admin/freehand/update/{id}`（**管理员**）

请求体同 7.4：

```json
{ "category": "color" }
```

类别不存在时自动创建。常见错误：400 类别校验失败；404 手绘图不存在。

### 7.12 管理员删除任意手绘图

`POST /admin/freehand/delete/{id}`（**管理员**）

删除任意作者的手绘图数据库记录，并同步删除对象存储中的文件与点赞记录。

常见错误：404 手绘图不存在；500 删除文件失败。

---

## 8. 点赞 `/like`

> 图片与手绘图共用一套点赞接口，需 **登录**；同一用户对同一内容只能点赞一次，再次调用即取消点赞。

### 8.1 切换点赞状态

`POST /like/toggle`

请求体：

| 字段 | 类型 | 必填 | 说明 |
| --- | --- | --- | --- |
| targetType | string | 是 | 目标类型：`image`（图片）/ `freehand`（手绘图） |
| targetId | long | 是 | 目标内容 ID，>0 |

```json
{ "targetType": "image", "targetId": 8 }
```

响应 `data`（LikeStatusVO）：

```json
{
  "code": 200,
  "message": "ok",
  "data": {
    "liked": true,
    "likeCount": 3
  }
}
```

常见错误：400 点赞类型或目标参数非法；401 未登录；404 图片 / 手绘图不存在。

---

## 9. 接口总览

| 方法 | 路径 | 说明 | 权限 |
| --- | --- | --- | --- |
| POST | /email/send | 发送注册验证码 | 公开（60s 限频） |
| POST | /user/register | 注册 | 公开 |
| POST | /user/login | 登录 | 公开（失败 5 次锁 15 分钟） |
| POST | /user/logout | 登出 | 登录 |
| GET | /user/me | 当前登录用户 | 登录 |
| GET | /user/{id} | 按 ID 查用户 | 登录（本人或管理员） |
| POST | /user/update/me | 更新当前用户资料（昵称/邮箱） | 登录 |
| POST | /user/avatar/pre-upload | 预上传头像 | 公开 |
| POST | /user/avatar | 修改当前用户头像 | 登录 |
| GET | /admin/user/list | 用户分页列表 | 管理员 |
| GET | /admin/user/{id} | 用户详情 | 管理员 |
| POST | /admin/user/update/{id} | 修改用户角色/状态 | 管理员 |
| POST | /admin/user/delete/{id} | 删除用户 | 管理员 |
| GET | /comic/list | 漫画分页列表 | 公开 |
| GET | /comic/{id} | 漫画详情 | 公开 |
| GET | /comic/Episode | 章节列表 | 登录 |
| POST | /comic/uploadCover | 上传封面 | 管理员 |
| POST | /comic/add | 添加漫画 | 管理员 |
| POST | /image/add | 上传图片 | 登录 |
| GET | /image/{id} | 图片详情（含上传者） | 登录 |
| GET | /image/list | 全站图片分页列表 | 公开 |
| GET | /image/categories | 有内容的图片类别 | 公开 |
| GET | /image/categories/all | 全部图片类别 | 管理员 |
| POST | /image/categories/add | 新增图片类别 | 登录 |
| POST | /image/categories/update/{id} | 修改图片类别名称 | 管理员 |
| POST | /image/categories/delete/{id} | 删除图片类别 | 管理员 |
| POST | /image/update/{id} | 修改图片类别 | 登录 |
| POST | /image/delete/{id} | 删除图片 | 登录 |
| POST | /admin/image/update/{id} | 管理员修改任意图片类别 | 管理员 |
| POST | /admin/image/delete/{id} | 管理员删除任意图片 | 管理员 |
| POST | /freehand/add | 上传手绘图 | 登录 |
| GET | /freehand/{id} | 手绘图详情（含上传者） | 登录 |
| GET | /freehand/list | 全站手绘图分页列表 | 公开 |
| GET | /freehand/categories | 有内容的手绘图类别 | 公开 |
| GET | /freehand/categories/all | 全部手绘图类别 | 管理员 |
| POST | /freehand/categories/add | 新增手绘图类别 | 登录 |
| POST | /freehand/categories/update/{id} | 修改手绘图类别名称 | 管理员 |
| POST | /freehand/categories/delete/{id} | 删除手绘图类别 | 管理员 |
| POST | /freehand/update/{id} | 修改手绘图类别 | 登录 |
| POST | /freehand/delete/{id} | 删除手绘图 | 登录 |
| POST | /admin/freehand/update/{id} | 管理员修改任意手绘图类别 | 管理员 |
| POST | /admin/freehand/delete/{id} | 管理员删除任意手绘图 | 管理员 |
| POST | /like/toggle | 点赞 / 取消点赞（图片、手绘图） | 登录 |

---

## 10. 数据模型

### UserVO

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | long | 用户 ID |
| username | string | 用户名 |
| nickname | string | 昵称 |
| email | string | 邮箱 |
| avatar | string | 头像 URL，可为 null |
| role | int | 角色：1-普通用户，2-管理员 |
| status | int | 状态：1-正常，0-禁用 |
| createTime | string | 创建时间 |

### ComicVO

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | long | 漫画 ID |
| title | string | 漫画名 |
| cover | string | 封面 URL |
| totalChapters | int | 总话数 |
| sort | int | 排序值 |

### EpisodeVO

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| epNo | int | 话号 |
| totalPage | int | 本话页数 |

### ImageVO

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | long | 图片 ID |
| categoryId | long | 类别 ID |
| category | string | 类别名称 |
| userId | long | 所属用户 ID |
| url | string | 图片访问地址 |
| likeCount | int | 点赞数 |
| liked | boolean | 当前登录用户是否已点赞，游客为 false |
| uploader | ImageUploaderVO | 上传者信息，仅详情接口返回，其余为 null |

### FreehandVO

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | long | 手绘图 ID |
| categoryId | long | 类别 ID |
| category | string | 类别名称 |
| userId | long | 所属用户 ID |
| url | string | 图片访问地址 |
| likeCount | int | 点赞数 |
| liked | boolean | 当前登录用户是否已点赞，游客为 false |
| uploader | FreehandUploaderVO | 上传者信息，仅详情接口返回，其余为 null |

### CategoryVO

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | long | 类别 ID |
| name | string | 类别名称 |

### FreehandUploaderVO

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| id | long | 用户 ID |
| nickname | string | 昵称 |
| avatar | string | 头像地址 |

### PageResult<T>

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| list | array | 当前页数据 |
| total | long | 总记录数 |
| pageNum | int | 当前页码 |
| pageSize | int | 每页大小 |
