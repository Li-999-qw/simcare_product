import js from "@eslint/js";
import vue from "eslint-plugin-vue";
import prettier from "eslint-config-prettier";
export default [
  { ignores: ["dist/**", "test-results/**", "playwright-report/**"] },
  js.configs.recommended,
  {
    languageOptions: {
      globals: {
        fetch: "readonly",
        FileReader: "readonly",
        URLSearchParams: "readonly",
        document: "readonly",
        window: "readonly",
        AbortController: "readonly",
        setTimeout: "readonly",
        clearTimeout: "readonly",
        TextEncoder: "readonly",
      },
    },
  },
  ...vue.configs["flat/recommended"],
  prettier,
];
