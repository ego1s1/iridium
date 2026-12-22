import { mountAll } from "./effects/fx.js";

const palette = ["#171310", "#241a12", "#3a2a1a", "#5a4630", "#6e5638", "#1d150f"];
const run = () => mountAll(document, palette);
if ("requestIdleCallback" in window) {
  requestIdleCallback(run, { timeout: 1500 });
} else {
  run();
}
