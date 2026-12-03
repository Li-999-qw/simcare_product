<script setup>
import { ref, watch } from "vue";
import { useRoute, useRouter } from "vue-router";
import { currentUser, logout } from "../../shared/api/auth-api";
import StudentPractices from "./StudentPractices.vue";
import StudentResults from "./StudentResults.vue";
import StudentExams from "./StudentExams.vue";
import home from "../../assets/student/home.webp";
import tasks from "../../assets/student/tasks.webp";
import results from "../../assets/student/results.webp";
const route = useRoute(),
  router = useRouter(),
  profile = ref(null),
  busy = ref(false),
  error = ref("");
const cards = [
  {
    id: "home",
    name: "我的首页",
    photo: home,
    path: "M3 11l9-8 9 8M5 10v11h5v-7h4v7h5V10",
  },
  {
    id: "tasks",
    name: "学习任务",
    photo: tasks,
    path: "M8 5H4v17h16V5h-4M9 3h6v4H9zM8 14l3 3 6-7",
  },
  {
    id: "results",
    name: "成绩统计",
    photo: results,
    path: "M2 22h20M5 18v-6h2v6zM11 18V8h2v10zM17 18V3h2v15z",
  },
];
watch(currentUser, (u) => {
  if (!u || u.permissionId !== 100) router.replace("/");
});
async function signOut() {
  if (busy.value) return;
  busy.value = true;
  try {
    await logout();
  } catch (e) {
    error.value = e.message;
  } finally {
    busy.value = false;
  }
}
</script>
<template>
  <div class="student-shell">
    <header>
      <div class="brand">
        <svg viewBox="0 0 48 36" aria-hidden="true">
          <path
            d="m2 12 21-10 21 10-21 11zM10 16v11l13 6 13-6V16m7-3v14m-23-15h7m-3-3v6"
          /></svg
        ><b>临床思维训练系统</b><span>学生工作台</span>
      </div>
      <div class="account">
        <i>{{ currentUser?.nickName?.slice(0, 1) }}</i
        ><strong>{{ currentUser?.nickName }}</strong
        ><button @click="profile.showModal()">个人信息</button
        ><button :disabled="busy" @click="signOut">退出登录</button>
      </div>
    </header>
    <p v-if="error" role="alert">{{ error }}</p>
    <main v-if="!route.params.module">
      <section class="greeting">
        <strong class="greeting-label">临床思维训练 · 学生工作台</strong>
        <h1>你好，{{ currentUser?.nickName }}</h1>
      </section>
      <nav aria-label="学习模块">
        <router-link
          v-for="card in cards"
          :key="card.id"
          :to="'/student/' + card.id"
          class="module-card"
          ><div class="photo"><img :src="card.photo" alt="" /></div>
          <div class="caption">
            <i
              ><svg viewBox="0 0 24 24" aria-hidden="true">
                <path :d="card.path" /></svg
            ></i>
            <h2>{{ card.name }}</h2>
          </div></router-link
        >
      </nav>
      <StudentResults v-if="route.params.module === 'results'" />
    </main>
    <main
      v-else
      class="module-page"
      :class="{ 'task-page': route.params.module === 'tasks' }"
    >
      <router-link
        v-if="!['tasks', 'results'].includes(route.params.module)"
        to="/student"
        >← 返回学生工作台</router-link
      >
      <h1 v-if="!['tasks', 'results'].includes(route.params.module)">
        {{ cards.find((c) => c.id === route.params.module)?.name }}
      </h1>
      <template v-if="route.params.module === 'tasks'">
        <div class="task-tabs">
          <router-link
            to="/student/tasks"
            :class="{ active: route.query.tab !== 'practice' }"
            >我的考试</router-link
          ><router-link
            to="/student/tasks?tab=practice"
            :class="{ active: route.query.tab === 'practice' }"
            >我的练习</router-link
          >
        </div>
        <StudentPractices v-if="route.query.tab === 'practice'" /><StudentExams
          v-else
      /></template>
      <StudentResults v-if="route.params.module === 'results'" />
    </main>
    <dialog ref="profile" aria-labelledby="profile-title">
      <h2 id="profile-title">个人信息</h2>
      <p>姓名 {{ currentUser?.nickName }}</p>
      <p>用户名 {{ currentUser?.username }}</p>
      <button @click="profile.close()">关闭</button>
    </dialog>
  </div>
