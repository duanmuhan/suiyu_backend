# 随遇后端

使用 JDK 21 和 Maven 3.9，在项目根目录执行

```sh
mvn package
java -jar suiyu-server/target/suiyu-server.jar
```

也可在 IDEA 运行 SuiyuApplication。默认连接 127.0.0.1:3306，用户 root，启动时自动创建 suiyu 库，需要建库权限。根目录 application-local.properties 使用 spring.datasource.password 设置本机密码。使用环境变量 DB_PASSWORD 时请移走该文件。可用 DB_HOST、DB_PORT、DB_USER、DB_NAME 修改连接参数。生产环境请预建库、使用专用账号并配置可信 TLS。

- [Swagger UI](http://localhost:8080/swagger-ui/index.html)
- [OpenAPI](http://localhost:8080/v3/api-docs)
- [数据库检查](http://localhost:8080/api/health)

## Docker Desktop

在终端设置 DB_PASSWORD 后执行

```sh
docker build -t suiyu-server .
docker run --rm -p 127.0.0.1:8080:8080 -e DB_HOST=host.docker.internal -e DB_PASSWORD suiyu-server
```

容器需要能访问宿主机 MySQL，账号需允许对应来源连接。

## 手机号登录

React Native 客户端使用 /api/auth/sms/send 和 /api/auth/sms/verify，支持 +86 前缀。若 8080 已被占用，可在项目根目录运行

```sh
java -jar suiyu-server/target/suiyu-server.jar --server.address=127.0.0.1 --server.port=8081
```

本机 application-local.properties 设置 suiyu.local-code=true 后，回环地址请求的验证码打印到启动服务的控制台。仅限本地开发，禁止对外代理此模式。默认关闭，尚未接入短信运营商。验证码 5 分钟有效，重启失效，每个号码间隔 60 秒，错误 5 次失效。登录令牌有效期 6 个自然月。

- POST /api/auth/code 提交 {"phone":"手机号"}
- POST /api/auth/login 提交 {"phone":"手机号","code":"六位验证码"}，返回 token 和 user
- GET /api/auth/me 和 POST /api/auth/logout 携带 Authorization: Bearer <token>
- 客户端启动时调用 `POST /api/auth/refresh`，携带 `Authorization: Bearer <token>`，无需请求体。成功返回 `{token, user}`，请立即保存新令牌。新令牌有效期为 6 个自然月，旧令牌立即失效。过期、已注销或重复使用的令牌返回 401，需重新登录。如果服务端已完成换发但客户端未收到新令牌，也需重新登录。

数据库启动时按 Liquibase changelog.yaml 建表，保留已有数据。

也可在项目根目录使用 MySQL 客户端执行 `SOURCE suiyu.sql;` 手动初始化业务表。脚本默认使用 `suiyu` 库，若配置了其他 DB_NAME，请先同步修改脚本中的建库和选库语句。导入后可正常启用 Liquibase。

## 好友和最近互动

所有接口都需携带 `Authorization: Bearer <token>`。路径中的 id 是对方的数字随遇号，好友接口不返回手机号。Swagger 中可在“好友与最近互动”分组调试。

| 方法 | 路径 | 用途 |
| --- | --- | --- |
| GET | /api/friends | 双向好友列表 |
| GET | /api/friends/search?q=关键词 | 昵称包含关键词或随遇号精确匹配，最多返回 30 人 |
| POST | /api/friends/requests/{id} | 发送申请，可附带 `{"note":"你好"}`，上限 120 个字符 |
| GET | /api/friends/requests | 收到的申请及当前处理结果 |
| POST | /api/friends/requests/{id}/accept | 接收方同意并建立好友关系 |
| POST | /api/friends/requests/{id}/ignore | 接收方忽略申请 |
| DELETE | /api/friends/{id} | 双向解除好友关系，保留最近互动 |
| POST | /api/friends/blocked/{id} | 拉黑，移除好友、申请及双方最近互动，结束彼此间的匹配 |
| GET | /api/friends/blocked | 查询自己设置的黑名单 |
| DELETE | /api/friends/blocked/{id} | 解除自己的拉黑设置，不恢复好友关系 |
| GET | /api/friends/recent | 最近互动的 50 人，按最后一次匹配开始时间倒序 |

双方确认语音、视频或照片匹配后更新最近互动。任意一方拉黑期间，双方无法互相搜索、申请或随机匹配。关系状态包括 NONE、SENT、RECEIVED、IGNORED、FRIEND、BLOCKED。

四张表均以自增 id 为主键，以 (user_id, friend_id) 为有方向的唯一键。

| 表 | user_id | friend_id | 写入规则 |
|---|---|---|---|
| suiyu_friend | 好友列表所有者 | 好友 | 同意时事务内双向写入，备注独立保存 |
| suiyu_friend_request | 申请人 | 接收人 | 只允许接收人审批，重新申请替换上次处理结果 |
| suiyu_blacklist | 拉黑操作人 | 被拉黑的人 | 只修改自己的方向，解封不恢复好友 |
| suiyu_recent_interaction | 互动列表所有者 | 匹配对象 | 双向写入，重复匹配只更新模式和时间 |

新库可直接导入 suiyu.sql。旧版本升级时先停止使用旧关系表的服务，再启动一个新实例运行 Liquibase。旧表有数据时迁移后保留为 suiyu_relationship_archive，空表直接移除。确认迁移成功后启动其他新版本实例。

## 实时随机匹配

### HTTP 接口

在 Swagger UI 点击 Authorize，填入登录返回的 token。直接调用时所有接口均需携带 `Authorization: Bearer <token>`。HTTP 和 WebSocket 共用同一账号的匹配状态，可访问任一实例。

| 方法 | 路径 | 用途 |
| --- | --- | --- |
| POST | /api/match/join | 提交 `{"matchType":"VOICE"}`，可选 VOICE、VIDEO、PHOTO。PHOTO 另需 image，caption 可选 |
| GET | /api/match/status | 返回 status 和 matchType。状态依次为 IDLE、WAITING、PAIRED、CONFIRMED、STARTED |
| POST | /api/match/confirm | 配对后确认。双方都确认后进入 STARTED |
| POST | /api/match/cancel | 取消尚未开始的匹配 |
| POST | /api/match/leave | 退出会话并通知对方 |
| GET | /api/match/count | 返回各模式尚未配对的人数，例如 `{"VOICE":1,"VIDEO":0,"PHOTO":0}` |

除 join 外无需请求体。未登录返回 401，参数错误返回 400，重复入队或操作与当前状态不符返回 409。

HTTP 入队后，请在 16 秒内连接 WebSocket `/api/match` 并发送 `{"type":"bind","token":"当前登录令牌"}`，随后每 5 秒发送 ping。收到 paired 后调用 confirm。请先绑定再确认，避免错过实时信令。仅使用 Swagger 可短时验证状态流转，查询状态不续期。原客户端仍可直接用 WebSocket join 和 ready，无需重复入队。

### WebSocket 与部署

- 客户端按已有 EXPO_PUBLIC_AUTH_URL 推导 WebSocket 路径。例如 https://example.com/api/auth 对应 wss://example.com/api/match。真机应使用设备可访问的地址。生产环境使用 HTTPS/WSS，代理需支持 WebSocket 升级。
- 连接后发送 `{"type":"join","mode":"voice","token":"当前登录令牌"}`。voice、video、photo 独立随机排队，账号不能重复入队。photo 还需提供 image（JPEG data URL，最多 100 万字符）和可选的 caption（最多 120 个 UTF-16 单元）。排队时照片暂存于 Redis 会话中，转发后移除对应字段。
- 双方收到 paired 后各自回复 ready，服务端在双方确认后发送 start。音视频双方通过 signal 交换 WebRTC 协商消息。照片双方收到对方的照片及说明，可用 chat 交换临时文字。照片和聊天内容经 Redis 短暂中转，不写入 MySQL。Redis 开启持久化或备份时可能保留消息副本。
- 客户端每 5 秒发送 ping，16 秒未收到消息视为离线。关闭连接或发送 leave 即结束双方会话。4001 表示登录失效，4002 表示重复或无效入队，4003 表示照片格式错误，4004 表示超时，4005 表示对方离开。
- 匹配服务默认连接 Redis 127.0.0.1:6379。多实例使用相同的 MySQL 库、Redis 库和 MATCH_NAMESPACE（默认 suiyu:match）。可用 SPRING_DATA_REDIS_HOST、SPRING_DATA_REDIS_PORT、SPRING_DATA_REDIS_PASSWORD 覆盖连接配置。部署在不同主机或容器时请指向同一 Redis 地址。不同环境使用不同 MATCH_NAMESPACE。
- Redis 的 `{suiyu:match}:queue:voice`、`{suiyu:match}:queue:video`、`{suiyu:match}:queue:photo` 是三个独立集合。Lua 脚本负责全局账号去重、随机取出两人、双方就绪和退出清理。user 和 session 键由心跳续期，16 秒后过期。队列停止使用后 32 秒过期。实例使用独立 inbox 按序投递消息，停止投递后 20 秒过期。WebSocket 连接仅保存在接入实例，实例故障时对端在会话过期后的下一次心跳退出。
- Redis 需要支持 Lua 脚本执行，并允许访问上述命名空间。Redis 不可用时匹配服务不会切回本机队列，避免同一账号在不同实例重复配对。
- 首次部署到空 MySQL 库时，先启动一个实例完成 Liquibase 元数据表初始化，再启动其余实例，避免并发创建 DATABASECHANGELOG 失败。Windows 前台运行 Redis 时，如果命令行标题出现“选择”且 PING 超时，可按 Esc 退出选择。
- 客户端音视频需要包含 react-native-webrtc 和 react-native-incall-manager 的原生构建，Expo Go 无法使用这两个模块。未配置 ICE 服务时仅尝试直接连接，适合局域网联调。可通过 EXPO_PUBLIC_ICE_SERVERS 设置 JSON 数组，例如 `[{"urls":"stun:stun.example.com:3478"}]`。公网需部署可用的 STUN/TURN 服务，生产环境应由服务端签发短期 TURN 凭据，切勿在客户端嵌入长期密钥。点对点连接可能向对方暴露网络地址。
- 联调时用三个不同账号分别进入三个模式，确保独自等待不会匹配成功。再用三个账号按对应模式加入，检查双向进入、静音、镜头、照片说明和聊天。逐组挂断并验证对端结束，断网则等待心跳超时。
