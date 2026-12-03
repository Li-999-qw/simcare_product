<script setup>
defineProps({ name: { type: String, default: "clipboard" } });
const paths = {
  clipboard: "M8 4H5v17h14V4h-3M9 2h6v5H9zM8 11h8M8 15h6",
  check: "M22 12a10 10 0 1 1-20 0 10 10 0 0 1 20 0M7 12l3 3 7-7",
  clock: "M22 12a10 10 0 1 1-20 0 10 10 0 0 1 20 0M12 6v6l4 3",
  calendar: "M4 5h16v16H4zM8 2v6M16 2v6M4 10h16M8 14h1M15 14h1M8 18h1M15 18h1",
  chevron: "m9 5 7 7-7 7",
  list: "M3 5h1M3 12h1M3 19h1M8 5h13M8 12h13M8 19h13",
  edit: "M12 4H4v16h16v-8M15 3l6 6M9 15l1-5 8-8 4 4-8 8-5 1",
  search: "M17 10a7 7 0 1 1-14 0 7 7 0 0 1 14 0M15 15l6 6",
  reset: "M20 7A9 9 0 1 0 21 14M20 2v5h-5",
  info: "M22 12a10 10 0 1 1-20 0 10 10 0 0 1 20 0M12 11v6M12 7h.01",
  hourglass:
    "M6 2h12M6 22h12M7 2v4c0 3 5 6 5 6s5-3 5-6V2M7 22v-4c0-3 5-6 5-6s5 3 5 6v4",
};
</script>
<template>
  <svg
    viewBox="0 0 24 24"
    fill="none"
    stroke="currentColor"
    stroke-width="1.8"
    stroke-linecap="round"
    stroke-linejoin="round"
    aria-hidden="true"
  >
    <path :d="paths[name] || paths.clipboard" />
  </svg>
</template>
