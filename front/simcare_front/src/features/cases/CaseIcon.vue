<script setup>
defineProps({ name: { type: String, default: "document" } });
const paths = {
  shield: "M12 3l8 3v6c0 5-8 9-8 9s-8-4-8-9V6l8-3ZM8 12l3 3 5-6",
  search: "M16 10a6 6 0 1 1-12 0 6 6 0 0 1 12 0M15 15l6 6M7 10h6M10 7v6",
  microscope:
    "M9 3l5 3-4 7-5-3 4-7ZM7 12l-2 3M13 10a6 6 0 0 1 3 11H5M11 21v-4M8 17h7",
  back: "M19 12H5M11 6l-6 6 6 6",
  edit: "M12 4H4v16h16v-8M14 5l5 5M10 14l-1 1 1-5 9-9 4 4-9 9-4 1",
  asterisk: "M12 2v20M3.34 7l17.32 10M3.34 17L20.66 7",
  heart:
    "M20.8 4.6a5.5 5.5 0 0 0-7.8 0L12 5.7l-1.1-1.1a5.5 5.5 0 0 0-7.8 7.8L12 21l8.8-8.6a5.5 5.5 0 0 0 0-7.8Z",
  warning: "M12 3L2 21h20L12 3ZM12 9v5M12 17h.01",
  family:
    "M14 7a4 4 0 1 1-8 0 4 4 0 0 1 8 0M2 21v-3a8 8 0 0 1 16 0v3M18 3a4 4 0 0 1 0 8M20 14a6 6 0 0 1 2 4v3",
  stethoscope:
    "M4 3v5a5 5 0 0 0 10 0V3M2 3h4M12 3h4M9 13v2a6 6 0 0 0 12 0v-3M23 9a2 2 0 1 1-4 0 2 2 0 0 1 4 0",
  pulse: "M2 12h5l3-9 4 18 3-9h5",
  list: "M3 5h.01M3 12h.01M3 19h.01M8 5h13M8 12h13M8 19h13",
  pill: "M9 4a6 6 0 0 1 8 8l-5 5a6 6 0 0 1-8-8l5-5M7 6l8 8",
  clipboard: "M9 3H5v19h14V3h-4M9 2h6v4H9zM8 10h8M8 14h8M8 18h5",
  document: "M7 3h10l3 3v15H4V3h3M8 8h8M8 12h8M8 16h5",
  user: "M16 7a4 4 0 1 1-8 0 4 4 0 0 1 8 0M4 21v-3a8 8 0 0 1 16 0v3",
  image: "M3 3h18v18H3zM3 17l6-6 4 4 3-3 5 5M15 7h.01",
  settings:
    "M12 3v3M12 18v3M3 12h3M18 12h3M6 6l2 2M16 16l2 2M6 18l2-2M16 8l2-2M17 12a5 5 0 1 1-10 0 5 5 0 0 1 10 0",
  message: "M3 4h18v13H8l-5 4V4M7 8h10M7 12h7",
};
</script>
<template>
  <svg
    class="case-icon"
    viewBox="0 0 24 24"
    fill="none"
    stroke="currentColor"
    stroke-width="1.6"
    stroke-linecap="round"
    stroke-linejoin="round"
    aria-hidden="true"
  >
    <path :d="paths[name] || paths.document" />
  </svg>
</template>
