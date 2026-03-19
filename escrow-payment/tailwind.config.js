/** @type {import('tailwindcss').Config} */
module.exports = {
  content: ["./ui/index.html", "./ui/src/**/*.{js,jsx}"],
  theme: {
    extend: {
      colors: {
        ink: "#061524",
        midnight: "#07111f",
        tide: "#0f2336",
        teal: "#16f2d4",
        aqua: "#7af8ee",
        success: "#21c87a",
        warning: "#f3b34c",
        danger: "#ff5b79",
        lilac: "#9a7cff"
      },
      fontFamily: {
        sans: ["DM Sans", "ui-sans-serif", "sans-serif"],
        mono: ["Space Mono", "ui-monospace", "monospace"]
      },
      boxShadow: {
        glass: "0 18px 50px rgba(3, 14, 26, 0.38)",
        glow: "0 0 0 1px rgba(122, 248, 238, 0.18), 0 18px 40px rgba(22, 242, 212, 0.12)"
      }
    }
  },
  plugins: []
};
