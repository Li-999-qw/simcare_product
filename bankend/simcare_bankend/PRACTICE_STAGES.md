# 阶段提交

POST `/api/v1/cases/{id}/practice/stages`，沿用 currentUser 认证与案例所属教师权限。

请求：attemptKey（每次进入练习生成 UUID）、caseVersion、sceneId（字符串 ID）、stageIndex（从 0 开始）、notes、examinations、applied（当前阶段报告索引）、orders。

返回：practiceId（字符串）、nextStage、completed。最后阶段保存成功后 completed=true。

表：case_practice 主记录；practice_history 九项病史独立字段；practice_examination.batches 保存各次确认的北京时间、序号、项目 ID/分类/名称/结果快照；practice_auxiliary.reports 保存申请报告 ID/类型/名称/检查项目，conclusion 保存手写结论；practice_diagnosis 四项独立字段；practice_orders.orders 保存每条医嘱的类型、名称、药品 ID、剂量、单位、频次、途径、疗程、总量、参数、备注与删除标记。

五张模块表均以 practice_id BIGINT UNSIGNED 关联主表，含 process_id、stage_index、stage_name、is_delete、create_time、update_time。每阶段每模块唯一。JSON 内项目 ID 仍为字符串。Java BeijingTime.now() 显式设置北京时间，更新不覆盖创建时间。

同一事务锁定案例及练习记录、检查版本和阶段顺序，保存五模块后推进 next_stage。同阶段相同请求摘要幂等返回；不同内容拒绝覆盖。数据库故障整笔回滚。前端网络结果不明时保留原请求重试，避免重复保存；明确 4xx 校验失败可重新修改输入。

当前按每次进入练习创建新的 attemptKey，刷新页面会开启新的练习；已提交的阶段仍留在数据库。本改动不提供跨刷新续练或复盘页面。

2026-11-25：第三阶段保存已开放，执行 V2026112501__stage_three_records.sql 新增七张 practice_stage_three_* 表：diagnosis（病情变化）、examination、auxiliary、orders、dialogue、score_job、score_result。无病史采集表。所有记录保留 practice_id、process_id、stage_index=2、逻辑删除及北京时间创建/更新时间；外键关联 case_practice，评分结果额外关联原评分项及第三阶段任务。diagnosis 字段含义为临床判断，evidence 为诊断依据，differential 为后续计划，plan 为诊疗计划，ward_summary 为查房总结（文本上限10000字）；submission_hash 用于重复提交校验。查体、报告及医嘱JSON、对话与逐项评分结构沿用现有已验证契约，按阶段分表写入。第三阶段保存与排队评分同事务，重复提交不会重复插入。第四阶段仍未开放保存。

第三阶段迁移只新增表；先执行SQL，再部署应用。应用回退不删除新表及已保存记录。集成测试覆盖三阶段顺序提交、查房总结保存、逐项评分入库及幂等并回滚测试数据。

模型多问句容错：若结构化 speech 含两个或更多中英文问号，保留前文及第一个完整问句，不再因多问句抛错。仍经过关注点去重与结束状态校验，按成功的一轮记录；语音播放与阶段持久化使用同一整理后的发言。无问号、单问句及合法结束语保持原样。新增仅含日志ID、异常类型和校验原因的失败诊断，模型原始返回仍保留在 log_promot。

患者对话修正：第二阶段的诊断/治疗依据来自本次 attemptKey 对应、同一用户/案例/版本、已提交的 practice_stage_one_diagnosis（diagnosis、plan）及 practice_stage_one_orders（排除 isDelete=true 的医嘱）。不存在本人已提交记录则拒绝生成，不回退到案例标准答案。案例 overview 不进入第二阶段提示词，标准诊断未出现在医生实际诊断时从患者背景中隐去；阶段病情仅作为患者状态参考，不视为医生已告知诊断或已执行治疗。空白诊断使用“我的病/症状”，疑似/待排保留不确定性。

重复问题只阻止该关注点，不再直接结束整段对话；转向其他未解决且未问过的必要关注点。笼统安慰不能标为已解释。模型主动结束须已解决病情/治疗必要性与下一步安排；轮数上限、已自然结束及已无新关注点仍可停止。Redis状态版本升为v2，旧v1状态不再读取，按原TTL到期，不清空其他缓存。验证包含标准诊断不泄露、单一关注点被拦截仍继续、短安慰不触发立即结束，以及本次练习记录与用户隔离的事务回滚集成测试。

