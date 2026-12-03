import { createRouter, createWebHistory } from "vue-router";
import { currentUser, restoreSession } from "../shared/api/auth-api";
const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {path:'/teacher/senior/:id',meta:{teacher:true},component:()=>import('../features/cases/SeniorConsultation.vue')},
    {path:'/student/practices/:practiceSessionId/senior/:id',meta:{student:true},component:()=>import('../features/cases/SeniorConsultation.vue')},
    {
      path: "/teacher/results",
      meta: { teacher: true },
      component: () => import("../features/exams/ExamResultsPage.vue"),
    },
    {
      path: "/teacher/results/:id(\\d+)/examinations",
      meta: { teacher: true },
      component: () => import("../features/exams/ExamExaminationPage.vue"),
    },
    {
      path: "/teacher/results/:id(\\d+)/manual",
      meta: { teacher: true, manualScoring: true },
      component: () => import("../features/exams/ExamResultDetailPage.vue"),
    },
    {
      path: "/teacher/results/:id(\\d+)",
      meta: { teacher: true },
      component: () => import("../features/exams/ExamResultDetailPage.vue"),
    },
    {
      path: "/student/practices/:practiceSessionId(\\d+)/practice/:id(\\d+)",
      meta: { student: true },
      component: () => import("../features/cases/CasePracticePage.vue"),
    },
    {
      path: "/student/practices/:practiceSessionId(\\d+)/reports/:kind(check|test)",
      meta: { student: true },
      component: () => import("../features/reports/ReportPage.vue"),
    },
    {
      path: "/student/exams/:examId(\\d+)/practice/:id(\\d+)",
      meta: { student: true },
      component: () => import("../features/cases/CasePracticePage.vue"),
    },
    {
      path: "/student/exams/:examId(\\d+)/reports/:kind(check|test)",
      meta: { student: true },
      component: () => import("../features/reports/ReportPage.vue"),
    },
    {
      path: "/teacher/exams",
      meta: { teacher: true },
      component: () => import("../features/exams/ExamPage.vue"),
    },
    {
      path: "/teacher/case-library/:id/practice",
      meta: { teacher: true },
      component: () => import("../features/cases/CasePracticePage.vue"),
    },
    {
      path: "/teacher/reports/:kind(check|test)",
      meta: { teacher: true },
      component: () => import("../features/reports/ReportPage.vue"),
    },
    {
      path: "/teacher/case-library",
      meta: { teacher: true },
      component: () => import("../features/cases/CaseListPage.vue"),
    },
    {
      path: "/teacher/case-library/new",
      meta: { teacher: true },
      component: () => import("../features/cases/CaseEditorPage.vue"),
    },
    {
      path: "/teacher/case-library/:id(\\d+)",
      meta: { teacher: true },
      component: () => import("../features/cases/CaseEditorPage.vue"),
    },
    {
      path: "/",
      name: "home",
      component: () => import("../features/home/pages/HomePage.vue"),
    },
    {
      path: "/student",
      meta: { student: true },
      component: () => import("../features/student/StudentPage.vue"),
    },
    {
      path: "/student/:module(home|tasks|results)",
      meta: { student: true },
      component: () => import("../features/student/StudentPage.vue"),
    },
    {
      path: "/admin/reviews",

      meta: { admin: true },
      component: () => import("../features/reviews/ReviewPage.vue"),
    },
    {
      path: "/admin/model-config",
      meta: { admin: true },
      component: () => import("../features/reviews/ReviewPage.vue"),
    },
    {
      path: "/admin/accounts",
      meta: { admin: true },
      component: () => import("../features/reviews/ReviewPage.vue"),
    },
    {
      path: "/teacher/cases",
      name: "teacher-cases",
      meta: { teacher: true },
      component: () => import("../features/teaching/pages/TeachingPage.vue"),
    },
  ],
});
router.beforeEach(async (to) => {
  try {
    await restoreSession();
  } catch {
    // Failed validation must never grant access; transient failures retain the token for retry.
    if (to.path !== "/") return "/";
  }
  if (to.meta.student && currentUser.value?.permissionId !== 100) return "/";
  if (to.path === "/" && currentUser.value?.permissionId === 100)
    return "/student";
  if (to.meta.admin && currentUser.value?.permissionId !== 300) return "/";
  if (to.path === "/" && currentUser.value?.permissionId === 300)
    return "/admin/reviews";
  if (to.meta.teacher && currentUser.value?.permissionId !== 200) return "/";
  if (to.path === "/" && currentUser.value?.permissionId === 200)
    return "/teacher/cases";
});
export default router;