</template>
<style scoped>
.task-tabs {
  display: flex;
  gap: 8px;
  padding: 18px 4vw 0;
  background: #f1f8f6;
}
.task-tabs a {
  padding: 10px 24px;
  border-radius: 12px 12px 0 0;
  text-decoration: none;
  font-weight: 600;
}
.task-tabs a.active {
  background: #408c7f;
  color: white;
}
.student-shell {
  min-height: 100dvh;
  background: #fbf9f5;
  color: #093b39;
  font:
    16px/1.5 "Microsoft YaHei",
    sans-serif;
}
.student-shell * {
  box-sizing: border-box;
}
.student-shell header,
.brand,
.account,
.caption {
  display: flex;
  align-items: center;
}
.student-shell header {
  justify-content: space-between;
  padding: 0 2.5vw 0 3.6vw;
  min-height: clamp(66px, 5.1vw, 90px);
  background: linear-gradient(115deg, #103b3d, #153c3d 65%, #0c3335);
  color: white;
}
.brand,
.account {
  gap: 1vw;
}
.brand {
  font-size: clamp(17px, 1.6vw, 27px);
}
.brand span {
  border-left: 1px solid #a1c0ba;
  margin-left: 0.8vw;
  padding-left: 2vw;
}
.brand svg,
.caption svg {
  fill: none;
  stroke: currentColor;
  stroke-width: 1.8;
  stroke-linejoin: round;
  stroke-linecap: round;
}
.brand svg {
  width: 3.1vw;
  min-width: 32px;
  margin-right: 0.5vw;
}
.account i,
.caption i {
  display: grid;
  place-items: center;
  border-radius: 50%;
  font-style: normal;
}
.account i {
  background: #e2ede4;
  color: #225854;
  width: 38px;
  height: 38px;
}
.account button,
.student-shell dialog button {
  background: transparent;
  border: 1px solid #639798;
  border-radius: 9px;
  padding: 6px 14px;
  font: inherit;
  color: inherit;
  cursor: pointer;
}
.student-shell main {
  padding: 2.5vw 1.2vw;
}
.greeting {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  justify-content: center;
  gap: 6px;
  overflow: hidden;
  border-radius: 17px;
  height: clamp(140px, 11.65vw, 220px);
  padding: 0 3vw;
  background-color: #ecf0e7;
  background-image:
    linear-gradient(90deg, #ecf0e7 49%, #ecf0e7dd 54%, transparent 74%),
    url("../../assets/student/hospital.png");
  background-position:
    center,
    right 40%;
  background-repeat: no-repeat;
  background-size:
    100% 100%,
    51% auto;
}
.student-shell h1,
.student-shell h2 {
  margin: 0;
  color: #103e3b;
}
.greeting-label {
  font-size: clamp(14px, 1.1vw, 18px);
  color: #37605b;
}
.greeting h1 {
  font-size: clamp(26px, 2.6vw, 48px);
}
.student-shell nav {
  display: grid;
  grid-template-columns: repeat(3, minmax(0, 1fr));
  gap: 1.5vw;
  margin: 0.85vw 2.55vw 0;
}
.module-card {
  display: block;
  background: white;
  border-radius: 22px;
  overflow: hidden;
  text-decoration: none;
  color: inherit;
  box-shadow: 0 12px 24px #65552b30;
  outline: 2px solid transparent;
  transition:
    transform 0.22s,
    box-shadow 0.22s,
    outline-color 0.22s;
}
.photo {
  overflow: hidden;
  height: clamp(165px, 17.45vw, 330px);
}
.photo img {
  width: 100%;
  height: 100%;
  display: block;
  object-fit: cover;
  transition: transform 0.28s;
}
.caption {
  height: clamp(118px, 10.85vw, 210px);
  align-items: flex-start;
  gap: 1.35vw;
  padding: 1.6vw 1.9vw;
  background:
    radial-gradient(ellipse at 80% 138%, #f0f2e8 38%, transparent 39%), #fff;
}
.caption i {
  width: 4.45vw;
  height: 4.45vw;
  background: #dce9df;
  flex-shrink: 0;
}
.caption svg {
  width: 52%;
  height: 52%;
}
.module-card:nth-child(2) i {
  background: #ffe8bc;
  color: #403b21;
}
.caption h2 {
  align-self: flex-start;
  margin: 0.35vw 0;
  font-size: clamp(24px, 2.35vw, 42px);
}
.module-card:hover,
.module-card:focus-visible {
  outline-color: #007c73;
  transform: translateY(-4px);
  box-shadow: 0 16px 30px #28534e33;
}
.module-card:hover img,
.module-card:focus-visible img {
  transform: scale(1.035);
}
.module-card:active {
  transform: translateY(-1px);
}
.student-shell .module-page {
  padding: 3vw 4vw;
}
.student-shell .module-page.task-page {
  padding: 0;
}
.module-page a {
  color: #21766f;
}
.module-page h1 {
  margin-top: 24px;
}
.student-shell dialog {
  color: #103e3b;
  background: #fff;
  border: 0;
  border-radius: 16px;
  padding: 28px;
  min-width: min(320px, 90vw);
}
.student-shell dialog::backdrop {
  background: #092d2c66;
}
@media (prefers-reduced-motion: reduce) {
  .module-card,
  .photo img {
    transition: none;
    transform: none !important;
  }
}
@media (max-width: 760px) {
  .student-shell header {
    flex-wrap: wrap;
    padding: 12px 4vw;
    gap: 10px;
  }
  .brand span {
    font-size: 14px;
  }
  .account {
    font-size: 13px;
  }
  .account i {
    width: 26px;
    height: 26px;
  }
  .student-shell nav {
    grid-template-columns: 1fr;
    gap: 16px;
    margin: 14px 2vw;
  }
  .photo {
    height: auto;
    aspect-ratio: 1.95;
  }
  .caption {
    height: auto;
    align-items: center;
    padding: 18px;
    gap: 14px;
  }
  .caption i {
    width: 44px;
    height: 44px;
  }
  .caption h2 {
    align-self: center;
  }
  .greeting {
    height: 116px;
  }
  .greeting h1 {
    font-size: 23px;
  }
}
</style>
