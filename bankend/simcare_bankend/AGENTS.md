# 后端开发约定
每次修改前阅读并遵循相对于本文件的两份规范：
- ../../../note/backend-standards.md
- ../../../note/database-standards.md

修改 API 时同时核对 ../../../note/frontend-standards.md。使用 Java 8 兼容语法与依赖。本地数据库凭据仅保存在忽略的 application-local.properties 中，部署时通过环境变量注入。

所有业务删除统一采用逻辑删除，设置 is_delete，列表、详情及修改均排除已删除记录。

按用户要求，数据库业务日期用 LocalDate，日期时间和 create_time/update_time 由 Java LocalDateTime 显式赋值，统一 Asia/Shanghai（使用 BeijingTime）。插入设置创建和修改时间；更新、逻辑删除设置修改时间，不覆盖创建时间。不得依赖 CURRENT_TIMESTAMP 自动赋值。API 时间点仍转换为 ISO 8601 UTC；历史 UTC 数据不可未经核对批量加 8 小时。
