# 药品目录扩充（2026-11-24）
来源：国家基本药物目录2018，WHO托管的官方目录PDF。
https://cdn.who.int/media/docs/default-source/essential-medicines/national-essential-medicines-lists-(neml)/wpro_neml/china-2018.pdf

从中文笔画索引结构化提取化学药、生物制品、中成药，排除未列出具体品种的艾滋病用药、血友病用药、避孕药、国家免疫规划疫苗、耐多药结核用药。修复PDF缺字的地尔硫䓬、磺胺甲噁唑；合并跨行品名。生成681条目录记录（保留目录复方及剂型组合名称），加入全拼和拼音首字母，按已有同名记录去重新增615条。

数据文件 medicine-seed-20261124.csv；提取程序 build-medicine-catalog.py；幂等导入程序 SeedMedicinesExpanded.java。单事务插入，不修改既有记录，不恢复逻辑删除记录，时间由Java按北京时间生成。单位不预填，剂量用法须另行填写。

本目录用于教学检索，不是覆盖所有已上市药品、规格、剂型或医院药事准入的完整处方字典。后续可继续导入院内药品目录。

检索结果上限从30提高到100；精确名称优先，名称前缀次之，其余模糊匹配。原有中文名和拼音缩写仍然可用。
