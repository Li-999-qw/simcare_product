import { createApp } from "vue";
import { createPinia } from "pinia";
import AppRoot from "./app/AppRoot.vue";
import router from "./router/index.js";
createApp(AppRoot).use(createPinia()).use(router).mount("#app");
