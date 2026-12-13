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

本机 application-local.properties 设置 suiyu.local-code=true 后，回环地址请求的验证码打印到启动服务的控制台。仅限本地开发，禁止对外代理此模式。默认关闭，尚未接入短信运营商。验证码 5 分钟有效，重启失效，每个号码间隔 60 秒，错误 5 次失效。登录令牌有效期 7 天。

- POST /api/auth/code 提交 {"phone":"手机号"}
- POST /api/auth/login 提交 {"phone":"手机号","code":"六位验证码"}，返回 token 和 user
- GET /api/auth/me 和 POST /api/auth/logout 携带 Authorization: Bearer <token>

数据库启动时按 Liquibase changelog.yaml 建表，保留已有数据。

也可在项目根目录使用 MySQL 客户端执行 `SOURCE suiyu.sql;` 手动初始化三张业务表。脚本默认使用 `suiyu` 库，若配置了其他 DB_NAME，请先同步修改脚本中的建库和选库语句。导入后可正常启用 Liquibase。

