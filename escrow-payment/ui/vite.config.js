const path = require("path");
const { defineConfig } = require("vite");
const reactPlugin = require("@vitejs/plugin-react");
const react = reactPlugin.default || reactPlugin;

module.exports = defineConfig({
  root: __dirname,
  plugins: [react()],
  server: {
    host: "0.0.0.0",
    port: 5173
  },
  build: {
    outDir: path.resolve(__dirname, "dist"),
    emptyOutDir: true
  },
  resolve: {
    alias: {
      "@": path.resolve(__dirname, "src")
    }
  }
});