最新：第二阶段介入治疗已开放。执行 V2026112405__stage_two_intervention.sql 创建 practice_stage_two_handover/dialogue/score_job/score_result。交接表记录处置摘要、风险沟通、术后计划、交接要点、已获取关键结果（各8000字）和已查看报告；仍关联同一 practice_id，stage_index=1。患者主导对话，此阶段 dialogue.question 是患者提问、answer 是医生回应（与第一阶段角色方向不同）；评分证据明确标注 patientQuestion/doctorAnswer，未获医生回应的最后一条患者发言不算一问一答。实时与后台评分采用第二阶段规则及交接内容，任务和成绩独立入库。第三阶段暂未开放保存。

患者询问状态控制：第二阶段 conversation 请求必须携带本次 attemptKey，返回仍为纯患者发言字符串，语音接口不变。模型结构化返回 speech/topic/resolved/notRelevant/end/newImportantInformation/openingTopic，后端校验并只展示 speech。关注点按治疗必要性、主要风险、过程感受、恢复、后续安排归类，通常选择3～5个必要点，可少于3个或提前结束，不凑数。已解释问题（包括医生主动解释）不再询问；同一关注点只允许一次追问，离开后不再返回追问。结束后正常回应，最多允许一次因新的重要病情/治疗变化补充询问；第8轮起一律停止主动提问，结束不等于自动判定已充分解释或评分通过。

Redis 状态键：`${simcare.redis-prefix}:intervention-dialogue:<userId>:<caseId>:<caseVersion>:<attemptKey>:v1`，服务端维护已解决/不适用关注点、提问次数、轮数、结束标记和最近一次请求摘要/发言。JSON、24小时滑动TTL，每次成功对话后更新；按用户/案例版本/练习隔离。相同请求重试返回缓存发言，不重复推进状态。缓存/模型出错不静默重置并继续提问；重新进入练习产生新 attemptKey。状态不作为考试成绩依据，最终对话仍通过阶段提交持久化。Redis到期后可由当前对话恢复语境，并用患者发言数量限制轮数；模型对“是否解释充分/语义相同/新重要信息”的判断仍存在不确定性。

第二阶段左侧读取 scenes[1] 场景图、名称、开场白和患者设定；模型使用该阶段病情，禁止把治疗完成、并发症等未设置事实编造出来。近期40条消息用于语境，patientTurns 携带本阶段所有患者发言用于去重，最多500条，超过内容上限明确报错而不截断。提示词约束每次至多一个新问题、不重复同义问题，程序另拦截标准化后的相同问句；语义去重仍受模型能力影响。模型请求与返回记录至 log_promot，独立类型2026112405（介入治疗患者沟通）。

2026-11-24 表名调整：执行 V2026112404__stage_one_table_names.sql 后，以下历史说明中的 practice_history/examination/auxiliary/diagnosis/orders/dialogue/score_job/score_result 均对应 practice_stage_one_ 同后缀的新表。八表只保存第一阶段（stage_index=0）；case_practice 为考试主表，practice_id 为关联字段，均保持原名。第二、三阶段提交暂返回 STAGE_STORAGE_UNAVAILABLE，不推进阶段、不写入第一阶段表。未来独立建表使用 practice_stage_two_*、practice_stage_three_*，并实现各自存储后再开放保存。

迁移须停止后端写入及评分任务，确认八表不存在 stage_index<>0 的记录，再执行单条 RENAME TABLE；保留全部行、主键、自增序列与外键关联，不重建数据。若已有其他阶段数据，停止迁移，先安排独立阶段表。旧迁移保持不变，空库按版本顺序执行至 V2026112404；存量库仅执行新增迁移。回退须停止服务并反向执行八表改名，再回退应用版本。

阶段后台评分：V2026112403__practice_scores.sql 新增 practice_score_job 和 practice_score_result。下一阶段/完成练习提交与评分任务快照同事务保存，返回后后台调用 AI，不阻塞进入下一阶段。快照固定提交时的规则及操作内容。每个评分项在 practice_score_result 单独一行，practice_id 为本次练习/考试 ID，process_id 为案例阶段 ID，stage_index 从0起，score_item_id 关联评分项。重复提交及重复任务完成不会重复写入成绩。任务失败最多尝试3次，服务重启后通过租约恢复；最终失败标记 FAILED，不写入虚假零分。实时评价仍只提供即时反馈。

迁移：src/main/resources/db/migration/V2026112401__practice_stages.sql。仅新增六表，不改旧业务数据。

验证：PracticeServiceTest；PatientConversationTest；设置 SIMCARE_PRACTICE_DB_TEST=true 运行 PracticeDatabaseTest，读取被忽略的 application-local.properties，真实库事务测试后回滚所有测试记录。


