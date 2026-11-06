# Simcare 后端
Java 8、Spring Boot 2.7.18、Maven Wrapper 3.9.11。
认证模块使用 JWT、Redis、独立 BCrypt 和 Spring MVC LoginInterceptor。

## 本地运行
在本目录执行 PowerShell 命令：

```powershell
$env:JAVA_HOME = (Resolve-Path '../../../soft/jdk1.8').Path
.\mvnw.cmd package
& "$env:JAVA_HOME/bin/java.exe" -jar target/simcare-bankend-0.1.0.jar
```

服务监听 127.0.0.1:8090。需先启动配置好的本地 Redis，MySQL 使用现有 simcare_database/sys_user。
application-local.properties 已被 Git 忽略，保存 SIMCARE_DB_PASSWORD、SIMCARE_REDIS_PASSWORD、SIMCARE_JWT_SECRET。
JWT 密钥必须是 32 字节随机值的 Base64 编码。部署时可通过同名环境变量注入。
前端通过 NGINX 的 /api/ 代理访问后端。

## 管理员初始化
显式设置 SIMCARE_INITIAL_ADMIN_PASSWORD 后，运行：

```powershell
& "$env:JAVA_HOME/bin/java.exe" -jar target/simcare-bankend-0.1.0.jar --spring.main.web-application-type=none --simcare.initialize-admin=true
Remove-Item Env:SIMCARE_INITIAL_ADMIN_PASSWORD
```

初始化仅在 admin 不存在时创建。重复执行保留已有管理员密码；同名非管理员或已删除账号会阻止初始化。
本地管理员已完成初始化，使用用户指定的初始密码。
既有用户表无需执行新建表 SQL。旧密码格式需另行核实，当前登录支持本项目生成的 BCrypt 摘要。

## 接口
前缀 /api/v1/auth。GET /captcha 获取验证码；POST /register 注册；POST /login 登录；
GET /me 获取当前身份；POST /logout 退出。后两项需要 Authorization: Bearer <token>。
注册请求字段、角色约束、Redis 生命周期和验证记录见 ../../docs/design/login-registration.md。

## 教学组管理
教师首页对应 /teacher/cases。接口前缀 /api/v1/teaching-groups，
覆盖本人教学组、图标、学生目录、成员加入与移出。
契约见 ../../docs/openapi-teaching.json，实施与验证说明见 ../../docs/design/teaching-groups.md。
本地数据库已应用 src/main/resources/db/migration/V2026110501__teaching_group_icons.sql。
新环境须先确认 teaching_group、teaching_group_student 和 sys_user 存在，再核对并执行一次该增量SQL；应用不会自动修改表结构。
