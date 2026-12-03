# 药品检索初始数据（2026-11-23）
来源：国家基本药物目录（2018年版），用于教学场景药品通用名检索。
https://cdn.who.int/media/docs/default-source/essential-medicines/national-essential-medicines-lists-(neml)/china-2018.pdf
实际目录地址：https://cdn.who.int/media/docs/default-source/essential-medicines/national-essential-medicines-lists-(neml)/wpro_neml/china-2018.pdf
本批包含70个通用名；不是完整药品目录，不提供默认剂量、频次、途径或规格。拼音缩写位于note字段。medicine_unit留空，用户选择剂量单位。
运行 scripts/SeedMedicines.java，使用现有本地连接配置，事务中逐项按名称判重（包括逻辑删除项），不覆盖旧记录。时间由Java LocalDateTime按Asia/Shanghai生成。
新增接口 GET /api/v1/cases/medicines?keyword=，教师权限，中文名称或备注缩写匹配，过滤is_delete=0，最多30条，ID返回字符串。
验证：SELECT COUNT(*) FROM test_medicine WHERE note LIKE '%批次20261123%' AND is_delete=0;
回滚：仅将本批次新增记录is_delete置1，update_time由Java北京时间传入，不物理删除。
本次医嘱仍为页面内练习记录，行删除设置isDelete=true；离开页面清空。未新增医嘱持久化接口。
