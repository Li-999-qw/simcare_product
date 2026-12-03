<script setup>
import { types, scoreTotal } from "./case-api";
import CaseImage from "./CaseImage.vue";
defineProps({
  draft: { type: Object, required: true },
  dimensions: { type: Array, default: () => [] },
});
</script>
<template>
  <div class="author-columns summary-columns">
    <section class="author-panel">
      <h2>▎案例内容摘要</h2>
      <div class="author-grid">
        <section class="summary-card">
          <h3>▤ 01 基本信息</h3>
          <p><b>案例名称</b> {{ draft.info.name || "未填写" }}</p>
          <p>
            <b>所属学科</b> {{ draft.info.subject }} <b>病例类型</b>
            {{ types[draft.info.type] }}
          </p>
          <p><b>教学目标</b> {{ draft.info.objectives }}</p>
          <p><b>案例简介</b> {{ draft.info.overview }}</p>
        </section>
        <section class="summary-card">
          <h3>♙ 02 患者设定</h3>
          <div class="summary-patient">
            <CaseImage :image="draft.patient.photo" /><strong>{{
              draft.patient.name
            }}</strong
            ><span>{{ ["未知", "男", "女"][draft.patient.gender] }}</span
            ><span>{{ draft.patient.age ?? "—" }}岁</span>
          </div>
          <p><b>主诉</b> {{ draft.patient.complaint }}</p>
          <details>
            <summary>查看患者详细资料</summary>
            <p
              v-for="(label, key) in {
                background: '问诊背景',
                information: '其他信息',
                illnessHistory: '现病史',
                pastHistory: '既往史',
                personalHistory: '个人史',
                familyHistory: '家族史',
                allergyHistory: '过敏史',
              }"
              :key="key"
            >
              <b>{{ label }}</b> {{ draft.patient[key] || "—" }}
            </p>
          </details>
        </section>
      </div>
      <section class="summary-card">
        <h3>▱ 03 场景设计</h3>
        <div class="summary-flow">
          <span v-for="(s, i) in draft.scenes" :key="i"
            >{{ String(i + 1).padStart(2, "0") }} {{ s.name }}</span
          >
        </div>
        <details v-for="(s, i) in draft.scenes" :key="i">
          <summary>{{ s.name }}</summary>
          <p>患者病情 {{ s.status }}</p>
          <p>开场白 {{ s.opening }}</p>
          <p>教学参考 {{ s.teaching }}</p>
          <p>
            检查与检验：{{
              (s.reports || []).map((r) => r.title).join("、") || "未配置"
            }}
          </p>
        </details>
      </section>
      <section class="summary-card">
        <h3>
          ☑ 04 评分设置
          <small
            >{{ draft.scores.length }}项 /
            {{ scoreTotal(draft.scores) }}分</small
          >
        </h3>
        <div class="summary-flow">
          <span v-for="d in dimensions" :key="d.id"
            >{{ d.name }}
            {{
              draft.scores.filter((s) => s.dimension === d.name).length
            }}项</span
          >
        </div>
        <details>
          <summary>查看全部评分项目</summary>
          <p v-for="(s, i) in draft.scores" :key="i">
            {{ s.dimension }} · {{ s.name }} {{ s.value }}分 — {{ s.detail }}
          </p>
        </details>
      </section>
    </section>
    <aside class="author-panel summary-check">
      <h2>▎内容检查</h2>
      <p>
        {{
          draft.info.name &&
          draft.info.subject &&
          draft.info.objectives &&
          draft.info.overview
            ? "✓"
            : "○"
        }}
        基本信息
      </p>
      <p>
        {{ draft.patient.name && draft.patient.complaint ? "✓" : "○" }} 患者设定
      </p>
      <p>
        {{ draft.scenes.every((s) => s.name && s.status) ? "✓" : "○" }}
        {{ draft.scenes.length }}个场景
      </p>
      <p>✓ {{ draft.bodyValues.length }}项体检个性化设置</p>
      <p>
        {{ scoreTotal(draft.scores) === 100 ? "✓" : "○" }} 评分设置（{{
          draft.scores.length
        }}项）
      </p>
      <hr />
      <h3>总分</h3>
      <strong>{{ scoreTotal(draft.scores) }}<small>/ 100 分</small></strong
      ><progress :value="scoreTotal(draft.scores)" max="100" />
    </aside>
  </div>
</template>
