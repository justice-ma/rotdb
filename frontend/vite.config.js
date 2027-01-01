import { fileURLToPath } from "node:url";
import { defineConfig } from "vite";
import react from "@vitejs/plugin-react";

const page = (path) => fileURLToPath(new URL(path, import.meta.url));

export default defineConfig({
  plugins: [react()],
  build: {
    rollupOptions: {
      input: {
        main: page("index.html"),
        beta: page("beta/index.html"),
      },
    },
  },
  server: {
    proxy: {
      "/abilities": {
        target: "http://localhost:8080",
        changeOrigin: true,
      },
      "/buffs": {
        target: "http://localhost:8080",
        changeOrigin: true,
      },
      "/prayers": {
        target: "http://localhost:8080",
        changeOrigin: true,
      },
      "/perks": {
        target: "http://localhost:8080",
        changeOrigin: true,
      },
      "/familiars": {
        target: "http://localhost:8080",
        changeOrigin: true,
      },
      "/potions": {
        target: "http://localhost:8080",
        changeOrigin: true,
      },
      "/damage": {
        target: "http://localhost:8080",
        changeOrigin: true,
      },
    },
  },
});
