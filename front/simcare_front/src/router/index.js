import { createRouter, createWebHistory } from "vue-router";
import { currentUser } from "../shared/api/auth-api";
const router = createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    {
      path: "/",
      name: "home",
      component: () => import("../features/home/pages/HomePage.vue"),
    },
    {
      path: "/admin/reviews",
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
router.beforeEach((to) => {
  if (to.meta.admin && currentUser.value?.permissionId !== 300) return "/";
  if (to.path === "/" && currentUser.value?.permissionId === 300)
    return "/admin/reviews";
  if (to.meta.teacher && currentUser.value?.permissionId !== 200) return "/";
  if (to.path === "/" && currentUser.value?.permissionId === 200)
    return "/teacher/cases";
});
export default router;
