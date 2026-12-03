# Java 时间写入约定

从本次版本开始，业务 DATETIME 按北京时间（Asia/Shanghai）写入。日期使用 LocalDate；日期时间使用 LocalDateTime；审计时间统一调用 BeijingTime.now()，通过 JDBC 参数绑定。日期、采样时间等报告字段仍保留用户填写值，不用保存时刻替换。

账号、审核、教学组、案例、患者、场景、评分、体检值及报告明细已覆盖。插入显式传入 create_time、update_time；更新和逻辑删除仅修改 update_time。case_design_score_item 没有 update_time，按现有表结构仅在创建时写入 create_time。教学组成员恢复沿用原业务语义：create_time 表示本次加入时间。

数据库默认值和 ON UPDATE 定义保留以兼容其他数据库客户端，但当前应用业务写入均显式传值，不依赖这些默认值。Java 业务时区为 Asia/Shanghai，JDBC 使用 connectionTimeZone=%2B08:00&forceConnectionTimeZoneToSession=true，避免依赖 MySQL 命名时区表；SIMCARE_DB_URL 如有外部覆盖，应使用同样的配置。API 时间点继续返回 UTC 的 Z 格式，读取时将北京时间转换为 UTC，报告日期/当地时间不做转换。

此版本没有批量修改历史数据。此前应用使用 UTC 会话产生的 DATETIME 与手工写入的北京时间可能混杂，需核对来源后单独迁移；旧 UTC 记录在新读取约定下会显示为原字段时刻，不能当作已自动纠正。

验证：mvnw.cmd -B -Dcase.db.integration=true test。DatabaseTimeTest 和 CaseIncrementalSaveTest 使用真实 MySQL，强制 UTC 会话验证 Java 时间写入、创建时间保留、更新和删除时间；全部测试写入事务回滚。
