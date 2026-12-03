<script setup>
import { ref, onMounted } from "vue";
import { apiRequest } from "../../shared/api/auth-api";
const selected = ref("bailian"),
  state = ref({}),
  busy = ref(false),
  message = ref("");
const options = [
  {
    id: "bailian",
    name: "百炼模型",
    description: "使用现有百炼模型配置",
    key: "bailianConfigured",
  },
  {
    id: "deepseek",
    name: "DeepSeek Flash",
    description: "关闭深度思考，适合快速响应",
    key: "deepseekConfigured",
  },
  {
    id: "deepseek-high",
    name: "DeepSeek Flash + high",
    description: "开启高强度思考，响应可能需要更长时间",
    key: "deepseekConfigured",
  },
];
async function load() {
  busy.value = true;
  try {
    state.value = await apiRequest("/admin/model-config");
    selected.value = state.value.selected;
  } catch (e) {
    message.value = e.message;
  } finally {
    busy.value = false;
  }
}
async function save() {
  busy.value = true;
  message.value = "";
  try {
    state.value = await apiRequest("/admin/model-config", {
      method: "PUT",
      body: { selected: selected.value },
    });
    message.value = "已保存，新请求将使用所选模型";
  } catch (e) {
    message.value = e.message;
  } finally {
    busy.value = false;
  }
}
onMounted(load);
</script>
<template>
  <main class="model-page">
    <h1>模型配置</h1>
    <section class="model-summary">
      <div>
        <span class="summary-icon">AI</span>
        <div>
          <small>当前使用模型</small
          ><strong>{{
            options.find((item) => item.id === state.selected)?.name ||
            "正在读取…"
          }}</strong>
        </div>
      </div>
      <button :disabled="busy" @click="load">刷新配置</button>
    </section>
    <section class="model-list">
      <header>
        <h2>模型列表</h2>
        <span>共 {{ options.length }} 项</span>
      </header>
      <div class="table-scroll">
        <table>
          <thead>
            <tr>
              <th>选择</th>
              <th>模型名称</th>
              <th>服务商</th>
              <th>模式说明</th>
              <th>密钥状态</th>
              <th>使用状态</th>
            </tr>
          </thead>
          <tbody>
            <tr
              v-for="item in options"
              :key="item.id"
              :class="{ selected: selected === item.id }"
            >
              <td>
                <input
                  v-model="selected"
                  type="radio"
                  name="ai-model"
                  :aria-label="item.name"
                  :value="item.id"
                  :disabled="busy || !state[item.key]"
                />
              </td>
              <td>
                <label class="model-name"
                  ><span class="model-icon">{{
                    item.id === "bailian" ? "百" : "D"
                  }}</span
                  >{{ item.name }}</label
                >
              </td>
              <td>{{ item.id === "bailian" ? "阿里云百炼" : "DeepSeek" }}</td>
              <td class="description">{{ item.description }}</td>
              <td>
                <span class="badge" :class="{ ready: state[item.key] }">{{
                  state[item.key] ? "已配置" : "未配置"
                }}</span>
              </td>
              <td>
                <span v-if="state.selected === item.id" class="badge active"
                  >使用中</span
                ><span v-else class="muted">未启用</span>
              </td>
            </tr>
          </tbody>
        </table>
      </div>
      <footer>
        <div>
          <p class="hint">
            统一用于患者对话、评分与检验生成。密钥在后端配置，填写后重启后端生效。
          </p>
          <p v-if="message" role="status">{{ message }}</p>
        </div>
        <button
          class="primary"
          :disabled="busy || !state.selected || selected === state.selected"
          @click="save"
        >
          {{ busy ? "处理中…" : "保存配置" }}
        </button>
      </footer>
    </section>
  </main>
</template>
<style scoped>
.model-page {
  padding: 28px 32px;
  flex: 1;
  min-width: 0;
  color: #eeedf8;
  background: #0b0a19;
  font-size: 15px;
}
.model-page h1 {
  font-size: 28px;
  margin: 4px 0 26px;
}
.model-summary,
.model-list {
  background: linear-gradient(120deg, #151627, #101020);
  border: 1px solid #414055;
  border-radius: 10px;
}
.model-summary {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 22px 26px;
  margin-bottom: 22px;
  gap: 20px;
}
.model-summary > div {
  display: flex;
  align-items: center;
  gap: 20px;
}
.summary-icon {
  display: grid;
  place-items: center;
  background: linear-gradient(135deg, #673a91, #26213f);
  border: 1px solid #7951a0;
  border-radius: 12px;
  width: 52px;
  height: 52px;
  font-weight: 700;
  color: #e5ceff;
}
.model-summary small {
  display: block;
  color: #adaac1;
  margin-bottom: 7px;
}
.model-summary strong {
  font-size: 21px;
}
.model-list {
  padding: 18px;
  min-height: 420px;
  display: flex;
  flex-direction: column;
}
.model-list header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 16px;
}
.model-list h2 {
  font-size: 21px;
  margin: 0;
}
.model-list header > span,
.muted,
.hint {
  color: #a5a2ba;
}
.table-scroll {
  overflow: auto;
}
table {
  width: 100%;
  border-collapse: collapse;
  text-align: left;
  white-space: nowrap;
  font-size: 15px;
}
th,
td {
  padding: 17px 16px;
  border-bottom: 1px solid #343348;
}
th {
  background: #202035;
  font-weight: 600;
}
tr.selected td {
  background: #9d6ef00a;
}
th:first-child,
td:first-child {
  width: 58px;
  text-align: center;
}
.model-page input[type="radio"] {
  width: 16px;
  height: 16px;
  min-height: 0;
  accent-color: #a66afa;
  cursor: pointer;
}
.model-name {
  display: flex;
  align-items: center;
  gap: 12px;
  font-weight: 600;
}
.model-icon {
  display: inline-grid;
  place-items: center;
  width: 30px;
  height: 30px;
  border-radius: 8px;
  background: linear-gradient(#9460c9, #57317f);
  color: white;
  font-size: 14px;
}
.description {
  white-space: normal;
  min-width: 220px;
  color: #b5b2c9;
  line-height: 1.6;
}
.badge {
  display: inline-block;
  background: #353042;
  color: #b7b0c8;
  border-radius: 5px;
  padding: 4px 10px;
  font-size: 13px;
}
.badge.ready {
  background: #17463e;
  color: #a3dfc8;
}
.badge.active {
  background: #592770;
  color: #e0b8ef;
}
.model-page button {
  font: inherit;
  color: inherit;
  background: #1c1c30;
  border: 1px solid #4d4c60;
  border-radius: 6px;
  padding: 9px 18px;
  cursor: pointer;
  white-space: nowrap;
}
.model-page button.primary {
  background: linear-gradient(#8741eb, #5c29bb);
  border-color: #8657ba;
}
.model-page button:disabled {
  opacity: 0.5;
  cursor: default;
}
.model-page button:focus-visible,
.model-page input:focus-visible {
  outline: 2px solid #c8a3ff;
  outline-offset: 3px;
}
footer {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: 20px;
  margin-top: auto;
  padding-top: 28px;
}
footer p {
  margin: 5px 0;
  font-size: 13px;
  line-height: 1.7;
}
footer [role="status"] {
  color: #d5bbff;
}
@media (max-width: 700px) {
  .model-page {
    padding: 20px 12px;
  }
  .model-summary {
    padding: 16px;
  }
  .model-summary strong {
    font-size: 17px;
  }
  footer {
    align-items: flex-start;
    flex-direction: column;
  }
}
</style>
