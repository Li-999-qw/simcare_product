<script setup>
import { ref } from "vue";
import router from "../../router";
import { currentUser, logout } from "../../shared/api/auth-api";
import "../teaching/teaching.css";
const error = ref("");
async function signOut() {
  try {
    await logout();
    router.replace("/");
  } catch (e) {
    error.value = e.message;
  }
}
</script>
<template>
  <div class="teaching-shell case-shell">
    <header class="teacher-topbar">
      <div class="teacher-brand">
        <span class="medical-mark">✚</span>临床思维训练系统
      </div>
      <div class="teacher-account">
        <span class="account-avatar">{{
          currentUser?.nickName?.slice(0, 1)
        }}</span>
        <div>
          <strong>{{ currentUser?.nickName }}</strong
          ><small>教师</small>
        </div>
        <button @click="signOut">退出登录</button>
      </div>
    </header>
    <div class="teacher-layout">
      <aside class="teacher-sidebar">
        <h2><span>▣</span>教师工作台</h2>
        <RouterLink class="teacher-nav-link" to="/teacher/cases"
          >♧ 我的教学组</RouterLink
        ><RouterLink
          class="teacher-nav-link"
          :class="{
            'sidebar-active': $route.path.startsWith('/teacher/case-library'),
          }"
          to="/teacher/case-library"
          >⊞ 案例管理</RouterLink
        >
        <RouterLink
          class="teacher-nav-link"
          :class="{ 'sidebar-active': $route.path === '/teacher/exams' }"
          to="/teacher/exams"
          >▤ 考试管理</RouterLink
        >
        <RouterLink
          class="teacher-nav-link"
          :class="{
            'sidebar-active': $route.path.startsWith('/teacher/results'),
          }"
          to="/teacher/results"
          >▥ 成绩统计</RouterLink
        >
      </aside>
      <main class="teacher-main">
        <p v-if="error" role="alert">{{ error }}</p>
        <slot />
      </main>
    </div>
  </div>
</template>
<style>
.teacher-nav-link {
  display: flex;
  align-items: center;
  gap: 10px;
  min-height: 48px;
  margin: 6px 0;
  padding: 10px 16px;
  color: #dce3f4;
  text-decoration: none;
  border-radius: 8px;
  font-size: 16px;
}
.teacher-nav-link:hover {
  background: #ffffff10;
}
.case-shell .teacher-main {
  min-width: 0;
}
</style>