问答记录：V2026112402__practice_dialogue.sql 新增 practice_dialogue。提交 dialogues 数组，每项 question（最多2000字）、answer（最多4000字），最多500组；按数组顺序一问一答一行，与阶段数据同事务、同幂等校验。保留全部成功问答，不受模型上下文最近40条的限制。患者开场白没有对应提问，不作为问答行保存；失败的模型请求不产生问答行。保存时机为“下一阶段”或“完成练习”，未提交阶段的对话仍为浏览器临时数据。


实时评价：POST `/api/v1/cases/{id}/practice/evaluation`，提交当前快照及 viewedReports（已查看报告索引）。不保存阶段，不推进练习。服务端验证案例归属、版本及场景 ID，只选择 score.stage == stageIndex+1 的评分项。证据包括完整问答、九项病史、确认查体批次与结果、报告申请/查看、检查结论、四项诊断文本及未删除医嘱；不发送界面文案、汇总重复字段或其他阶段内容。未查看的报告不发送结果。缺失内容不推断为已完成。

模型通过现有百炼配置调用，返回每项 id/score/reason/evidenceIds；服务端验证项目完整性与唯一性、分数范围及最多两位小数、证据 ID 存在、非零分有依据，总分由 BigDecimal 计算。输入超过180000字符时拒绝并提示，不静默截断；同一用户不能并发评价。结果只作为当前快照的教学反馈。日志类型2026112403，完整提示词和模型原始返回写入 log_promot。

验证：PracticeEvaluationTest、前端阶段组件测试、practice-evaluation.spec.js。SIMCARE_EVALUATION_LIVE_TEST=true 可执行纯虚构评分样例的真实百炼联调，仅出站固定模拟症状及规则；本地用户 ID 只用于提示词日志归属。


评价性能优化：专用 evaluationDetail 仅读取当前阶段评分及必要报告文本，不加载患者全资料、其他阶段报告、关键影像或序列文件；无查体则不读查体字典和值，无报告则不读报告。模型理由要求约80字、复杂项最多120字，按评分项数设输出预算，保留原模型及完整证据和规则。服务内按用户缓存最近一次成功结果120秒，最多64用户，SHA-256 指纹包含案例/版本/阶段/模型/端点/完整评分上下文；数据变化或到期重新生成，权限与当前案例版本仍每次校验。新增不含临床内容的耗时日志。

只读集成样例对比：完整案例读取4572ms，专用评价读取1094ms；逐字比较两种读取产生的评分上下文一致。该结果是本地样例数据库读取耗时，不代表模型总响应时间。

## 第四阶段：出院日（2026-11-25）
- UI：顶部出院情况；出院诊断、出院用药、随访计划、健康教育四页签。出院小结从当前填写内容汇总，点击弹窗外关闭。
- 诊断由第三阶段实际临床判断带入，必须核对确认；修改诊断后确认状态自动取消。病例标准答案不用于自动填写。
- 出院用药手动从既往医嘱选择或新增，保留继续/调整/新增/停用状态。停用作为停药提醒，删除作为逻辑删除审计。有效处方需剂量、单位、途径、频次、疗程或停药条件。
- 随访支持多条：时间、科室/地点、项目、目的、待回报检查及负责人/结果获取方式。健康教育包括饮食、活动、监测、护理注意事项、就医警示及理解确认。
- 迁移 V2026112502__stage_four_discharge.sql 新建八表：practice_stage_four_summary、diagnosis、orders、followup、education、dialogue、score_job、score_result。共同关联 practice_id 与 process_id，stage_index=3，保留逻辑删除与 Java 北京时间。无历史数据搬迁。
- 保存 API 沿用 stages，新增 discharge:{diagnoses:[{id,name,primary}],confirmed,followups:[{id,time,department,tests,purpose,pending,owner}]}；notes 包含 dischargeCondition,diet,activity,monitoring,care,warning,understanding；orders 增加 reconciliation/sourceId。
- 第四阶段对话采用医生主导出院交代；第三阶段实际记录由后端按用户、案例版本和 attemptKey 读取，仅作一致性参考，不视为已告知患者。提示词日志类型为 2026112502（出院指导患者沟通）。
- 后台评分独立保存逐项结果，出院处方中的停用状态、诊断确认状态随证据传入；第四阶段之后仍不开放未知阶段保存。

## 出院诊断模块移除（2026-11-25）
出院日仅保留出院情况、出院用药、随访计划、健康教育。移除诊断带入、核对校验、小结诊断段及评分证据；新提交不再写入 practice_stage_four_diagnosis，保留历史表与旧数据。

## 随访及健康教育界面调整（2026-11-25）
随访改为弹窗新增、表格展示，每行仅删除；保留时间/科室必填及待回报结果负责人校验。移除患者/家属理解确认输入及小结显示，新评分不发送该字段；历史列保留，新保存写空值。
